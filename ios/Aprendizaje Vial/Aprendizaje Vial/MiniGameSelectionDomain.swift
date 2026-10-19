import Foundation

struct MiniGameDefinition: Identifiable, Equatable {
    let id: String
    let title: String
    let accentARGB: UInt32
    let artworkKey: String
    let minPlayers: Int
    let maxPlayers: Int
    let supportsTeams: Bool

    init(
        id: String,
        title: String,
        accentARGB: UInt32,
        artworkKey: String,
        minPlayers: Int = 2,
        maxPlayers: Int = 4,
        supportsTeams: Bool = true
    ) {
        self.id = id
        self.title = title
        self.accentARGB = accentARGB
        self.artworkKey = artworkKey
        self.minPlayers = minPlayers
        self.maxPlayers = maxPlayers
        self.supportsTeams = supportsTeams
    }

    func supports(players: Int, teams: Bool) -> Bool {
        (minPlayers...maxPlayers).contains(players) && (!teams || supportsTeams)
    }
}

struct MiniGameCatalog: Equatable {
    let games: [MiniGameDefinition]

    init?(games: [MiniGameDefinition]) {
        guard games.allSatisfy({
            !$0.id.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            !$0.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            !$0.artworkKey.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        }) else { return nil }
        guard Set(games.map(\.id)).count == games.count else { return nil }
        self.games = games
    }

    static let android = MiniGameCatalog(games: [
        MiniGameDefinition(id: "memorama", title: "Memorama", accentARGB: 0xFF7A45A7, artworkKey: "minigame_memorama"),
        MiniGameDefinition(id: "carrera-reacciones", title: "Carrera de Reacciones", accentARGB: 0xFF1B2DBA, artworkKey: "minigame_carrera_reacciones")
    ])!
}

struct MiniGameSelectionState: Equatable {
    let selectedIDs: [String]
    let requiredCount: Int

    var canPlay: Bool {
        requiredCount > 0 && selectedIDs.count == requiredCount
    }

    static func normalized(
        selectedIDs: [String],
        availableIDs: Set<String>,
        requiredCount: Int
    ) -> MiniGameSelectionState {
        let safeRequiredCount = max(requiredCount, 0)
        var seen = Set<String>()
        let normalizedIDs = selectedIDs.filter { gameID in
            availableIDs.contains(gameID) && seen.insert(gameID).inserted
        }
        return MiniGameSelectionState(
            selectedIDs: Array(normalizedIDs.prefix(safeRequiredCount)),
            requiredCount: safeRequiredCount
        )
    }

    func toggling(_ gameID: String, availableIDs: Set<String>) -> MiniGameSelectionState {
        guard requiredCount > 0, availableIDs.contains(gameID) else { return self }
        if selectedIDs.contains(gameID) {
            return MiniGameSelectionState(
                selectedIDs: selectedIDs.filter { $0 != gameID },
                requiredCount: requiredCount
            )
        }
        if selectedIDs.count < requiredCount {
            return MiniGameSelectionState(
                selectedIDs: selectedIDs + [gameID],
                requiredCount: requiredCount
            )
        }
        return MiniGameSelectionState(
            selectedIDs: Array(selectedIDs.dropFirst()) + [gameID],
            requiredCount: requiredCount
        )
    }
}

enum MiniGameRoundSelector {
    static func selectGameIDs(
        availableGameIDs: [String],
        totalRounds: Int,
        seed: UInt64
    ) -> [String]? {
        guard totalRounds > 0,
              !availableGameIDs.isEmpty,
              availableGameIDs.allSatisfy({ !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }),
              Set(availableGameIDs).count == availableGameIDs.count,
              availableGameIDs.count >= totalRounds else {
            return nil
        }

        var generator = SplitMix64(seed: seed)
        var shuffled = availableGameIDs
        if shuffled.count > 1 {
            for index in stride(from: shuffled.count - 1, through: 1, by: -1) {
                let otherIndex = Int(generator.next() % UInt64(index + 1))
                shuffled.swapAt(index, otherIndex)
            }
        }
        return Array(shuffled.prefix(totalRounds))
    }
}

private struct SplitMix64 {
    private var state: UInt64

    init(seed: UInt64) {
        state = seed
    }

    mutating func next() -> UInt64 {
        state &+= 0x9E3779B97F4A7C15
        var value = state
        value = (value ^ (value >> 30)) &* 0xBF58476D1CE4E5B9
        value = (value ^ (value >> 27)) &* 0x94D049BB133111EB
        return value ^ (value >> 31)
    }
}
