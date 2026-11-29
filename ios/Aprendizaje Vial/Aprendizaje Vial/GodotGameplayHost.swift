import Foundation
import UIKit
import CoreFoundation
import Combine

private enum GodotMailboxFile: String {
    case request = "aprendizaje_vial_request.json"
    case result = "aprendizaje_vial_result.json"
    case ready = "aprendizaje_vial_ready.json"
    case gameplayReady = "aprendizaje_vial_gameplay_ready.json"
    case audioState = "aprendizaje_vial_audio_state.json"
    case audioRequest = "aprendizaje_vial_audio_request.json"
}

enum GodotGameplayRuntimeState: Equatable {
    case idle
    case connecting
    case ready
    case unavailable

    var message: String? {
        switch self {
        case .idle, .ready: nil
        case .connecting: nil
        case .unavailable: "No se pudo iniciar Godot."
        }
    }
}

final class GodotGameplayRuntimeStatus: ObservableObject {
    static let shared = GodotGameplayRuntimeStatus()

    @Published private(set) var state: GodotGameplayRuntimeState = .idle

    private init() {}

    func update(_ state: GodotGameplayRuntimeState) {
        let apply: () -> Void = { [weak self] in
            guard let self else { return }
            self.state = state
        }
        if Thread.isMainThread {
            apply()
        } else {
            DispatchQueue.main.async(execute: apply)
        }
    }
}

/// A single process-wide mailbox keeps SwiftUI and the embedded Godot engine
/// on the same versioned protocol without coupling the app composition to Godot.
private final class GodotProtocolMailbox {
    static let shared = GodotProtocolMailbox()

    private let fileManager = FileManager.default
    private let directory: URL
    private var pollTimer: Timer?
    private var resultHandler: (([String: Any]) -> Bool)?
    private var resultHandlerGeneration: UInt64 = 0
    private var didReportReady = false
    private var activeSessionID: String?
    private var readinessTimeoutTimer: Timer?
    private var appAudioEnabled = true
    private var latestAudioStateTimestamp: Double = 0
    private var handlingAudioRequestTimestamp: Double?
    private var audioEnabledRequestHandler: ((Bool) -> Void)?

    private init() {
        directory = fileManager.urls(for: .documentDirectory, in: .userDomainMask).first!
    }

    func start(
        payload: [String: Any],
        onResult: @escaping ([String: Any]) -> Bool
    ) -> Bool {
        guard let sessionID = payload["session_id"] as? String, !sessionID.isEmpty else {
            GodotGameplayRuntimeStatus.shared.update(.unavailable)
            return false
        }
        ensurePolling()
        clearReadinessTimeout()
        remove(.request)
        remove(.result)
        remove(.gameplayReady)
        resultHandlerGeneration &+= 1
        resultHandler = onResult
        activeSessionID = sessionID
        GodotGameplayRuntimeStatus.shared.update(.connecting)
        if !writeAudioState() {
            print("[Godot] Could not write the initial audio state.")
        }
        let didWrite = write([
            "protocol_version": 1,
            "type": "START",
            "payload": payload
        ], to: .request)
        if didWrite {
            scheduleReadinessTimeoutIfNeeded()
        } else {
            resultHandler = nil
            activeSessionID = nil
            stopPolling()
            GodotGameplayRuntimeStatus.shared.update(.unavailable)
        }
        return didWrite
    }

    func setAudioEnabled(_ enabled: Bool) {
        appAudioEnabled = enabled
        if !writeAudioState() {
            print("[Godot] Could not write the audio state.")
        }
    }

    func setAudioEnabledRequestHandler(_ handler: ((Bool) -> Void)?) {
        audioEnabledRequestHandler = handler
    }

    func cancel(sessionID: String) {
        clearReadinessTimeout()
        resultHandlerGeneration &+= 1
        resultHandler = nil
        activeSessionID = nil
        GodotGameplayRuntimeStatus.shared.update(.idle)
        stopPolling()
        _ = write([
            "protocol_version": 1,
            "type": "CANCEL",
            "session_id": sessionID
        ], to: .request)
    }

    func releaseListener() {
        clearReadinessTimeout()
        resultHandlerGeneration &+= 1
        resultHandler = nil
        activeSessionID = nil
        GodotGameplayRuntimeStatus.shared.update(.idle)
        stopPolling()
    }

    private func clearReadinessTimeout() {
        readinessTimeoutTimer?.invalidate()
        readinessTimeoutTimer = nil
    }

