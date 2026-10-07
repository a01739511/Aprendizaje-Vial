import Combine
import AVFoundation
import Foundation

enum AppWindowSizeClass: Equatable {
    case compact
    case regular
}

struct InfoPopupLayoutMetrics: Equatable {
    let isCompact: Bool
    let widthFraction: CGFloat
    let heightFraction: CGFloat
}

enum InfoPopupLayoutPolicy {
    static func metrics(for size: CGSize) -> InfoPopupLayoutMetrics {
        let compact = size.width < 760 || size.height < 760
        return InfoPopupLayoutMetrics(
            isCompact: compact,
            widthFraction: compact ? 0.90 : 0.82,
            heightFraction: compact ? 0.94 : 0.90
        )
    }
}

enum InfoPopupTransitionDirection: Equatable {
    case open
    case close
}

struct InfoPopupTransitionFrame: Equatable {
    let alpha: Double
    let scale: CGFloat
}

struct InfoPopupTimingCurve: Equatable {
    let x1: CGFloat
    let y1: CGFloat
    let x2: CGFloat
    let y2: CGFloat
}

struct InfoPopupTransitionPlan: Equatable {
    let direction: InfoPopupTransitionDirection
    let durationMilliseconds: Int
    let overshootFraction: CGFloat
    let overshootTimingCurve: InfoPopupTimingCurve
    let settleTimingCurve: InfoPopupTimingCurve
    let start: InfoPopupTransitionFrame
    let end: InfoPopupTransitionFrame
    let overshootScale: CGFloat
    let isImmediate: Bool
}

enum InfoPopupTransitionPolicy {
    static func plan(
        profile: MotionProfile,
        direction: InfoPopupTransitionDirection
    ) -> InfoPopupTransitionPlan {
        let initialScale: CGFloat
        let overshootScale: CGFloat
        let durationMilliseconds: Int
        switch profile {
        case .full:
            initialScale = 0.88
            overshootScale = 1.035
            durationMilliseconds = 150
        case .reduced:
            initialScale = 0.94
            overshootScale = 1.01
            durationMilliseconds = 75
        case .off:
            initialScale = 1
            overshootScale = 1
            durationMilliseconds = 0
        }

        let hidden = InfoPopupTransitionFrame(alpha: 0, scale: initialScale)
        let visible = InfoPopupTransitionFrame(alpha: 1, scale: 1)
        let target: InfoPopupTransitionFrame
        switch direction {
        case .open: target = visible
        case .close: target = hidden
        }
        let isImmediate = profile == .off
        return InfoPopupTransitionPlan(
            direction: direction,
            durationMilliseconds: durationMilliseconds,
            overshootFraction: 0.62,
            overshootTimingCurve: InfoPopupTimingCurve(x1: 0.4, y1: 0, x2: 0.2, y2: 1),
            settleTimingCurve: InfoPopupTimingCurve(x1: 0, y1: 0, x2: 0.2, y2: 1),
            start: isImmediate ? target : (direction == .open ? hidden : visible),
            end: target,
            overshootScale: overshootScale,
            isImmediate: isImmediate
        )
    }
}

struct AppWindowLayoutPolicy {
    static func sizeClass(for size: CGSize) -> AppWindowSizeClass {
        size.width < 760 || size.height < 460 ? .compact : .regular
    }

