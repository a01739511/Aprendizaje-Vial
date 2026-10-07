import Foundation

protocol CupGameplayHosting: AnyObject {
    var activeContext: CupGameLaunchContext? { get }

    func start(
        context: CupGameLaunchContext,
        onResult: @escaping (CupGameResult) -> Void
    )

    func releaseActiveSession()
}

final class PlaceholderCupGameplayHostCoordinator: CupGameplayHosting {
    private(set) var activeContext: CupGameLaunchContext?
    private var onResult: ((CupGameResult) -> Void)?
    private var didDeliverResult = false
    private let autoCompletesFirstRoundForTesting: Bool

    init(autoCompletesFirstRoundForTesting: Bool = false) {
        self.autoCompletesFirstRoundForTesting = autoCompletesFirstRoundForTesting
    }

    func start(
        context: CupGameLaunchContext,
        onResult: @escaping (CupGameResult) -> Void
    ) {
        activeContext = context
        self.onResult = onResult
        didDeliverResult = false

        guard autoCompletesFirstRoundForTesting, context.currentRound == 1 else { return }
        DispatchQueue.main.async { [weak self] in
            guard let result = CupGameResult.completed(
                sessionID: context.sessionID,
                gameID: context.gameID
            ) else { return }
            _ = self?.receive(result)
        }
    }

    @discardableResult
    func receive(_ result: CupGameResult) -> Bool {
        guard !didDeliverResult,
              let context = activeContext,
              context.sessionID == result.sessionID,
              context.gameID == result.gameID else {
            return false
        }
        didDeliverResult = true
        onResult?(result)
        return true
    }

    func releaseActiveSession() {
        activeContext = nil
        onResult = nil
        didDeliverResult = true
    }
}
