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
    let headerHeight: CGFloat
    let headerSideInset: CGFloat
    let headerLogoWidth: CGFloat
    let headerLogoHeight: CGFloat
    let headerGap: CGFloat
    let headerSubtitleFontSize: CGFloat
    let headerCloseButtonSize: CGFloat
    let contentHorizontalPadding: CGFloat
    let contentVerticalPadding: CGFloat
    let contentBottomPadding: CGFloat
    let introFontSize: CGFloat
    let introLineHeight: CGFloat
    let introToSectionSpacing: CGFloat
    let sectionRuleSpacing: CGFloat
    let sectionFontSize: CGFloat
    let sectionToCardsSpacing: CGFloat
    let cardRowSpacing: CGFloat
    let cardColumnSpacing: CGFloat
    let cardHeight: CGFloat
    let cardIconSize: CGFloat
    let cardIconStartPadding: CGFloat
    let cardTextStartPadding: CGFloat
    let cardTextEndPadding: CGFloat
    let cardTitleFontSize: CGFloat
    let cardTitleLineHeight: CGFloat
    let cardTitleToDescriptionSpacing: CGFloat
    let cardDescriptionFontSize: CGFloat
    let cardDescriptionLineHeight: CGFloat
    let cardsToButtonSpacing: CGFloat
    let buttonWidthFraction: CGFloat
    let buttonHeight: CGFloat
    let buttonFontSize: CGFloat
}