    static func multiplayerSetup(for size: CGSize) -> MultiplayerSetupLayoutMetrics {
        let sizeClass = sizeClass(for: size)

        if sizeClass == .compact {
            let cardGap: CGFloat = 12
            let rowWidth = size.width * 0.92
            let cardHeight = min(
                min(max(size.height * 0.95, 240), 256),
                max(size.height - 118, 0)
            )
            return MultiplayerSetupLayoutMetrics(
                sizeClass: sizeClass,
                rowWidth: rowWidth,
                cardWidth: (rowWidth - cardGap * 2) / 3,
                cardHeight: cardHeight,
                cardGap: cardGap,
                rowTop: 58 + max(size.height - 118 - cardHeight, 0) / 2,
                actionButtonWidth: min(size.width * 0.24, size.width),
                actionButtonHeight: 52,
                actionButtonCenterY: size.height - 8 - 26
            )
        }

        let cardGap: CGFloat = 36
        let cardWidth = min(size.width * 0.27, 500)
        let safeTop: CGFloat = 92
        let safeBottom = max(size.height - 22, safeTop)
        let availableHeight = max(safeBottom - safeTop, 0)
        let actionButtonHeight: CGFloat = 82
        let cardButtonGap: CGFloat = 24
        let cardHeight = min(
            max(availableHeight - actionButtonHeight - cardButtonGap * 2, 1),
            540
        )
        let contentHeight = cardHeight + actionButtonHeight + cardButtonGap * 2
        let rowTop = safeTop + max(availableHeight - contentHeight, 0) / 2
        let buttonBandTop = rowTop + cardHeight + cardButtonGap
        let actionButtonCenterY = (buttonBandTop + safeBottom) / 2

        return MultiplayerSetupLayoutMetrics(
            sizeClass: sizeClass,
            rowWidth: cardWidth * 3 + cardGap * 2,
            cardWidth: cardWidth,
            cardHeight: cardHeight,
            cardGap: cardGap,
            rowTop: rowTop,
            actionButtonWidth: size.width * 0.28,
            actionButtonHeight: actionButtonHeight,
            actionButtonCenterY: actionButtonCenterY
        )
    }
}

struct MultiplayerSetupLayoutMetrics: Equatable {
    let sizeClass: AppWindowSizeClass
    let rowWidth: CGFloat
    let cardWidth: CGFloat
    let cardHeight: CGFloat
    let cardGap: CGFloat
    let rowTop: CGFloat
    let actionButtonWidth: CGFloat
    let actionButtonHeight: CGFloat
    let actionButtonCenterY: CGFloat

    var cardBottom: CGFloat { rowTop + cardHeight }
    var actionButtonTop: CGFloat { actionButtonCenterY - actionButtonHeight / 2 }
    var actionButtonBottom: CGFloat { actionButtonCenterY + actionButtonHeight / 2 }
}

struct HomeActionEffects {
    private let signalConfirmationSFX: () -> Void

    init(signalConfirmationSFX: @escaping () -> Void) {
        self.signalConfirmationSFX = signalConfirmationSFX
    }

    func perform(isEnabled: Bool = true, action: () -> Void) {
        guard isEnabled else { return }
        signalConfirmationSFX()
        action()
    }
}

struct FundacionAdoInfoLinkAction {
    private let dependencies: AppDependencies
    private let signalConfirmationSFX: () -> Void

    init(dependencies: AppDependencies, signalConfirmationSFX: (() -> Void)? = nil) {
        self.dependencies = dependencies
        self.signalConfirmationSFX = signalConfirmationSFX ?? dependencies.signalHomeActionSFX
    }

    func perform(onResult: @escaping (String?) -> Void) {
        let effects = HomeActionEffects(
            signalConfirmationSFX: signalConfirmationSFX
        )
        effects.perform {
            FundacionAdoInfoLinkContract.open(
                using: dependencies.launchExternalURL,
                onResult: onResult
            )
        }
    }
}

struct HomeMusicMuteLineLayout: Equatable {
    let start: CGPoint
    let end: CGPoint
    let strokeWidth: CGFloat

    init(size: CGSize) {
        start = CGPoint(x: size.width * 0.16, y: size.height * 0.09)
        end = CGPoint(x: size.width * 0.90, y: size.height * 0.83)
        strokeWidth = min(size.width, size.height) * 0.105
    }
}

enum AppDestinationTransitionPolicy: Equatable {
    case contentFade

    var fadesOut: Bool { false }

    var duration: TimeInterval {
        switch self {
        case .contentFade: return 0.22
        }
    }

    static func entering(_ route: AppRoute) -> AppDestinationTransitionPolicy {
        switch route {
        case .home, .individual, .individualGameplay, .multiplayerSetup, .miniGames, .cupGameplay:
            return .contentFade
        }
    }
}

enum AppRoute: String, CaseIterable, Hashable {
    case home
    case individual
    case individualGameplay
    case multiplayerSetup
    case miniGames
    case cupGameplay
}

enum AppOverlay: Equatable {
    case info
}