    private func scheduleReadinessTimeoutIfNeeded() {
        readinessTimeoutTimer?.invalidate()
        readinessTimeoutTimer = Timer.scheduledTimer(withTimeInterval: 30, repeats: false) { [weak self] _ in
            guard let self, self.activeSessionID != nil else { return }
            print("[Godot] iOS gameplay did not report a rendered frame within 30 seconds.")
            self.readinessTimeoutTimer = nil
            self.resultHandlerGeneration &+= 1
            self.resultHandler = nil
            self.activeSessionID = nil
            GodotGameplayRuntimeStatus.shared.update(.unavailable)
            self.stopPolling()
        }
    }

    private func ensurePolling() {
        guard pollTimer == nil else { return }
        pollTimer = Timer.scheduledTimer(withTimeInterval: 0.10, repeats: true) { [weak self] _ in
            self?.poll()
        }
    }

    private func stopPolling() {
        pollTimer?.invalidate()
        pollTimer = nil
    }

    private func poll() {
        pollAudioEnabledRequest()

        if fileManager.fileExists(atPath: url(for: .ready).path) {
            remove(.ready)
            if !didReportReady {
                didReportReady = true
                print("[Godot] iOS protocol host is ready.")
            }
        }

        let gameplayURL = url(for: .gameplayReady)
        if let data = try? Data(contentsOf: gameplayURL) {
            remove(.gameplayReady)
            if let message = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               integer(message["protocol_version"]) == 1,
               message["type"] as? String == "GAMEPLAY_READY",
               let sessionID = activeSessionID,
               message["session_id"] as? String == sessionID {
                clearReadinessTimeout()
                GodotGameplayRuntimeStatus.shared.update(.ready)
            }
        }

        let resultURL = url(for: .result)
        guard fileManager.fileExists(atPath: resultURL.path),
              let data = try? Data(contentsOf: resultURL) else { return }
        remove(.result)

        guard let message = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            print("[Godot] Ignored an unreadable result envelope.")
            return
        }
        guard let handler = resultHandler else {
            print("[Godot] Ignored a result without an active native session.")
            return
        }
        let generation = resultHandlerGeneration
        if handler(message), generation == resultHandlerGeneration {
            let wasConnecting = GodotGameplayRuntimeStatus.shared.state == .connecting
            resultHandler = nil
            activeSessionID = nil
            clearReadinessTimeout()
            stopPolling()
            GodotGameplayRuntimeStatus.shared.update(wasConnecting ? .unavailable : .idle)
        }
    }

    private func pollAudioEnabledRequest() {
        let requestURL = url(for: .audioRequest)
        guard fileManager.fileExists(atPath: requestURL.path) else { return }
        let claimedURL = directory.appendingPathComponent(
            "\(requestURL.lastPathComponent).\(UUID().uuidString).processing"
        )
        do {
            try fileManager.moveItem(at: requestURL, to: claimedURL)
        } catch {
            return
        }
        defer { try? fileManager.removeItem(at: claimedURL) }
        guard let data = try? Data(contentsOf: claimedURL) else { return }
        guard let request = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              integer(request["protocol_version"]) == 1,
              request["type"] as? String == "AUDIO_ENABLED_REQUEST",
              let enabled = request["enabled"] as? Bool,
              let timestamp = (request["timestamp"] as? NSNumber)?.doubleValue,
              timestamp.isFinite else {
            print("[Godot] Ignored an invalid audio-state request.")
            return
        }
        guard timestamp >= latestAudioStateTimestamp else {
            print("[Godot] Ignored a stale audio-state request.")
            return
        }
        handlingAudioRequestTimestamp = timestamp
        audioEnabledRequestHandler?(enabled)
        handlingAudioRequestTimestamp = nil
    }

    private func writeAudioState() -> Bool {
        latestAudioStateTimestamp = max(
            handlingAudioRequestTimestamp ?? Date().timeIntervalSince1970 * 1_000_000,
            latestAudioStateTimestamp + 1
        )
        return write([
            "protocol_version": 1,
            "type": "AUDIO_STATE",
            "enabled": appAudioEnabled,
            "timestamp": latestAudioStateTimestamp
        ], to: .audioState)
    }

    private func write(_ value: [String: Any], to file: GodotMailboxFile) -> Bool {
        guard JSONSerialization.isValidJSONObject(value),
              let data = try? JSONSerialization.data(withJSONObject: value, options: [.sortedKeys]) else {
            return false
        }
        do {
            try fileManager.createDirectory(at: directory, withIntermediateDirectories: true)
            try data.write(to: url(for: file), options: .atomic)
            return true
        } catch {
            print("[Godot] Could not write \(file.rawValue): \(error.localizedDescription)")
            return false
        }
    }

    private func remove(_ file: GodotMailboxFile) {
        try? fileManager.removeItem(at: url(for: file))
    }

    private func url(for file: GodotMailboxFile) -> URL {
        directory.appendingPathComponent(file.rawValue, isDirectory: false)
    }
}

