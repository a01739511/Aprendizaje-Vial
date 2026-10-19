import Foundation

enum MultiplayerPlayerCorner: String, CaseIterable, Equatable {
    case topLeft = "TOP_LEFT"
    case topRight = "TOP_RIGHT"
    case bottomRight = "BOTTOM_RIGHT"
    case bottomLeft = "BOTTOM_LEFT"
}

enum MultiplayerTeam: String, CaseIterable, Equatable {
    case left
    case right
}

enum MultiplayerPlayerNamePolicy {
    static let maximumLength = 18
    static let defaultNames = (1...4).map { "Jugador \($0)" }

    static func normalized(_ name: String?, playerIndex: Int) -> String {
        let trimmed = (name ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let limited = String(trimmed.prefix(maximumLength))
        guard !limited.isEmpty else {
            return defaultNames[min(max(playerIndex, 0), defaultNames.count - 1)]
        }
        return limited
    }
}

struct MultiplayerActivePlayer: Equatable {
    let id: String
    let corner: MultiplayerPlayerCorner
    let teamID: String?
    let displayName: String?

    init(
        id: String,
        corner: MultiplayerPlayerCorner,
        teamID: String?,
        displayName: String? = nil
    ) {
        self.id = id
        self.corner = corner
        self.teamID = teamID
        self.displayName = displayName
    }
}

struct MultiplayerSetupCatalog: Equatable {
    let playerCounts: [Int]
    let modes: [TeamMode]
    let roundCounts: [Int]

    static let android = MultiplayerSetupCatalog(
        playerCounts: [2, 3, 4],
        modes: [.noTeams, .teams],
        roundCounts: [1, 3, 5]
    )

    private init(playerCounts: [Int], modes: [TeamMode], roundCounts: [Int]) {
        self.playerCounts = playerCounts
        self.modes = modes
        self.roundCounts = roundCounts
    }

    /// Keeps configured milestones while filling a partial gap up to the next one.
    func availableRoundCounts(gameCount: Int) -> [Int] {
        guard gameCount > 0 else { return [] }

        let configuredCounts = roundCounts.sorted()
        var availableCounts = configuredCounts.filter { $0 <= gameCount }
        if configuredCounts.contains(where: { $0 > gameCount }) {
            let nextCount = (availableCounts.last ?? 0) + 1
            if nextCount <= gameCount {
                availableCounts.append(contentsOf: nextCount...gameCount)
            }
        }
        return availableCounts
    }
}

struct MultiplayerPlayerAssignment: Equatable {
    let mode: TeamMode
    let players: [MultiplayerActivePlayer]
    let playersByTeam: [String: [String]]

    private init(mode: TeamMode, players: [MultiplayerActivePlayer]) {
        self.mode = mode
        self.players = players
        switch mode {
        case .noTeams:
            playersByTeam = [:]
        case .teams:
            playersByTeam = Dictionary(
                uniqueKeysWithValues: MultiplayerTeam.allCases.compactMap { team in
                    let playerIDs = players.filter { $0.teamID == team.rawValue }.map(\.id)
                    return playerIDs.isEmpty ? nil : (team.rawValue, playerIDs)
                }
            )
        }
    }

    static func make(
        playerCount: Int,
        mode: TeamMode,
        playerNames: [String] = []
    ) -> MultiplayerPlayerAssignment? {
        let fixedPlayers: [(id: String, corner: MultiplayerPlayerCorner, team: MultiplayerTeam)] = [
            ("P1", .bottomRight, .right),
            ("P2", .topLeft, .left),
            ("P3", .topRight, .right),
            ("P4", .bottomLeft, .left)
        ]
        guard (2...fixedPlayers.count).contains(playerCount),
              playerNames.isEmpty || playerNames.count == playerCount else { return nil }

        let players = fixedPlayers.prefix(playerCount).enumerated().map { index, fixed in
            MultiplayerActivePlayer(
                id: fixed.id,
                corner: fixed.corner,
                teamID: mode == .teams ? fixed.team.rawValue : nil,
                displayName: playerNames.isEmpty
                    ? nil
                    : MultiplayerPlayerNamePolicy.normalized(playerNames[index], playerIndex: index)
            )
        }
        return MultiplayerPlayerAssignment(
            mode: mode,
            players: players
        )
    }
}

struct MultiplayerSetupConfiguration: Equatable {
    let assignment: MultiplayerPlayerAssignment
    let totalRounds: Int

    var mode: TeamMode { assignment.mode }
    var players: [MultiplayerActivePlayer] { assignment.players }
    var playerCount: Int { players.count }

    init?(
        playerCount: Int,
        mode: TeamMode,
        totalRounds: Int,
        playerNames: [String] = []
    ) {
        guard totalRounds > 0,
              let assignment = MultiplayerPlayerAssignment.make(
                playerCount: playerCount,
                  mode: mode,
                  playerNames: playerNames
              ) else { return nil }
        self.assignment = assignment
        self.totalRounds = totalRounds
    }
}