enum AppBackNavigationResult: Equatable {
    case overlayDismissed
    case navigated(AppRoute)
    case noNavigation
}

enum TeamMode: String, Equatable {
    case noTeams = "NO_TEAMS"
    case teams = "TEAMS"
}

struct RunSettings: Equatable {
    var musicEnabled = true
    var playerCount = 2
    var teamMode: TeamMode = .noTeams
    var roundCount = 3
}

struct ProgressStore: Equatable {
    var records: [String] = []
}

struct CupStore: Equatable {
    var entries: [String] = []
}

struct SelectionStore: Equatable {
    var selectedIDs: [String] = []
}

final class AppComposition: ObservableObject {
    let audioSession: AudioSessionController
    private let gameplayHost: GameplayHosting
    private let cupGameplayHost: CupGameplayHosting
    private let makeCupSessionID: () -> String

    @Published private(set) var route: AppRoute = .home
    @Published private(set) var overlay: AppOverlay?
    @Published private(set) var individualPopupPlaceID: String?
    @Published private(set) var introVisible = true
    @Published var settings = RunSettings()
    @Published var progressStore = ProgressStore()
    @Published private(set) var individualProgression = IndividualPlaceProgression()
    @Published private(set) var multiplayerConfiguration: MultiplayerSetupConfiguration?
    @Published private(set) var cupController: CupFlowController?
    @Published private(set) var cupGameplayContext: CupGameLaunchContext?
    @Published var cupStore = CupStore()
    @Published var selectionStore = SelectionStore()

    init(
        audioSession: AudioSessionController? = nil,
        gameplayHost: GameplayHosting = PlaceholderGameplayHostCoordinator(),
        cupGameplayHost: CupGameplayHosting = PlaceholderCupGameplayHostCoordinator(),
        makeCupSessionID: @escaping () -> String = { "cup-\(UUID().uuidString.lowercased())" }
    ) {
        self.audioSession = audioSession ?? .live()
        self.gameplayHost = gameplayHost
        self.cupGameplayHost = cupGameplayHost
        self.makeCupSessionID = makeCupSessionID
    }

    deinit {
        gameplayHost.releaseActiveSession()
        cupGameplayHost.releaseActiveSession()
        audioSession.close()
    }

    @discardableResult
    func navigate(to destination: AppRoute) -> Bool {
        guard Self.allowsTransition(from: route, to: destination) else { return false }
        guard destination != .individualGameplay || gameplayHost.activeContext != nil else {
            return false
        }
        guard destination != .cupGameplay || cupGameplayContext != nil else {
            return false
        }

        if route == .multiplayerSetup, destination == .miniGames {
            guard let configuration = MultiplayerSetupConfiguration(
                playerCount: settings.playerCount,
                mode: settings.teamMode,
                totalRounds: settings.roundCount
            ) else { return false }
            multiplayerConfiguration = configuration
        }

        if route == .home, destination == .multiplayerSetup {
            resetMultiplayerSetupDraft()
        }

        if route == .multiplayerSetup, destination == .home {
            resetMultiplayerSetupDraft()
        }

        if route == .cupGameplay, destination != .cupGameplay {
            cancelCupGameplaySession()
            if destination == .home {
                resetMultiplayerSetupDraft()
            }
        }

        if route == .individualGameplay, destination != .individualGameplay {
            gameplayHost.releaseActiveSession()
        }

        route = destination
        synchronizeAudioDestination()
        return true
    }

    func presentInfo() {
        overlay = .info
    }

    func dismissOverlay() {
        overlay = nil
    }

    @discardableResult
    func confirmMiniGameSelection(
        _ candidateIDs: [String],
        onReady: ([String]) -> Void
    ) -> Bool {
        guard route == .miniGames, let configuration = multiplayerConfiguration else {
            return false
        }
        let selection = MiniGameSelectionState.normalized(
            selectedIDs: candidateIDs,
            availableIDs: Set(MiniGameCatalog.android.games.map(\.id)),
            requiredCount: configuration.totalRounds
        )
        selectionStore.selectedIDs = selection.selectedIDs
        guard selection.canPlay else { return false }
        onReady(selection.selectedIDs)
        return true
    }