final class GodotCupGameplayHostCoordinator: CupGameplayHosting, GodotAudioSynchronizing {
    private(set) var activeContext: CupGameLaunchContext?
    private var onResult: ((CupGameResult) -> Void)?
    private var didDeliverResult = false
    private let mailbox = GodotProtocolMailbox.shared

    func setAudioEnabled(_ enabled: Bool) {
        mailbox.setAudioEnabled(enabled)
    }

    func setAudioEnabledRequestHandler(_ handler: ((Bool) -> Void)?) {
        mailbox.setAudioEnabledRequestHandler(handler)
    }

    func start(
        context: CupGameLaunchContext,
        onResult: @escaping (CupGameResult) -> Void
    ) {
        activeContext = context
        self.onResult = onResult
        didDeliverResult = false
        let didWriteStart = mailbox.start(payload: context.startPayload) { [weak self] message in
            guard let self,
                  let result = Self.cupResult(from: message),
                  self.receive(result) else {
                print("[Godot] Ignored an invalid, duplicate, or foreign cup result.")
                return false
            }
            return true
        }
        guard didWriteStart else { return }
        print("[Godot] START cup \(context.sessionID), \(context.roundGameIDs.count) rounds.")
    }

    @discardableResult
    func receive(_ result: CupGameResult) -> Bool {
        guard !didDeliverResult,
              let context = activeContext,
              context.sessionID == result.sessionID,
              context.gameID == result.gameID else { return false }
        didDeliverResult = true
        onResult?(result)
        return true
    }

    func releaseActiveSession() {
        if let context = activeContext, !didDeliverResult {
            mailbox.cancel(sessionID: context.sessionID)
        } else {
            mailbox.releaseListener()
        }
        activeContext = nil
        onResult = nil
        didDeliverResult = true
    }

    private static func cupResult(from message: [String: Any]) -> CupGameResult? {
        guard let identity = ResultIdentity(message: message) else { return nil }
        guard let points = message["points"] as? [String: Any] else { return nil }
        var scores: [String: Int] = [:]
        for (recipientID, rawScore) in points {
            guard !recipientID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                  let score = integer(rawScore),
                  score >= 0 else { return nil }
            scores[recipientID] = score
        }
        let completedGameIDs: [String]
        if let rawGameIDs = message["completed_game_ids"] {
            guard let ids = rawGameIDs as? [String] else { return nil }
            completedGameIDs = ids
        } else {
            completedGameIDs = []
        }
        let podium: [CupPodiumEntry]
        if let rawPodium = message["podium"] {
            guard let entries = rawPodium as? [[String: Any]] else { return nil }
            var parsedEntries: [CupPodiumEntry] = []
            for entry in entries {
                guard let recipientID = entry["recipient_id"] as? String,
                      let displayName = entry["display_name"] as? String,
                      let points = integer(entry["points"]),
                      let rank = integer(entry["rank"]),
                      let isTeam = entry["is_team"] as? Bool,
                      let memberIDs = entry["member_ids"] as? [String],
                      let memberNames = entry["member_names"] as? [String],
                      let podiumEntry = CupPodiumEntry(
                          recipientID: recipientID,
                          displayName: displayName,
                          points: points,
                          rank: rank,
                          isTeam: isTeam,
                          memberIDs: memberIDs,
                          memberNames: memberNames
                      ) else { return nil }
                parsedEntries.append(podiumEntry)
            }
            guard Set(parsedEntries.map(\.recipientID)).count == parsedEntries.count else { return nil }
            podium = parsedEntries
        } else {
            podium = []
        }

        switch identity.type {
        case "COMPLETED":
            return CupGameResult.completed(
                sessionID: identity.sessionID,
                gameID: identity.gameID,
                points: scores,
                completedGameIDs: completedGameIDs,
                podium: podium
            )
        case "CANCELLED":
            guard scores.isEmpty, completedGameIDs.isEmpty, podium.isEmpty else { return nil }
            return CupGameResult.cancelled(sessionID: identity.sessionID, gameID: identity.gameID)
        case "ERROR":
            guard completedGameIDs.isEmpty,
                  podium.isEmpty,
                  let error = message["error_message"] as? String else { return nil }
            return CupGameResult.error(sessionID: identity.sessionID, gameID: identity.gameID, message: error)
        default:
            return nil
        }
    }
}

final class GodotIndividualGameplayHostCoordinator: GameplayHosting, GodotAudioSynchronizing {
    private(set) var activeContext: IndividualGameLaunchContext?
    private var onResult: ((IndividualGameResult) -> Void)?
    private var didDeliverResult = false
    private let mailbox = GodotProtocolMailbox.shared

