import Foundation

protocol GameplayHosting: AnyObject {
    var activeContext: IndividualGameLaunchContext? { get }

    func start(
        context: IndividualGameLaunchContext,
        onResult: @escaping (IndividualGameResult) -> Void
    )

    func releaseActiveSession()
}

protocol GodotAudioSynchronizing: AnyObject {
    func setAudioEnabled(_ enabled: Bool)
    func setAudioEnabledRequestHandler(_ handler: ((Bool) -> Void)?)
}

final class PlaceholderGameplayHostCoordinator: GameplayHosting {
    private(set) var activeContext: IndividualGameLaunchContext?
    private var onResult: ((IndividualGameResult) -> Void)?

    func start(
        context: IndividualGameLaunchContext,
        onResult: @escaping (IndividualGameResult) -> Void
    ) {
        activeContext = context
        self.onResult = onResult
    }

    @discardableResult
    func receive(_ result: IndividualGameResult) -> Bool {
        guard result.context == activeContext else { return false }
        onResult?(result)
        return true
    }

    func releaseActiveSession() {
        activeContext = nil
        onResult = nil
    }
}