    @discardableResult
    func startMultiplayerCup(roundGameIDs: [String]) -> Bool {
        guard route == .miniGames,
              let configuration = multiplayerConfiguration else {
            return false
        }
        let selection = MiniGameSelectionState.normalized(
            selectedIDs: roundGameIDs,
            availableIDs: Set(MiniGameCatalog.android.games.map(\.id)),
            requiredCount: configuration.totalRounds
        )
        guard selection.canPlay,
              selection.selectedIDs == roundGameIDs,
              let cup = CupFlowController.start(
                  sessionID: makeCupSessionID(),
                  configuration: configuration,
                  roundGameIDs: selection.selectedIDs
              ),
              let context = cup.currentLaunchContext else {
            return false
        }

        selectionStore.selectedIDs = selection.selectedIDs
        cupGameplayHost.releaseActiveSession()
        cupController = cup
        cupGameplayContext = context
        guard navigate(to: .cupGameplay) else {
            cancelCupGameplaySession()
            return false
        }
        cupGameplayHost.start(context: context) { [weak self] result in
            self?.handleCupGameplayResult(result, expectedContext: context)
        }
        return true
    }

    func presentIndividualPlacePopup(placeID: String) {
        guard IndividualPlaceManifest.place(id: placeID) != nil,
              individualProgression.isPlaceUnlocked(placeID) else { return }
        individualPopupPlaceID = placeID
    }

    func dismissIndividualPlacePopup() {
        individualPopupPlaceID = nil
    }

    func selectIndividualLevel(placeID: String, level: Int) -> IndividualGameLaunchContext? {
        var progression = individualProgression
        let context = progression.selectLevel(placeID: placeID, level: level)
        individualProgression = progression
        return context
    }

    @discardableResult
    func launchIndividualGameplay(placeID: String, level: Int) -> Bool {
        guard route == .individual,
              let context = selectIndividualLevel(placeID: placeID, level: level) else {
            return false
        }

        gameplayHost.start(context: context) { [weak self] result in
            self?.handleIndividualGameplayResult(result, expectedContext: context)
        }
        dismissIndividualPlacePopup()
        guard navigate(to: .individualGameplay) else {
            gameplayHost.releaseActiveSession()
            return false
        }
        return true
    }

    @discardableResult
    func finishIndividualGameplayPlaceholder() -> Bool {
        guard route == .individualGameplay else { return false }
        return navigate(to: .individual)
    }

    @discardableResult
    func finishCupGameplayPlaceholder() -> Bool {
        guard route == .cupGameplay else { return false }
        return navigate(to: .multiplayerSetup)
    }

    @discardableResult
    func acceptIndividualResult(_ result: IndividualGameResult) -> Bool {
        var progression = individualProgression
        let accepted = progression.acceptResult(result)
        individualProgression = progression
        return accepted
    }

    #if DEBUG
    func prepareSecondaryPlaceAccessibilityFixture() {
        for level in 1...5 {
            guard let context = selectIndividualLevel(placeID: "G2", level: level),
                  acceptIndividualResult(IndividualGameResult(context: context, status: .completed)) else {
                return
            }
        }
        guard navigate(to: .individual) else { return }
        presentIndividualPlacePopup(placeID: "G9")
    }
    #endif

    func handleBack() -> AppBackNavigationResult {
        if overlay != nil {
            dismissOverlay()
            return .overlayDismissed
        }

        if individualPopupPlaceID != nil {
            dismissIndividualPlacePopup()
            return .overlayDismissed
        }

        let destination: AppRoute
        switch route {
        case .individual, .multiplayerSetup:
            destination = .home
        case .individualGameplay:
            destination = .individual
        case .miniGames:
            destination = .multiplayerSetup
        case .cupGameplay:
            destination = .home
        case .home:
            return .noNavigation
        }

        return navigate(to: destination) ? .navigated(destination) : .noNavigation
    }

    func finishIntro() {
        introVisible = false
        audioSession.startAfterIntro()
        synchronizeAudioDestination()
    }

    func setAppActive(_ active: Bool) {
        if active {
            audioSession.onLifecycleResumed()
        } else {
            audioSession.onLifecyclePaused()
        }
    }

