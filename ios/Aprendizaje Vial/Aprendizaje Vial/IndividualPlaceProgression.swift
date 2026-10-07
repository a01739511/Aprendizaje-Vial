import Foundation

struct IndividualLevelState: Equatable {
    let level: Int
    let isCompleted: Bool
    let isSelectable: Bool
}

struct IndividualPlacePopupState: Equatable {
    let placeID: String
    let name: String
    let maxLevelCompleted: Int
    let totalLevels: Int
    let levels: [IndividualLevelState]
}

struct IndividualGlobalProgressState: Equatable {
    let completedLevels: Int
    let totalLevels: Int
    let nextLevel: Int
    let percentage: Int
}

enum IndividualGameFlow: String, Equatable {
    case individual
    case multiplayer
}

enum IndividualGameResultStatus: Equatable {
    case completed
    case cancelled
    case error
}

struct IndividualGameLaunchContext: Equatable {
    let contractVersion: Int
    let sessionID: String
    let gameID: String
    let flow: IndividualGameFlow
    let placeID: String
    let level: Int
    let difficulty: String
}

struct IndividualGameResult {
    let context: IndividualGameLaunchContext
    let status: IndividualGameResultStatus
    let errorMessage: String?

    init(
        context: IndividualGameLaunchContext,
        status: IndividualGameResultStatus,
        errorMessage: String? = nil
    ) {
        self.context = context
        self.status = status
        self.errorMessage = errorMessage
    }
}

struct IndividualPlaceProgression: Equatable {
    private(set) var maxLevelsCompleted: [String: Int] = [:]
    private(set) var activeLaunch: IndividualGameLaunchContext?

    var unlockedPlaceIDs: Set<String> {
        Set(IndividualPlaceManifest.places.filter { isPlaceUnlocked($0.id) }.map(\.id))
    }

    func maxLevelCompleted(for placeID: String) -> Int {
        guard let place = IndividualPlaceManifest.place(id: placeID) else { return 0 }
        return min(maxLevelsCompleted[placeID] ?? 0, place.levels.count)
    }

    func isPlaceUnlocked(_ placeID: String) -> Bool {
        guard let index = IndividualPlaceManifest.places.firstIndex(where: { $0.id == placeID }) else {
            return false
        }
        guard index > 0 else { return true }
        let previousPlace = IndividualPlaceManifest.places[index - 1]
        return maxLevelCompleted(for: previousPlace.id) >= previousPlace.levels.count
    }

    func levelState(placeID: String, level: Int) -> IndividualLevelState? {
        guard let place = IndividualPlaceManifest.place(id: placeID),
              place.levels.contains(where: { $0.level == level }) else { return nil }
        let completed = maxLevelCompleted(for: placeID)
        return IndividualLevelState(
            level: level,
            isCompleted: level <= completed,
            isSelectable: isPlaceUnlocked(placeID) && level <= completed + 1
        )
    }

    func selectableLevels(for placeID: String) -> [Int] {
        guard let place = IndividualPlaceManifest.place(id: placeID), isPlaceUnlocked(placeID) else {
            return []
        }
        let next = maxLevelCompleted(for: placeID) + 1
        return place.levels.map(\.level).filter { $0 <= next }
    }

    func popupState(for placeID: String) -> IndividualPlacePopupState? {
        guard let place = IndividualPlaceManifest.place(id: placeID) else { return nil }
        let completed = maxLevelCompleted(for: placeID)
        return IndividualPlacePopupState(
            placeID: place.id,
            name: place.name,
            maxLevelCompleted: completed,
            totalLevels: place.levels.count,
            levels: place.levels.compactMap { levelState(placeID: placeID, level: $0.level) }
        )
    }

    var globalProgress: IndividualGlobalProgressState {
        let total = IndividualPlaceManifest.places.reduce(0) { $0 + $1.levels.count }
        let completed = IndividualPlaceManifest.places.reduce(0) {
            $0 + maxLevelCompleted(for: $1.id)
        }
        var offset = 0
        var next = total
        for place in IndividualPlaceManifest.places {
            let placeCompleted = maxLevelCompleted(for: place.id)
            if placeCompleted < place.levels.count {
                next = offset + placeCompleted + 1
                break
            }
            offset += place.levels.count
        }
        return IndividualGlobalProgressState(
            completedLevels: completed,
            totalLevels: total,
            nextLevel: min(next, total),
            percentage: total == 0 ? 0 : Int((Double(completed) * 100 / Double(total)).rounded())
        )
    }

    mutating func selectLevel(placeID: String, level: Int) -> IndividualGameLaunchContext? {
        guard let place = IndividualPlaceManifest.place(id: placeID),
              let levelDefinition = place.levels.first(where: { $0.level == level }),
              levelState(placeID: placeID, level: level)?.isSelectable == true else {
            return nil
        }
        let context = IndividualGameLaunchContext(
            contractVersion: 1,
            sessionID: UUID().uuidString,
            gameID: place.gameID,
            flow: .individual,
            placeID: place.id,
            level: levelDefinition.level,
            difficulty: levelDefinition.difficulty
        )
        activeLaunch = context
        return context
    }

    @discardableResult
    mutating func acceptResult(_ result: IndividualGameResult) -> Bool {
        guard let launch = activeLaunch, result.context == launch else { return false }
        activeLaunch = nil

        guard result.status == .completed,
              result.errorMessage == nil,
              launch.contractVersion == 1,
              launch.flow == .individual,
              let place = IndividualPlaceManifest.place(id: launch.placeID),
              place.gameID == launch.gameID,
              let level = place.levels.first(where: { $0.level == launch.level }),
              level.difficulty == launch.difficulty,
              levelState(placeID: launch.placeID, level: launch.level)?.isSelectable == true else {
            return false
        }
        maxLevelsCompleted[launch.placeID] = max(maxLevelCompleted(for: launch.placeID), launch.level)
        return true
    }
}