enum InfoPopupLayoutPolicy {
    static func metrics(for size: CGSize) -> InfoPopupLayoutMetrics {
        let compact = size.width < 760 || size.height < 760
        if compact {
            return InfoPopupLayoutMetrics(
                isCompact: true,
                widthFraction: 0.86,
                heightFraction: 0.94,
                headerHeight: 68,
                headerSideInset: 16,
                headerLogoWidth: 204,
                headerLogoHeight: 28,
                headerGap: 12,
                headerSubtitleFontSize: 12,
                headerCloseButtonSize: 36,
                contentHorizontalPadding: 18,
                contentVerticalPadding: 10,
                contentBottomPadding: 10,
                introFontSize: 13,
                introLineHeight: 17,
                introToSectionSpacing: 9,
                sectionRuleSpacing: 14,
                sectionFontSize: 17,
                sectionToCardsSpacing: 8,
                cardRowSpacing: 10,
                cardColumnSpacing: 12,
                cardHeight: 84,
                cardIconSize: 64,
                cardIconStartPadding: 10,
                cardTextStartPadding: 8,
                cardTextEndPadding: 12,
                cardTitleFontSize: 12,
                cardTitleLineHeight: 14,
                cardTitleToDescriptionSpacing: 5,
                cardDescriptionFontSize: 10.5,
                cardDescriptionLineHeight: 13,
                cardsToButtonSpacing: 10,
                buttonWidthFraction: 0.42,
                buttonHeight: 40,
                buttonFontSize: 12
            )
        }

        return InfoPopupLayoutMetrics(
            isCompact: false,
            widthFraction: 0.82,
            heightFraction: 0.90,
            headerHeight: 114,
            headerSideInset: 35,
            headerLogoWidth: 277,
            headerLogoHeight: 38,
            headerGap: 24,
            headerSubtitleFontSize: 18,
            headerCloseButtonSize: 44,
            contentHorizontalPadding: 54,
            contentVerticalPadding: 32,
            contentBottomPadding: 16,
            introFontSize: 18,
            introLineHeight: 25,
            introToSectionSpacing: 24,
            sectionRuleSpacing: 22,
            sectionFontSize: 23,
            sectionToCardsSpacing: 20,
            cardRowSpacing: 16,
            cardColumnSpacing: 20,
            cardHeight: 156,
            cardIconSize: 116,
            cardIconStartPadding: 22,
            cardTextStartPadding: 20,
            cardTextEndPadding: 22,
            cardTitleFontSize: 17,
            cardTitleLineHeight: 21,
            cardTitleToDescriptionSpacing: 10,
            cardDescriptionFontSize: 15,
            cardDescriptionLineHeight: 20,
            cardsToButtonSpacing: 28,
            buttonWidthFraction: 0.36,
            buttonHeight: 58,
            buttonFontSize: 16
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

    static func chromeEdgeInset(for size: CGSize, regularInset: CGFloat) -> CGFloat {
        sizeClass(for: size) == .compact ? 24 : regularInset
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
            let rowTop = 58 + max(size.height - 118 - cardHeight, 0) / 2
            let buttonHeight: CGFloat = 52
            let buttonBandTop = rowTop + cardHeight
            let buttonBandHeight = max(size.height - buttonBandTop, 0)
            let buttonTop = buttonBandHeight >= buttonHeight
                ? buttonBandTop + (buttonBandHeight - buttonHeight) / 2
                : size.height - 8 - buttonHeight
            return MultiplayerSetupLayoutMetrics(
                sizeClass: sizeClass,
                rowWidth: rowWidth,
                cardWidth: (rowWidth - cardGap * 2) / 3,
                cardHeight: cardHeight,
                cardGap: cardGap,
                rowTop: rowTop,
                actionButtonWidth: min(size.width * 0.24, size.width),
                actionButtonHeight: buttonHeight,
                actionButtonCenterY: buttonTop + buttonHeight / 2
            )
        }

        let cardGap: CGFloat = 36
        let cardWidth = min(size.width * 0.27, 500)
        let safeTop: CGFloat = 92
        let safeBottom = max(size.height - 22, safeTop)
        let availableHeight = max(safeBottom - safeTop, 0)
        let actionButtonHeight: CGFloat = 82
        let cardButtonGap: CGFloat = 24
        let referenceCardHeight = min(
            max(availableHeight - actionButtonHeight - cardButtonGap * 2, 1),
            540
        )
        let cardHeight = min(referenceCardHeight, 500)
        let referenceContentHeight = referenceCardHeight + actionButtonHeight + cardButtonGap * 2
        let referenceExtraSpace = max(availableHeight - referenceContentHeight, 0)
        let referenceRowTop = safeTop + referenceExtraSpace / 2
        let rowTop = referenceRowTop + referenceCardHeight - cardHeight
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
        case .home, .individual, .individualGameplay, .multiplayerSetup, .miniGames, .cupGameplay, .store:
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
    case store
}

struct GameplayPlatformTransitionPlan: Equatable {
    let fadeInMilliseconds: Int
    let coverHoldMilliseconds: Int
    let fadeOutMilliseconds: Int

    init(fadeInMilliseconds: Int, coverHoldMilliseconds: Int, fadeOutMilliseconds: Int) {
        self.fadeInMilliseconds = fadeInMilliseconds
        self.coverHoldMilliseconds = coverHoldMilliseconds
        self.fadeOutMilliseconds = fadeOutMilliseconds
    }

    init(fadeDurationMilliseconds: Int, blackHoldMilliseconds: Int) {
        self.init(
            fadeInMilliseconds: fadeDurationMilliseconds,
            coverHoldMilliseconds: blackHoldMilliseconds,
            fadeOutMilliseconds: fadeDurationMilliseconds
        )
    }

    var fadeDurationMilliseconds: Int { fadeInMilliseconds }
    var blackHoldMilliseconds: Int { coverHoldMilliseconds }

    var isImmediate: Bool {
        fadeInMilliseconds == 0 && coverHoldMilliseconds == 0 && fadeOutMilliseconds == 0
    }
}

enum GameplayPlatformTransitionPolicy {
    static func crossesBoundary(from: AppRoute, to: AppRoute) -> Bool {
        let startsInGodot = from == .individualGameplay || from == .cupGameplay
        let endsInGodot = to == .individualGameplay || to == .cupGameplay
        return startsInGodot != endsInGodot
    }

    static func plan(for profile: MotionProfile) -> GameplayPlatformTransitionPlan {
        switch profile {
        case .full:
            GameplayPlatformTransitionPlan(fadeInMilliseconds: 165, coverHoldMilliseconds: 80, fadeOutMilliseconds: 165)
        case .reduced:
            GameplayPlatformTransitionPlan(fadeInMilliseconds: 83, coverHoldMilliseconds: 40, fadeOutMilliseconds: 83)
        case .off:
            GameplayPlatformTransitionPlan(fadeInMilliseconds: 0, coverHoldMilliseconds: 0, fadeOutMilliseconds: 0)
        }
    }
}

typealias AppRouteTransitionHandler = (AppRoute, @escaping () -> Void) -> Void

enum AppOverlay: Equatable {
    case info
    case login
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
    var musicEnabled: Bool
    var playerCount = 2
    var teamMode: TeamMode = .noTeams
    var roundCount = 2
    var playerNames = MultiplayerPlayerNamePolicy.defaultNames

    init(musicEnabled: Bool = true) {
        self.musicEnabled = musicEnabled
    }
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

enum StoreItemCategory: String, CaseIterable, Equatable, Identifiable {
    case characters
    case vehicles
    case accessories

    var id: String { rawValue }
}

enum StoreCategoryFilter: String, CaseIterable, Identifiable {
    case all = "TODOS"
    case characters = "PERSONAJES"
    case vehicles = "VEHÍCULOS"
    case accessories = "ACCESORIOS"

    var id: String { rawValue }

    var itemCategory: StoreItemCategory? {
        switch self {
        case .all: nil
        case .characters: .characters
        case .vehicles: .vehicles
        case .accessories: .accessories
        }
    }
}

enum StoreMobilityIcon: Equatable {
    case person
    case bus
    case shield
    case visibility
}

struct StoreItemDefinition: Identifiable, Equatable {
    let id: String
    let name: String
    let description: String
    let category: StoreItemCategory
    let icon: StoreMobilityIcon
    let cost: Int
}

enum StoreCatalog {
    static let items = [
        StoreItemDefinition(
            id: "road_patrol",
            name: "Patrulla vial",
            description: "Promueve la seguridad en cada camino.",
            category: .characters,
            icon: .person,
            cost: 350
        ),
        StoreItemDefinition(
            id: "school_bus",
            name: "Autobús escolar",
            description: "Transporte seguro para todos.",
            category: .vehicles,
            icon: .bus,
            cost: 800
        ),
        StoreItemDefinition(
            id: "safety_helmet",
            name: "Casco seguro",
            description: "Protección que salva vidas.",
            category: .accessories,
            icon: .shield,
            cost: 250
        ),
        StoreItemDefinition(
            id: "reflective_vest",
            name: "Chaleco reflectante",
            description: "Visible de día, seguro de noche.",
            category: .accessories,
            icon: .visibility,
            cost: 200
        )
    ]
}

struct StoreInventory: Equatable {
    var coins = 1_250
    var ownedItemIDs: Set<String> = []
}

final class AppComposition: ObservableObject {
    private static let musicEnabledPreferenceKey = "audio.music.enabled"

    let audioSession: AudioSessionController
    private let gameplayHost: GameplayHosting
    private let cupGameplayHost: CupGameplayHosting
    private let makeCupSessionID: () -> String
    private let userDefaults: UserDefaults
    private var routeTransitionHandler: AppRouteTransitionHandler?

    @Published private(set) var route: AppRoute = .home
    @Published private(set) var overlay: AppOverlay?
    @Published private(set) var individualPopupPlaceID: String?
    @Published private(set) var introVisible = true
    @Published var settings: RunSettings
    @Published var progressStore = ProgressStore()
    @Published private(set) var individualProgression = IndividualPlaceProgression()
    @Published private(set) var multiplayerConfiguration: MultiplayerSetupConfiguration?
    @Published private(set) var cupController: CupFlowController?
    @Published private(set) var cupGameplayContext: CupGameLaunchContext?
    @Published var cupStore = CupStore()
    @Published var selectionStore = SelectionStore()
    @Published private(set) var storeInventory = StoreInventory()
    @Published var selectedStoreCategory = StoreCategoryFilter.all

    init(
        audioSession: AudioSessionController? = nil,
        gameplayHost: GameplayHosting = PlaceholderGameplayHostCoordinator(),
        cupGameplayHost: CupGameplayHosting = PlaceholderCupGameplayHostCoordinator(),
        makeCupSessionID: @escaping () -> String = { "cup-\(UUID().uuidString.lowercased())" },
        userDefaults: UserDefaults = .standard
    ) {
        let resolvedAudioSession = audioSession ?? .live()
        self.audioSession = resolvedAudioSession
        self.gameplayHost = gameplayHost
        self.cupGameplayHost = cupGameplayHost
        self.makeCupSessionID = makeCupSessionID
        self.userDefaults = userDefaults
        let musicEnabled = userDefaults.object(forKey: Self.musicEnabledPreferenceKey) as? Bool ?? true
        settings = RunSettings(musicEnabled: musicEnabled)
        if !musicEnabled {
            resolvedAudioSession.setMusicEnabled(false, animationProfile: .off)
        }
        let handleGodotAudioRequest: (Bool) -> Void = { [weak self] enabled in
            guard let self else { return }
            if Thread.isMainThread {
                self.setMusicEnabled(enabled)
            } else {
                DispatchQueue.main.async { self.setMusicEnabled(enabled) }
            }
        }
        (gameplayHost as? GodotAudioSynchronizing)?.setAudioEnabledRequestHandler(handleGodotAudioRequest)
        (cupGameplayHost as? GodotAudioSynchronizing)?.setAudioEnabledRequestHandler(handleGodotAudioRequest)
        synchronizeGodotAudio(enabled: musicEnabled)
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

        if GameplayPlatformTransitionPolicy.crossesBoundary(from: route, to: destination),
           let routeTransitionHandler {
            let commitNavigation: () -> Void = { [weak self] in
                _ = self?.commitNavigation(to: destination)
            }
            routeTransitionHandler(destination, commitNavigation)
            return true
        }

        return commitNavigation(to: destination)
    }

    func setRouteTransitionHandler(_ handler: AppRouteTransitionHandler?) {
        routeTransitionHandler = handler
    }

    private func commitNavigation(to destination: AppRoute) -> Bool {
        guard Self.allowsTransition(from: route, to: destination) else { return false }
        guard destination != .individualGameplay || gameplayHost.activeContext != nil else {
            return false
        }
        guard destination != .cupGameplay || cupGameplayContext != nil else {
            return false
        }

        if route == .multiplayerSetup, destination == .miniGames {
            let availableGames = MiniGameCatalog.android.games.filter {
                $0.supports(
                    players: settings.playerCount,
                    teams: settings.teamMode == .teams
                )
            }
            guard MultiplayerSetupCatalog.android.playerCounts.contains(settings.playerCount),
                  MultiplayerSetupCatalog.android.modes.contains(settings.teamMode),
                  MultiplayerSetupCatalog.android.availableRoundCounts(gameCount: availableGames.count)
                    .contains(settings.roundCount) else {
                return false
            }
            guard let configuration = MultiplayerSetupConfiguration(
                playerCount: settings.playerCount,
                mode: settings.teamMode,
                totalRounds: settings.roundCount,
                playerNames: Array(settings.playerNames.prefix(settings.playerCount))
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

    func presentLogin() {
        overlay = .login
    }

    @discardableResult
    func purchaseStoreItem(id: String) -> Bool {
        guard let item = StoreCatalog.items.first(where: { $0.id == id }),
              !storeInventory.ownedItemIDs.contains(id),
              storeInventory.coins >= item.cost else { return false }
        storeInventory.coins -= item.cost
        storeInventory.ownedItemIDs.insert(id)
        return true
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
            availableIDs: Set(availableCupGames(for: configuration).map(\.id)),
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
            availableIDs: Set(availableCupGames(for: configuration).map(\.id)),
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
        return navigate(to: .home)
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
        case .store:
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
        userDefaults.set(enabled, forKey: Self.musicEnabledPreferenceKey)
        if !userDefaults.synchronize() {
            print("AudioPreferences: could not persist music enabled state.")
        }
        settings.musicEnabled = enabled
        audioSession.setMusicEnabled(enabled, animationProfile: animationProfile)
        synchronizeGodotAudio(enabled: enabled)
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
        case .store: destination = .store
        }
        audioSession.setDestination(destination)
    }

    private func synchronizeGodotAudio(enabled: Bool) {
        (gameplayHost as? GodotAudioSynchronizing)?.setAudioEnabled(enabled)
        (cupGameplayHost as? GodotAudioSynchronizing)?.setAudioEnabled(enabled)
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
              var cup = cupController else {
            return
        }

        if result.status == .error {
            cupGameplayHost.releaseActiveSession()
            cupController = nil
            cupGameplayContext = nil
            resetMultiplayerSetupDraft()
            _ = navigate(to: .home)
            return
        }

        guard cup.acceptResult(result) else { return }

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
            _ = navigate(to: .home)
        case .cancelled:
            cupGameplayHost.releaseActiveSession()
            cupController = nil
            cupGameplayContext = nil
            resetMultiplayerSetupDraft()
            _ = navigate(to: .home)
        }
    }

    private func availableCupGames(for configuration: MultiplayerSetupConfiguration) -> [MiniGameDefinition] {
        MiniGameCatalog.android.games.filter {
            $0.supports(
                players: configuration.playerCount,
                teams: configuration.mode == .teams
            )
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
        settings.roundCount = 2
        settings.playerNames = MultiplayerPlayerNamePolicy.defaultNames
        selectionStore.selectedIDs = []
        multiplayerConfiguration = nil
    }

    private static func allowsTransition(from source: AppRoute, to destination: AppRoute) -> Bool {
        if source == destination { return true }

        switch (source, destination) {
        case (.home, .individual),
             (.home, .multiplayerSetup),
             (.home, .store),
             (.individual, .home),
             (.individual, .individualGameplay),
             (.individualGameplay, .individual),
             (.multiplayerSetup, .home),
             (.store, .home),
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
