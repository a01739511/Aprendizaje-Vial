import Foundation

enum GameFlow: String, Equatable {
    case individual = "INDIVIDUAL"
    case multiplayer = "MULTIPLAYER"
}

struct CupGameLaunchContext: Equatable {
    let contractVersion: Int
    let sessionID: String
    let gameID: String
    let flow: GameFlow
    let mode: TeamMode?
    let level: Int
    let difficulty: String
    let activePlayers: [MultiplayerActivePlayer]
    let currentRound: Int
    let totalRounds: Int
    let seed: Int64
    let placeID: String?
    let roundGameIDs: [String]

    var players: [MultiplayerActivePlayer] { activePlayers }
    var corners: [MultiplayerPlayerCorner] { activePlayers.map(\.corner) }
    var teams: [String: String] {
        Dictionary(uniqueKeysWithValues: activePlayers.compactMap { player in
            player.teamID.map { (player.id, $0) }
        })
    }

    init?(
        contractVersion: Int = 1,
        sessionID: String,
        gameID: String,
        flow: GameFlow = .multiplayer,
        mode: TeamMode?,
        level: Int = 1,
        difficulty: String = "default",
        activePlayers: [MultiplayerActivePlayer],
        currentRound: Int,
        totalRounds: Int,
        seed: Int64,
        placeID: String? = nil,
        roundGameIDs: [String] = []
    ) {
        guard contractVersion > 0,
              !sessionID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              Self.isValidGameID(gameID),
              level > 0,
              !difficulty.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              currentRound > 0,
              currentRound <= totalRounds,
              !activePlayers.isEmpty,
              activePlayers.count <= 4,
              Set(activePlayers.map(\.id)).count == activePlayers.count,
              Set(activePlayers.map(\.corner.rawValue)).count == activePlayers.count,
              activePlayers.allSatisfy({
                  !$0.id.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
                  ($0.teamID == nil || !$0.teamID!.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
              }),
              placeID == nil || Self.isValidPlaceID(placeID!),
              roundGameIDs.allSatisfy(Self.isValidGameID),
              Set(roundGameIDs).count == roundGameIDs.count,
              roundGameIDs.isEmpty || (
                  flow == .multiplayer &&
                  currentRound == 1 &&
                  roundGameIDs.count == totalRounds &&
                  roundGameIDs.first == gameID
              ),
              flow == .multiplayer,
              let mode,
              activePlayers.count >= 2,
              (mode == .noTeams ? activePlayers.allSatisfy({ $0.teamID == nil }) : activePlayers.allSatisfy({ $0.teamID != nil })) else {
            return nil
        }

        self.contractVersion = contractVersion
        self.sessionID = sessionID
        self.gameID = gameID
        self.flow = flow
        self.mode = mode
        self.level = level
        self.difficulty = difficulty
        self.activePlayers = activePlayers
        self.currentRound = currentRound
        self.totalRounds = totalRounds
        self.seed = seed
        self.placeID = placeID
        self.roundGameIDs = roundGameIDs
    }

    nonisolated static func isValidGameID(_ value: String) -> Bool {
        value.range(of: "^[a-z0-9]+(?:-[a-z0-9]+)*$", options: .regularExpression) != nil
    }

    private static func isValidPlaceID(_ value: String) -> Bool {
        value.range(of: "^G[0-9]+$", options: .regularExpression) != nil
    }
}

enum CupSessionSeed {
    /// Matches Kotlin/Java String.hashCode over UTF-16, widened as a signed 64-bit value.
    static func androidCompatible(for sessionID: String) -> Int64 {
        var hash: UInt32 = 0
        for unit in sessionID.utf16 {
            hash = hash &* 31 &+ UInt32(unit)
        }
        return Int64(Int32(bitPattern: hash))
    }
}

enum CupGameResultStatus: Equatable {
    case completed
    case cancelled
    case error
}

struct CupPodiumEntry: Equatable {
    let recipientID: String
    let displayName: String
    let points: Int
    let rank: Int
    let isTeam: Bool
    let memberIDs: [String]
    let memberNames: [String]

    init?(
        recipientID: String,
        displayName: String,
        points: Int,
        rank: Int,
        isTeam: Bool,
        memberIDs: [String] = [],
        memberNames: [String] = []
    ) {
        guard !recipientID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              !displayName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              points >= 0,
              rank > 0,
              memberIDs.allSatisfy({ !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }),
              memberNames.allSatisfy({ !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }),
              memberIDs.count == memberNames.count else { return nil }
        self.recipientID = recipientID
        self.displayName = displayName
        self.points = points
        self.rank = rank
        self.isTeam = isTeam
        self.memberIDs = memberIDs
        self.memberNames = memberNames
    }
}

struct CupGameResult: Equatable {
    let sessionID: String
    let gameID: String
    let status: CupGameResultStatus
    let points: [String: Int]
    let errorMessage: String?
    let completedGameIDs: [String]
    let podium: [CupPodiumEntry]