    func setAudioEnabled(_ enabled: Bool) {
        mailbox.setAudioEnabled(enabled)
    }

    func setAudioEnabledRequestHandler(_ handler: ((Bool) -> Void)?) {
        mailbox.setAudioEnabledRequestHandler(handler)
    }

    func start(
        context: IndividualGameLaunchContext,
        onResult: @escaping (IndividualGameResult) -> Void
    ) {
        activeContext = context
        self.onResult = onResult
        didDeliverResult = false
        let didWriteStart = mailbox.start(payload: context.startPayload) { [weak self] message in
                guard let self,
                      let identity = ResultIdentity(message: message),
                      let context = self.activeContext,
                      identity.sessionID == context.sessionID,
                      identity.gameID == context.gameID,
                      !self.didDeliverResult else {
                    print("[Godot] Ignored an invalid, duplicate, or foreign individual result.")
                    return false
                }
                let result: IndividualGameResult
                switch identity.type {
                case "COMPLETED":
                    result = IndividualGameResult(
                        context: context,
                        status: .completed,
                        passed: message["passed"] as? Bool
                    )
                case "CANCELLED":
                    result = IndividualGameResult(context: context, status: .cancelled)
                case "ERROR":
                    result = IndividualGameResult(
                        context: context,
                        status: .error,
                        errorMessage: message["error_message"] as? String ?? "Godot reportó un error."
                    )
                default:
                    return false
                }
                self.didDeliverResult = true
                self.onResult?(result)
                return true
        }
        guard didWriteStart else { return }
        print("[Godot] START individual \(context.sessionID), game \(context.gameID).")
    }

    func releaseActiveSession() {
        if let context = activeContext, !didDeliverResult {
            mailbox.cancel(sessionID: context.sessionID)
        } else {
            mailbox.releaseListener()
        }
        activeContext = nil
        onResult = nil
        didDeliverResult = true
    }
}

private struct ResultIdentity {
    let sessionID: String
    let gameID: String
    let type: String

    init?(message: [String: Any]) {
        guard integer(message["protocol_version"]) == 1,
              let sessionID = message["session_id"] as? String,
              let gameID = message["game_id"] as? String,
              let type = message["type"] as? String,
              !sessionID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              gameID.range(of: "^[a-z0-9]+(?:-[a-z0-9]+)*$", options: .regularExpression) != nil else {
            return nil
        }
        self.sessionID = sessionID
        self.gameID = gameID
        self.type = type
    }
}

private func integer(_ value: Any?) -> Int? {
    guard let number = value as? NSNumber,
          CFGetTypeID(number) != CFBooleanGetTypeID() else { return nil }
    let doubleValue = number.doubleValue
    guard doubleValue.isFinite,
          doubleValue.rounded(.towardZero) == doubleValue,
          let exactValue = Int32(exactly: doubleValue) else { return nil }
    return Int(exactValue)
}

private extension CupGameLaunchContext {
    var startPayload: [String: Any] {
        [
            "protocol_version": contractVersion,
            "phone_layout": UIDevice.current.userInterfaceIdiom == .phone,
            "type": "START",
            "session_id": sessionID,
            "game_id": gameID,
            "flow": flow.rawValue,
            "mode": mode?.rawValue as Any? ?? NSNull(),
            "place_id": placeID as Any? ?? NSNull(),
            "level": level,
            "difficulty": difficulty,
            "current_round": currentRound,
            "total_rounds": totalRounds,
            "seed": seed,
            "active_players": activePlayers.map { player in
                [
                    "player_id": player.id,
                    "corner": player.corner.rawValue,
                    "team_id": player.teamID as Any? ?? NSNull(),
                    "display_name": player.displayName as Any? ?? NSNull()
                ]
            },
            "round_game_ids": roundGameIDs
        ]
    }
}

private extension IndividualGameLaunchContext {
    var startPayload: [String: Any] {
        [
            "protocol_version": contractVersion,
            "phone_layout": UIDevice.current.userInterfaceIdiom == .phone,
            "type": "START",
            "session_id": sessionID,
            "game_id": gameID,
            "flow": flow.rawValue.uppercased(),
            "mode": NSNull(),
            "place_id": placeID,
            "level": level,
            "difficulty": difficulty,
            "current_round": 1,
            "total_rounds": 1,
            "seed": Int64(level),
            "active_players": [[
                "player_id": "P1",
                "corner": MultiplayerPlayerCorner.bottomRight.rawValue,
                "team_id": NSNull()
            ]],
            "round_game_ids": [String]()
        ]
    }
}