    func audioInterruptionBegan() {
        audioSession.onAudioInterruptionBegan()
    }

    func audioInterruptionEnded(shouldResume: Bool) {
        audioSession.onAudioInterruptionEnded(shouldResume: shouldResume)
    }

    func handleAudioInterruption(_ notification: Notification) {
        guard let rawType = notification.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: rawType) else { return }

        switch type {
        case .began:
            audioInterruptionBegan()
        case .ended:
            let rawOptions = notification.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt ?? 0
            let options = AVAudioSession.InterruptionOptions(rawValue: rawOptions)
            audioInterruptionEnded(shouldResume: options.contains(.shouldResume))
        @unknown default:
            break
        }
    }

    func setMusicEnabled(_ enabled: Bool, animationProfile: MotionProfile = .full) {
        settings.musicEnabled = enabled
        audioSession.setMusicEnabled(enabled, animationProfile: animationProfile)
    }

    func toggleMusic(animationProfile: MotionProfile) {
        setMusicEnabled(!settings.musicEnabled, animationProfile: animationProfile)
    }

    func setAudioAnimationProfile(_ profile: MotionProfile) {
        audioSession.setAnimationProfile(profile)
    }

    private func synchronizeAudioDestination() {
        let destination: AudioDestination
        switch route {
        case .home: destination = .home
        case .individual: destination = .individualMap
        case .individualGameplay: destination = .individualGameplay
        case .multiplayerSetup: destination = .multiplayerSetup
        case .miniGames: destination = .miniGames
        case .cupGameplay: destination = .cupGameplay
        }
        audioSession.setDestination(destination)
    }

    private func handleIndividualGameplayResult(
        _ result: IndividualGameResult,
        expectedContext: IndividualGameLaunchContext
    ) {
        guard route == .individualGameplay,
              gameplayHost.activeContext == expectedContext,
              result.context == expectedContext else {
            return
        }

        _ = acceptIndividualResult(result)
        _ = navigate(to: .individual)
    }

    private func handleCupGameplayResult(
        _ result: CupGameResult,
        expectedContext: CupGameLaunchContext
    ) {
        guard route == .cupGameplay,
              cupGameplayContext == expectedContext,
              cupGameplayHost.activeContext == expectedContext,
              var cup = cupController,
              cup.acceptResult(result) else {
            return
        }

        cupController = cup
        switch cup.phase {
        case .gameplay:
            guard let nextContext = cup.currentLaunchContext else { return }
            cupGameplayContext = nextContext
            cupGameplayHost.start(context: nextContext) { [weak self] result in
                self?.handleCupGameplayResult(result, expectedContext: nextContext)
            }
        case .complete:
            cupGameplayHost.releaseActiveSession()
            cupController = nil
            cupGameplayContext = nil
            _ = navigate(to: .multiplayerSetup)
        case .cancelled:
            cupGameplayHost.releaseActiveSession()
            cupController = nil
            cupGameplayContext = nil
            resetMultiplayerSetupDraft()
            _ = navigate(to: .home)
        }
    }

    private func cancelCupGameplaySession() {
        if var cup = cupController {
            _ = cup.cancel()
            cupController = cup
        }
        cupGameplayHost.releaseActiveSession()
        cupController = nil
        cupGameplayContext = nil
    }

    private func resetMultiplayerSetupDraft() {
        settings.playerCount = 2
        settings.teamMode = .noTeams
        settings.roundCount = 3
        selectionStore.selectedIDs = []
        multiplayerConfiguration = nil
    }

    private static func allowsTransition(from source: AppRoute, to destination: AppRoute) -> Bool {
        if source == destination { return true }

        switch (source, destination) {
        case (.home, .individual),
             (.home, .multiplayerSetup),
             (.individual, .home),
             (.individual, .individualGameplay),
             (.individualGameplay, .individual),
             (.multiplayerSetup, .home),
             (.multiplayerSetup, .miniGames),
             (.miniGames, .multiplayerSetup),
             (.miniGames, .cupGameplay),
             (.cupGameplay, .home),
             (.cupGameplay, .multiplayerSetup):
            return true
        default:
            return false
        }
    }
}