    init?(
        sessionID: String,
        gameID: String,
        status: CupGameResultStatus,
        points: [String: Int] = [:],
        errorMessage: String? = nil,
        completedGameIDs: [String] = [],
        podium: [CupPodiumEntry] = []
    ) {
        guard !sessionID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              gameID.range(of: "^[a-z0-9]+(?:-[a-z0-9]+)*$", options: .regularExpression) != nil,
              points.keys.allSatisfy({ !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }),
              points.values.allSatisfy({ $0 >= 0 }),
              completedGameIDs.allSatisfy(CupGameLaunchContext.isValidGameID),
              Set(completedGameIDs).count == completedGameIDs.count,
              status != .cancelled || (points.isEmpty && completedGameIDs.isEmpty && podium.isEmpty),
              status == .completed || (completedGameIDs.isEmpty && podium.isEmpty),
              Set(podium.map(\.recipientID)).count == podium.count,
              status != .error || !(errorMessage ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return nil
        }

        self.sessionID = sessionID
        self.gameID = gameID
        self.status = status
        self.points = points
        self.errorMessage = errorMessage
        self.completedGameIDs = completedGameIDs
        self.podium = podium
    }

    static func completed(
        sessionID: String,
        gameID: String,
        points: [String: Int] = [:],
        completedGameIDs: [String] = [],
        podium: [CupPodiumEntry] = []
    ) -> CupGameResult? {
        CupGameResult(
            sessionID: sessionID,
            gameID: gameID,
            status: .completed,
            points: points,
            completedGameIDs: completedGameIDs,
            podium: podium
        )
    }

    static func cancelled(sessionID: String, gameID: String) -> CupGameResult? {
        CupGameResult(sessionID: sessionID, gameID: gameID, status: .cancelled)
    }

    static func error(sessionID: String, gameID: String, message: String) -> CupGameResult? {
        CupGameResult(sessionID: sessionID, gameID: gameID, status: .error, errorMessage: message)
    }
}

enum CupPhase: Equatable {
    case gameplay
    case complete
    case cancelled
}

struct CupFlowController: Equatable {
    let sessionID: String
    let configuration: MultiplayerSetupConfiguration
    let roundGameIDs: [String]
    let scoringTargetIDs: Set<String>
    private(set) var phase: CupPhase = .gameplay
    private(set) var completedRounds = 0

    var totalRounds: Int { roundGameIDs.count }
    var currentRound: Int {
        phase == .cancelled ? 0 : min(completedRounds + 1, totalRounds)
    }
    var currentGameID: String? {
        guard phase == .gameplay else { return nil }
        return roundGameIDs[safe: completedRounds]
    }

    private init(sessionID: String, configuration: MultiplayerSetupConfiguration, roundGameIDs: [String]) {
        self.sessionID = sessionID
        self.configuration = configuration
        self.roundGameIDs = roundGameIDs
        if configuration.mode == .teams {
            self.scoringTargetIDs = Set(configuration.assignment.playersByTeam.keys)
        } else {
            self.scoringTargetIDs = Set(configuration.players.map(\.id))
        }
    }

    static func start(
        sessionID: String,
        configuration: MultiplayerSetupConfiguration,
        roundGameIDs: [String]
    ) -> CupFlowController? {
        guard !sessionID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              configuration.totalRounds > 0,
              roundGameIDs.count == configuration.totalRounds,
              roundGameIDs.allSatisfy({
                  $0.range(of: "^[a-z0-9]+(?:-[a-z0-9]+)*$", options: .regularExpression) != nil
              }),
              Set(roundGameIDs).count == roundGameIDs.count else {
            return nil
        }
        return CupFlowController(
            sessionID: sessionID,
            configuration: configuration,
            roundGameIDs: roundGameIDs
        )
    }

    var currentLaunchContext: CupGameLaunchContext? {
        guard let gameID = currentGameID else { return nil }
        return CupGameLaunchContext(
            sessionID: sessionID,
            gameID: gameID,
            mode: configuration.mode,
            activePlayers: configuration.players,
            currentRound: currentRound,
            totalRounds: totalRounds,
            seed: CupSessionSeed.androidCompatible(for: sessionID),
            roundGameIDs: completedRounds == 0 ? roundGameIDs : []
        )
    }

    @discardableResult
    mutating func acceptResult(_ result: CupGameResult) -> Bool {
        guard phase == .gameplay,
              result.sessionID == sessionID,
              result.gameID == currentGameID else {
            return false
        }

        switch result.status {
        case .completed:
            guard result.points.keys.allSatisfy(scoringTargetIDs.contains) else { return false }
            if result.completedGameIDs.isEmpty {
                completedRounds += 1
            } else {
                guard completedRounds == 0, result.completedGameIDs == roundGameIDs else { return false }
                completedRounds = totalRounds
            }
            if completedRounds == totalRounds {
                phase = .complete
            }
            return true
        case .cancelled:
            phase = .cancelled
            completedRounds = 0
            return true
        case .error:
            return false
        }
    }

    @discardableResult
    mutating func cancel() -> Bool {
        guard phase == .gameplay else { return false }
        phase = .cancelled
        completedRounds = 0
        return true
    }
}

private extension Collection {
    subscript(safe index: Index) -> Element? {
        indices.contains(index) ? self[index] : nil
    }
}
