import Foundation

struct MiniGameDefinition: Identifiable, Equatable {
    let id: String
    let title: String
    let accentARGB: UInt32
    let artworkKey: String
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
        MiniGameDefinition(id: "memorama-2", title: "Memorama 2", accentARGB: 0xFF7A45A7, artworkKey: "minigame_memorama"),
        MiniGameDefinition(id: "memorama-3", title: "Memorama 3", accentARGB: 0xFF7A45A7, artworkKey: "minigame_memorama"),
        MiniGameDefinition(id: "cruza-calle", title: "Cruza la calle", accentARGB: 0xFF16A9CF, artworkKey: "minigame_cruza_calle"),
        MiniGameDefinition(id: "cruza-calle-2", title: "Cruza la calle 2", accentARGB: 0xFF16A9CF, artworkKey: "minigame_cruza_calle"),
        MiniGameDefinition(id: "cruza-calle-3", title: "Cruza la calle 3", accentARGB: 0xFF16A9CF, artworkKey: "minigame_cruza_calle"),
        MiniGameDefinition(id: "puntos-calma", title: "Puntos de calma", accentARGB: 0xFF4FB5A5, artworkKey: "minigame_puntos_calma"),
        MiniGameDefinition(id: "puntos-calma-2", title: "Puntos de calma 2", accentARGB: 0xFF4FB5A5, artworkKey: "minigame_puntos_calma"),
        MiniGameDefinition(id: "puntos-calma-3", title: "Puntos de calma 3", accentARGB: 0xFF4FB5A5, artworkKey: "minigame_puntos_calma"),
        MiniGameDefinition(id: "frena-tiempo", title: "Frena a tiempo", accentARGB: 0xFF1B2DBA, artworkKey: "minigame_frena_tiempo"),
        MiniGameDefinition(id: "frena-tiempo-2", title: "Frena a tiempo 2", accentARGB: 0xFF1B2DBA, artworkKey: "minigame_frena_tiempo"),
        MiniGameDefinition(id: "frena-tiempo-3", title: "Frena a tiempo 3", accentARGB: 0xFF1B2DBA, artworkKey: "minigame_frena_tiempo")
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
    static let supportedRoundCounts = Set([1, 3, 5])

    static func selectGameIDs(
        availableGameIDs: [String],
        totalRounds: Int,
        seed: UInt64
    ) -> [String]? {
        guard supportedRoundCounts.contains(totalRounds),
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
