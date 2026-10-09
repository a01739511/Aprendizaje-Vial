//
//  ContentView.swift
//  Aprendizaje Vial
//
//  Native SwiftUI counterpart of the current Android experience.
//  The platform implementations intentionally stay independent: Android
//  remains under android/ and this file is only part of ios/.
//

import SwiftUI
import AVFoundation
import UIKit

// MARK: - App shell

private let miniGames = MiniGameCatalog.android.games

struct ContentView: View {
    private let dependencies: AppDependencies
    private let homeActionEffects: HomeActionEffects
    @ObservedObject private var composition: AppComposition
    @ObservedObject private var audioSession: AudioSessionController
    @Environment(\.accessibilityReduceMotion) private var reduceMotionRequested
    @Environment(\.scenePhase) private var scenePhase
    @State private var powerSaveMode = ProcessInfo.processInfo.isLowPowerModeEnabled
    @State private var previousRoute: AppRoute = .home
    @State private var homeReentrySignal = 0

    init(
        dependencies: AppDependencies = .live,
        composition: AppComposition = AppComposition()
    ) {
        self.dependencies = dependencies
        self.homeActionEffects = HomeActionEffects {
            composition.audioSession.playSFX(.confirm)
        }
        self.composition = composition
        self.audioSession = composition.audioSession
    }

    private var motionProfile: MotionProfile {
        MotionProfileResolver.resolve(
            MotionSystemSignals(
                powerSaveMode: powerSaveMode,
                reduceMotionRequested: reduceMotionRequested
            )
        )
    }

    private var effectiveHomeReentrySignal: Int {
        let isReturningHome = composition.route == .home &&
            !composition.introVisible &&
            previousRoute != .home
        return homeReentrySignal + (isReturningHome ? 1 : 0)
    }

    private var routeViewIdentity: AppRoute {
        switch composition.route {
        case .multiplayerSetup, .miniGames:
            return .multiplayerSetup
        default:
            return composition.route
        }
    }

    var body: some View {
        ZStack {
            ZStack {
                AdoBackground(profile: motionProfile, homeVisible: !composition.introVisible && composition.route != .individual)
                    .opacity(composition.route == .individual ? 0 : 1)
                    .accessibilityHidden(true)
    
                Group {
                    switch composition.route {
                    case .home:
                        HomeScreen(
                            musicEnabled: composition.settings.musicEnabled,
                            muteProgress: audioSession.muteProgress,
                            isHomeVisible: !composition.introVisible,
                            motionProfile: motionProfile,
                            homeReentrySignal: effectiveHomeReentrySignal,
                            onIndividual: {
                                homeActionEffects.perform { open(.individual) }
                            },
                            onMultiplayer: {
                                homeActionEffects.perform { open(.multiplayerSetup) }
                            },
                            onInfo: {
                                homeActionEffects.perform { composition.presentInfo() }
                            },
                            onMusicToggle: {
                                homeActionEffects.perform {
                                    composition.toggleMusic(animationProfile: motionProfile)
                                }
                            }
                        )
                    case .individual:
                        IndividualMapView(
                            composition: composition,
                            homeActionEffects: homeActionEffects,
                            onBack: navigateBack,
                            motionProfile: motionProfile,
                            musicEnabled: composition.settings.musicEnabled,
                            muteProgress: audioSession.muteProgress,
                            onMusicToggle: {
                                homeActionEffects.perform {
                                    composition.toggleMusic(animationProfile: motionProfile)
                                }
                            }
                        )
                    case .individualGameplay:
                        IndividualGameplayPlaceholderView(
                            onFinish: { _ = composition.finishIndividualGameplayPlaceholder() }
                        )
                    case .cupGameplay:
                        if let context = composition.cupGameplayContext {
                            CupGameplayPlaceholderView(
                                currentRound: context.currentRound,
                                totalRounds: context.totalRounds,
                                gameID: context.gameID,
                                onFinish: { _ = composition.finishCupGameplayPlaceholder() },
                                onBack: navigateBack
                            )
                        }
                    case .multiplayerSetup, .miniGames:
                        MultiplayerFlowScreen(
                            route: composition.route,
                            players: $composition.settings.playerCount,
                            teams: teamsBinding,
                            rounds: $composition.settings.roundCount,
                            configuration: composition.multiplayerConfiguration,
                            actionEffects: homeActionEffects,
                            musicEnabled: composition.settings.musicEnabled,
                            muteProgress: audioSession.muteProgress,
                            motionProfile: motionProfile,
                            onMusicToggle: {
                                homeActionEffects.perform {
                                    composition.toggleMusic(animationProfile: motionProfile)
                                }
                            },
                            selectedIDs: selectionBinding,
                            onBack: navigateBack,
                            onNext: { open(.miniGames) },
                            nextRandomSeed: dependencies.nextMiniGameSeed,
                            onPlay: { ids in
                                _ = composition.confirmMiniGameSelection(ids) { roundGameIDs in
                                    _ = composition.startMultiplayerCup(roundGameIDs: roundGameIDs)
                                }
                            }
                        )
                    }
                }
                .id(routeViewIdentity)
                .transition(.asymmetric(insertion: .opacity, removal: .identity))
            }
            .opacity(composition.introVisible ? 0 : 1)
            .animation(.linear(duration: MotionAnimationPolicy.introHomeFadeDuration), value: composition.introVisible)
            .allowsHitTesting(!composition.introVisible)
            .accessibilityHidden(composition.introVisible)

            if composition.introVisible {
                AdoIntroView(
                    completionDelay: dependencies.introCompletionDelay,
                    holdsForUITests: dependencies.holdsIntroForUITests
                ) {
                    withAnimation(.linear(duration: MotionAnimationPolicy.introHomeFadeDuration)) {
                        composition.finishIntro()
                    }
                }
                .transition(.opacity)
                .zIndex(1)
            }
        }
        .preferredColorScheme(.dark)
        .onReceive(NotificationCenter.default.publisher(for: .NSProcessInfoPowerStateDidChange)) { _ in
            powerSaveMode = ProcessInfo.processInfo.isLowPowerModeEnabled
        }
        .onAppear {
            composition.setAppActive(scenePhase == .active)
            composition.setAudioAnimationProfile(motionProfile)
            previousRoute = composition.route
        }
        .onChange(of: composition.route) { route in
            if route == .home,
               !composition.introVisible,
               previousRoute != .home {
                homeReentrySignal += 1
            }
            previousRoute = route
        }
        .onChange(of: scenePhase) { phase in
            composition.setAppActive(phase == .active)
        }
        .onChange(of: motionProfile) { profile in
            composition.setAudioAnimationProfile(profile)
        }
        .onReceive(NotificationCenter.default.publisher(for: AVAudioSession.interruptionNotification)) { notification in
            composition.handleAudioInterruption(notification)
        }
        .overlay {
            if composition.overlay == .info {
                InfoOverlay(
                    onDismiss: navigateBack,
                    actionEffects: homeActionEffects,
                    linkAction: FundacionAdoInfoLinkAction(
                        dependencies: dependencies,
                        signalConfirmationSFX: { composition.audioSession.playSFX(.confirm) }
                    ),
                    motionProfile: motionProfile
                )
            }
        }
        .font(.android(size: 16))
    }

    private func open(_ destination: AppRoute) {
        let transition = AppDestinationTransitionPolicy.entering(destination)
        withAnimation(.easeInOut(duration: transition.duration)) {
            _ = composition.navigate(to: destination)
        }
    }

    private func navigateBack() {
        guard composition.overlay == nil else {
            _ = composition.handleBack()
            return
        }

        let transition = AppDestinationTransitionPolicy.entering(composition.route)
        withAnimation(.easeInOut(duration: transition.duration)) {
            _ = composition.handleBack()
        }
    }

    private var teamsBinding: Binding<Bool> {
        Binding(
            get: { composition.settings.teamMode == .teams },
            set: { composition.settings.teamMode = $0 ? .teams : .noTeams }
        )
    }

    private var selectionBinding: Binding<[String]> {
        Binding(
            get: { composition.selectionStore.selectedIDs },
            set: { composition.selectionStore.selectedIDs = $0 }
        )
    }
}

/// Keeps the multiplayer header controls alive while setup and minigame
/// selection replace only their content beneath them.
private struct MultiplayerFlowScreen: View {
    let route: AppRoute
    @Binding var players: Int
    @Binding var teams: Bool
    @Binding var rounds: Int
    let configuration: MultiplayerSetupConfiguration?
    let actionEffects: HomeActionEffects
    let musicEnabled: Bool
    let muteProgress: CGFloat
    let motionProfile: MotionProfile
    let onMusicToggle: () -> Void
    @Binding var selectedIDs: [String]
    let onBack: () -> Void
    let onNext: () -> Void
    let nextRandomSeed: () -> UInt64
    let onPlay: ([String]) -> Void
    @State private var randomScreenVisible = false

    private var title: String {
        route == .multiplayerSetup ? "CONFIGURACIÓN DE PARTIDA" : "SELECTOR DE MINIJUEGOS"
    }

    private var hidesSharedChrome: Bool {
        route == .miniGames && randomScreenVisible
    }

    var body: some View {
        GeometryReader { geometry in
            let compact = AppWindowLayoutPolicy.sizeClass(for: geometry.size) == .compact

            ZStack {
                Group {
                    if route == .multiplayerSetup {
                        MultiplayerSetupView(
                            players: $players,
                            teams: $teams,
                            rounds: $rounds,
                            actionEffects: actionEffects,
                            musicEnabled: musicEnabled,
                            muteProgress: muteProgress,
                            motionProfile: motionProfile,
                            onMusicToggle: onMusicToggle,
                            onBack: onBack,
                            onNext: onNext,
                            showsChrome: false
                        )
                    } else if let configuration {
                        MiniGamesView(
                            players: players,
                            teams: teams,
                            rounds: configuration.totalRounds,
                            actionEffects: actionEffects,
                            musicEnabled: musicEnabled,
                            muteProgress: muteProgress,
                            motionProfile: motionProfile,
                            onMusicToggle: onMusicToggle,
                            selectedIDs: $selectedIDs,
                            onBack: onBack,
                            nextRandomSeed: nextRandomSeed,
                            onPlay: onPlay,
                            showsChrome: false,
                            onRandomVisibilityChanged: { randomScreenVisible = $0 }
                        )
                    } else {
                        Color.clear
                    }
                }
                .id(route)
                .transition(.opacity)
                .zIndex(0)

                if !hidesSharedChrome {
                    ScreenHeader(
                        title: title,
                        onBack: { actionEffects.perform { onBack() } },
                        titleAnimation: selectionAnimation(for: motionProfile)
                    )
                    .padding(.horizontal, compact ? 14 : AppScreenChromeMetrics.tabletHorizontalGutter)
                    .padding(.top, compact ? 8 : AppScreenChromeMetrics.fullBleedTabletHeaderTop)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    .zIndex(1)

                    MusicButton(
                        enabled: musicEnabled,
                        muteProgress: muteProgress,
                        motionProfile: motionProfile,
                        onToggle: { actionEffects.perform { onMusicToggle() } }
                    )
                    .scaleEffect(compact ? 0.72 : 1)
                    .frame(
                        width: compact ? 60 : AppScreenChromeMetrics.utilityButtonSize,
                        height: compact ? 60 : AppScreenChromeMetrics.utilityButtonSize
                    )
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                    .padding(.trailing, compact ? 10 : AppScreenChromeMetrics.tabletHorizontalGutter)
                    .padding(.bottom, compact ? 12 : AppScreenChromeMetrics.tabletBottomGutter)
                    .zIndex(1)
                }
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
        }
        .ignoresSafeArea()
        .animation(selectionAnimation(for: motionProfile), value: randomScreenVisible)
    }
}

// MARK: - Design tokens

extension Color {
    static let adoPurple = Color(red: 0.38, green: 0.10, blue: 0.40)
    static let adoPurpleDeep = Color(red: 0.16, green: 0.08, blue: 0.19)
    static let adoHomeBackground = Color(red: 0.37, green: 0.13, blue: 0.40)
    static let adoPurpleLight = Color(red: 0.61, green: 0.35, blue: 0.63)
    static let adoPurpleMuted = Color(red: 0.478431, green: 0.247059, blue: 0.501961)
    static let adoRed = Color(red: 0.86, green: 0.10, blue: 0.11)
    static let adoRedDark = Color(red: 159 / 255, green: 17 / 255, blue: 26 / 255)
    static let adoRedLight = Color(red: 0.94, green: 0.32, blue: 0.33)
    static let adoGold = Color(red: 1.00, green: 0.77, blue: 0.24)
    static let adoInk = Color(red: 0.20, green: 0.09, blue: 0.22)
    static let adoWhite = Color(red: 1.00, green: 0.98, blue: 0.99)
    static let setupGreen = Color(red: 0.12, green: 0.43, blue: 0.17)
}

// Explicit ShapeStyle members keep custom brand colors usable with SwiftUI's
// concise modifier syntax on the Swift 5 language mode used by this target.
extension ShapeStyle where Self == Color {
    static var adoPurple: Color { Color.adoPurple }
    static var adoPurpleDeep: Color { Color.adoPurpleDeep }
    static var adoHomeBackground: Color { Color.adoHomeBackground }
    static var adoPurpleLight: Color { Color.adoPurpleLight }
    static var adoPurpleMuted: Color { Color.adoPurpleMuted }
    static var adoRed: Color { Color.adoRed }
    static var adoRedDark: Color { Color.adoRedDark }
    static var adoRedLight: Color { Color.adoRedLight }
    static var adoGold: Color { Color.adoGold }
    static var adoInk: Color { Color.adoInk }
    static var adoWhite: Color { Color.adoWhite }
    static var setupGreen: Color { Color.setupGreen }
}

struct AndroidAssetImage: View {
    let name: String

    var body: some View {
        Image(name)
            .resizable()
            .scaledToFit()
    }
}

struct AdoLogoLockup: View {
    var compact = false
    var width: CGFloat?

    var body: some View {
        let logoWidth = width ?? (compact ? 320 : 720)
        AndroidAssetImage(name: "AdoLogoNative")
            .frame(width: logoWidth, height: logoWidth * 724 / 2172)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Fundación ADO, Aprendizaje Vial")
    }
}

private struct AdoBackground: View {
    var profile: MotionProfile = .full
    var homeVisible = true

    var body: some View {
        Group {
            if MotionAnimationPolicy.movesHomeBackground(profile: profile, homeVisible: homeVisible) {
                TimelineView(.animation(minimumInterval: 1.0 / 30.0)) { timeline in
                    pattern(at: timeline.date.timeIntervalSinceReferenceDate)
                }
            } else {
                pattern(at: 0)
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }

    private static let patternAssets = ["AdoChallenge", "AdoFocus", "AdoAction", "AdoResults"]

    private func pattern(at elapsed: TimeInterval) -> some View {
        GeometryReader { geometry in
            let tile: CGFloat = 92
            let period = tile * 4
            let phase = CGFloat(elapsed.truncatingRemainder(dividingBy: 16.0) / 16.0) * period
            let tiles = makePatternTiles(size: geometry.size, tile: tile, phase: phase)

            ZStack {
                Color.adoHomeBackground
                ForEach(tiles) { tile in
                    BackgroundPatternTileView(tile: tile, size: 92)
                }
                Canvas { context, size in
                    let center = CGPoint(x: size.width * 0.50, y: size.height * 0.48)
                    let radius = max(size.width, size.height) * 0.374
                    context.fill(
                        Path(CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)),
                        with: .radialGradient(
                            Gradient(colors: [.adoHomeBackground.opacity(0.975), .adoHomeBackground.opacity(0.91), .adoHomeBackground.opacity(0.58), .clear]),
                            center: center,
                            startRadius: 0,
                            endRadius: radius
                        )
                    )
                }
            }
        }
    }

    private func makePatternTiles(size: CGSize, tile: CGFloat, phase: CGFloat) -> [BackgroundPatternTile] {
        let visibleColumns = Int(ceil(size.width / tile)) + 4
        let rows = Int(size.height / tile) + 2
        let totalColumns = visibleColumns + 8
        var result: [BackgroundPatternTile] = []

        for index in 0..<(rows * totalColumns) {
            let row = index / totalColumns
            let column = index % totalColumns - 4
            let x = CGFloat(column) * tile - phase + (row.isMultiple(of: 2) ? 0 : tile * 0.5)
            let y = CGFloat(row) * tile - tile * 0.15
            let kind = floorMod(row * visibleColumns + column, Self.patternAssets.count)
            let tint: Color = floorMod(row + column, 5) == 0 ? .adoRedLight : .adoPurpleLight
            result.append(
                BackgroundPatternTile(
                    id: index,
                    assetName: Self.patternAssets[kind],
                    x: x,
                    y: y,
                    tint: tint
                )
            )
        }
        return result
    }

    private func floorMod(_ value: Int, _ modulus: Int) -> Int {
        let remainder = value % modulus
        return remainder >= 0 ? remainder : remainder + modulus
    }
}

private struct BackgroundPatternTile: Identifiable {
    let id: Int
    let assetName: String
    let x: CGFloat
    let y: CGFloat
    let tint: Color
}

private struct BackgroundPatternTileView: View {
    let tile: BackgroundPatternTile
    let size: CGFloat

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.12)
                .fill(.adoPurple.opacity(0.13))
                .frame(width: size * 0.70, height: size * 0.70)
            Image(tile.assetName)
                .renderingMode(.template)
                .resizable()
                .scaledToFit()
                .foregroundColor(tile.tint)
                .opacity(0.3888)
                .frame(width: size * 0.48, height: size * 0.48)
        }
        .frame(width: size, height: size)
        .position(x: tile.x + size * 0.50, y: tile.y + size * 0.50)
        .allowsHitTesting(false)
    }
}

struct CornerQuarters: View {
    let isHomeVisible: Bool
    let motionProfile: MotionProfile
    let homeReentrySignal: Int

    @State private var topStartExitProgress: CGFloat = 0
    @State private var topEndExitProgress: CGFloat = 0
    @State private var bottomEndExitProgress: CGFloat = 0
    @State private var bottomStartExitProgress: CGFloat = 0
    @State private var animationTask: Task<Void, Never>?
    @State private var lastAnimationKey: AnimationKey?

    private struct AnimationKey: Equatable {
        let reentrySignal: Int
        let profile: MotionProfile
    }

    var body: some View {
        GeometryReader { geometry in
            let size = min(geometry.size.width, geometry.size.height) * 0.22
            ZStack {
                CornerQuarter(
                    assetName: "QuarterCornerRed",
                    size: size,
                    exitProgress: topStartExitProgress,
                    exitDirectionX: -1,
                    exitDirectionY: -1
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                CornerQuarter(
                    assetName: "QuarterCornerPurple",
                    size: size,
                    mirrorX: true,
                    exitProgress: topEndExitProgress,
                    exitDirectionX: 1,
                    exitDirectionY: -1
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
                CornerQuarter(
                    assetName: "QuarterCornerRedLight",
                    size: size,
                    mirrorY: true,
                    exitProgress: bottomStartExitProgress,
                    exitDirectionX: -1,
                    exitDirectionY: 1
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
                CornerQuarter(
                    assetName: "QuarterCornerPurpleLight",
                    size: size,
                    mirrorX: true,
                    mirrorY: true,
                    exitProgress: bottomEndExitProgress,
                    exitDirectionX: 1,
                    exitDirectionY: 1
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .onAppear {
            startVisibleAnimationIfNeeded(
                homeVisible: isHomeVisible,
                reentrySignal: homeReentrySignal,
                profile: motionProfile
            )
        }
        .onChange(of: isHomeVisible) { isVisible in
            startVisibleAnimationIfNeeded(homeVisible: isVisible)
        }
        .onChange(of: homeReentrySignal) { signal in
            startVisibleAnimationIfNeeded(reentrySignal: signal)
        }
        .onChange(of: motionProfile) { profile in
            startVisibleAnimationIfNeeded(profile: profile)
        }
        .onDisappear {
            animationTask?.cancel()
            lastAnimationKey = nil
        }
    }

    private func startVisibleAnimationIfNeeded(
        homeVisible: Bool? = nil,
        reentrySignal: Int? = nil,
        profile: MotionProfile? = nil
    ) {
        let isVisible = homeVisible ?? isHomeVisible
        let signal = reentrySignal ?? homeReentrySignal
        let activeProfile = profile ?? motionProfile
        guard isVisible else { return }

        let key = AnimationKey(
            reentrySignal: signal,
            profile: signal == 0 ? .full : activeProfile
        )
        guard key != lastAnimationKey else { return }
        lastAnimationKey = key
        animationTask?.cancel()

        if signal > 0 {
            animateHomeReentry(profile: activeProfile)
        } else {
            startExitAnimation()
        }
    }

    private func resetCornerProgress(to progress: CGFloat) {
        withAnimation(.linear(duration: 0)) {
            topStartExitProgress = progress
            topEndExitProgress = progress
            bottomEndExitProgress = progress
            bottomStartExitProgress = progress
        }
    }

    private func animateHomeReentry(profile: MotionProfile) {
        let plan = MotionAnimationPolicy.homeCornerReentryPlan(
            profile: profile,
            isReturningHome: true
        )
        resetCornerProgress(to: plan.startProgress)
        guard !plan.isImmediate else { return }

        let animation = Animation.timingCurve(
            0.40,
            0.0,
            0.20,
            1.0,
            duration: plan.duration
        )
        withAnimation(animation) {
            topStartExitProgress = 0
            topEndExitProgress = 0
            bottomEndExitProgress = 0
            bottomStartExitProgress = 0
        }
    }

    private func startExitAnimation() {
        resetCornerProgress(to: 0)

        let exitAnimation = Animation.timingCurve(0.40, 0.0, 0.20, 1.0, duration: 0.64)
        animationTask = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 850_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(exitAnimation) { topStartExitProgress = 1 }

            try? await Task.sleep(nanoseconds: 420_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(exitAnimation) { topEndExitProgress = 1 }

            try? await Task.sleep(nanoseconds: 420_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(exitAnimation) { bottomEndExitProgress = 1 }

            try? await Task.sleep(nanoseconds: 420_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(exitAnimation) { bottomStartExitProgress = 1 }
        }
    }
}

private struct CornerQuarter: View {
    let assetName: String
    let size: CGFloat
    var mirrorX = false
    var mirrorY = false
    let exitProgress: CGFloat
    let exitDirectionX: CGFloat
    let exitDirectionY: CGFloat

    var body: some View {
        ZStack {
            AndroidAssetImage(name: assetName)
            Canvas { context, canvasSize in
                let scale = canvasSize.width / 252
                let radius = 226 * scale
                var path = Path()
                path.addArc(
                    center: .zero,
                    radius: radius,
                    startAngle: .degrees(0),
                    endAngle: .degrees(90),
                    clockwise: false
                )
                context.stroke(
                    path,
                    with: .color(.adoWhite),
                    style: StrokeStyle(
                        lineWidth: 7 * scale,
                        lineCap: .round,
                        dash: [13 * scale, 17 * scale]
                    )
                )
            }
        }
            .frame(width: size, height: size)
            .scaleEffect(x: mirrorX ? -1 : 1, y: mirrorY ? -1 : 1)
            .offset(
                x: size * 1.20 * exitProgress * exitDirectionX,
                y: size * 1.20 * exitProgress * exitDirectionY
            )
    }
}

// MARK: - Intro

@MainActor
private struct AdoIntroView: View {
    let completionDelay: TimeInterval
    let holdsForUITests: Bool
    let onFinished: () -> Void
    @StateObject private var playback: IntroPlayback

    init(completionDelay: TimeInterval, holdsForUITests: Bool, onFinished: @escaping () -> Void) {
        self.completionDelay = completionDelay
        self.holdsForUITests = holdsForUITests
        self.onFinished = onFinished
        let clock: IntroFrameClock = holdsForUITests ? HeldIntroFrameClock() : DisplayLinkIntroFrameClock()
        _playback = StateObject(wrappedValue: IntroPlayback(duration: completionDelay, clock: clock))
    }

    var body: some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(.white))
            let fit = IntroCanvasLayoutPolicy.fit(width: size.width, height: size.height)
            var canvas = context
            canvas.translateBy(x: fit.offsetX, y: fit.offsetY)
            canvas.scaleBy(x: fit.scale, y: fit.scale)
            drawAnimation(in: canvas, elapsed: playback.elapsedTime)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.white.ignoresSafeArea())
        .contentShape(Rectangle())
        .onTapGesture {}
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Fundación ADO introduction")
        .accessibilityIdentifier("ado.intro.overlay")
        .onAppear { playback.start(onFinished: onFinished) }
    }

    private func drawAnimation(in context: GraphicsContext, elapsed: TimeInterval) {
        let time = min(60 + Float(elapsed * 1_000), 1_740)
        let topStart: Float = 674
        let topEnd: Float = 930
        let bottomDuration: Float = 175
        let bottomStart = topStart + (topEnd - topStart) * inverseEaseInOut(0.75)
        let redDuration: Float = 158
        let redStart = bottomStart + bottomDuration * inverseEaseInOut(0.25)
        let textEnd = redStart + redDuration
        let exit = easeInOut(remap(time, 1_185, 1_740))

        var animation = context
        animation.translateBy(x: 0, y: CGFloat(exit * (95 * 2 / 3)))
        let groupAlpha = 1 - exit
        let redProgress = easeInOut(remap(time, 70, 553))
        let bottomProgress = easeInOut(remap(time, 145, 604))
        let topProgress = easeInOut(remap(time, 187, 646))
        let redOpacity = remap(time, 60, 105) * groupAlpha
        let bottomOpacity = remap(time, 135, 180) * groupAlpha
        let topOpacity = remap(time, 177, 222) * groupAlpha

        drawTriangle(
            points: [CGPoint(x: 0, y: 0), CGPoint(x: 141, y: 68), CGPoint(x: 0, y: 132)],
            color: Color(red: 211.0 / 255, green: 6.0 / 255, blue: 17.0 / 255),
            x: lerp(390, 986, redProgress),
            y: lerp(384, 357, redProgress),
            scale: lerp(0.08, 1, redProgress),
            alpha: redOpacity,
            wipe: easeInOut(remap(time, redStart, redStart + redDuration)),
            in: animation
        )
        drawTriangle(
            points: [CGPoint(x: 0, y: 0), CGPoint(x: 170, y: 87), CGPoint(x: 0, y: 166)],
            color: Color(red: 72.0 / 255, green: 22.0 / 255, blue: 83.0 / 255),
            x: lerp(410, 814, bottomProgress),
            y: lerp(470, 403, bottomProgress),
            scale: lerp(0.08, 1, bottomProgress),
            alpha: bottomOpacity,
            wipe: easeInOut(remap(time, bottomStart, bottomStart + bottomDuration)),
            in: animation
        )
        drawTriangle(
            points: [CGPoint(x: 0, y: 0), CGPoint(x: 170, y: 81), CGPoint(x: 0, y: 147)],
            color: Color(red: 72.0 / 255, green: 22.0 / 255, blue: 83.0 / 255),
            x: lerp(400, 814, topProgress),
            y: lerp(320, 276, topProgress),
            scale: lerp(0.08, 1, topProgress),
            alpha: topOpacity,
            wipe: easeInOut(remap(time, topStart, topEnd)),
            in: animation
        )

        drawMorphLayers(
            IntroMorphComposition.frame(atTimelineMilliseconds: time),
            in: animation
        )

        let reveal = easeInOut(remap(time, 674, textEnd))
        animation.fill(
            Path(CGRect(x: 585, y: 590, width: 535 * (1 - CGFloat(reveal)), height: 180)),
            with: .color(.white)
        )
        animation.fill(
            Path(CGRect(x: 1_120 + 275 * CGFloat(reveal), y: 590, width: 275 * (1 - CGFloat(reveal)), height: 180)),
            with: .color(.white)
        )
    }

    private func drawMorphLayers(_ frame: IntroMorphFrame, in context: GraphicsContext) {
        let red = Color(red: 211.0 / 255, green: 6.0 / 255, blue: 17.0 / 255)
        let purple = Color(red: 72.0 / 255, green: 22.0 / 255, blue: 83.0 / 255)

        for layer in frame.layers {
            switch layer.kind {
            case .finalArtwork:
                var artwork = context
                artwork.opacity = layer.opacity
                artwork.translateBy(x: 510, y: 214)
                artwork.scaleBy(x: 1.03, y: 1.03)
                artwork.draw(Image("IntroArtwork"), in: CGRect(x: 0, y: 0, width: 907, height: 556))
            case .cleanRed:
                var cleanRed = context
                cleanRed.translateBy(x: 986, y: 0)
                cleanRed.scaleBy(x: 0.985, y: 1)
                cleanRed.translateBy(x: -986, y: 0)
                cleanRed.translateBy(x: 1_945.5, y: -901.5)
                cleanRed.rotate(by: .degrees(-90))
                cleanRed.scaleBy(x: 2.094, y: 2.043)
                cleanRed.opacity = layer.opacity
                cleanRed.fill(IntroMorphArtwork.cleanRed, with: .color(red))
            case .cleanRedCounter:
                var counter = context
                counter.translateBy(x: 986, y: 0)
                counter.scaleBy(x: 0.985, y: 1)
                counter.translateBy(x: -986, y: 0)
                counter.translateBy(x: 1_945.5, y: -901.5)
                counter.rotate(by: .degrees(-90))
                counter.scaleBy(x: 2.094, y: 2.043)
                counter.opacity = layer.opacity
                counter.fill(IntroMorphArtwork.cleanRedCounter, with: .color(.white))
            case .cleanPurple:
                var cleanPurple = context
                cleanPurple.translateBy(x: 510, y: 214)
                cleanPurple.scaleBy(x: 1.03, y: 1.03)
                cleanPurple.clip(to: IntroMorphArtwork.cleanPurpleClip)
                cleanPurple.opacity = layer.opacity
                for path in IntroMorphArtwork.cleanPurplePaths {
                    cleanPurple.fill(path, with: .color(purple))
                }
            case .purpleMorphBar:
                var purpleBar = context
                purpleBar.translateBy(x: 510, y: 214)
                purpleBar.scaleBy(x: 1.03, y: 1.03)
                purpleBar.opacity = layer.opacity
                purpleBar.fill(
                    Path(CGRect(x: 436.53, y: 408.1, width: 10.63, height: 61)),
                    with: .color(purple)
                )
            }
        }
    }

    private func drawTriangle(
        points: [CGPoint], color: Color, x: Float, y: Float, scale: Float,
        alpha: Float, wipe: Float, in context: GraphicsContext
    ) {
        var path = Path()
        path.addLines(points)
        path.closeSubpath()
        let bounds = path.boundingRect
        var triangle = context
        triangle.translateBy(x: CGFloat(x), y: CGFloat(y))
        triangle.scaleBy(x: CGFloat(scale), y: CGFloat(scale))
        triangle.clip(to: Path(CGRect(
            x: bounds.minX + bounds.width * CGFloat(wipe),
            y: bounds.minY,
            width: bounds.width * CGFloat(1 - wipe),
            height: bounds.height
        )))
        triangle.opacity = Double(alpha)
        triangle.fill(path, with: .color(color))
    }

    private func remap(_ value: Float, _ start: Float, _ end: Float) -> Float {
        min(max((value - start) / (end - start), 0), 1)
    }

    private func lerp(_ start: Float, _ end: Float, _ fraction: Float) -> Float {
        start + (end - start) * fraction
    }

    private func easeInOut(_ value: Float) -> Float {
        let t = min(max(value, 0), 1)
        if t < 0.5 { return 4 * t * t * t }
        return 1 - pow(-2 * t + 2, 3) / 2
    }

    private func inverseEaseInOut(_ value: Float) -> Float {
        let p = min(max(value, 0), 1)
        if p < 0.5 { return pow(p / 4, 1.0 / 3.0) }
        return 1 - pow((1 - p) * 2, 1.0 / 3.0) / 2
    }
}

private struct ScreenHeader: View {
    let title: String
    let onBack: () -> Void
    var titleAnimation: Animation? = nil

    var body: some View {
        ZStack {
            HStack {
                Button(action: onBack) {
                    AndroidAssetImage(name: "AdoIconBack")
                        .frame(width: AppScreenChromeMetrics.backIconSize, height: AppScreenChromeMetrics.backIconSize)
                        .frame(width: AppScreenChromeMetrics.backButtonSize, height: AppScreenChromeMetrics.backButtonSize)
                        .background(.adoPurpleDeep.opacity(0.78))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(.adoWhite.opacity(0.72), lineWidth: 1))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Back")
                .accessibilityIdentifier("navigation.back")
                Spacer()
                Color.clear.frame(width: AppScreenChromeMetrics.backButtonSize, height: AppScreenChromeMetrics.backButtonSize)
            }

            Text(title)
                .font(.android(size: 27, weight: .black))
                .foregroundColor(.adoWhite)
                .multilineTextAlignment(.center)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity)
                .id(title)
                .transition(.opacity)
                .animation(titleAnimation, value: title)
        }
        .frame(height: AppScreenChromeMetrics.backButtonSize)
    }
}

/// Shared tablet chrome spacing, matching Android's responsive gutters and
/// the safe-area placement used by the iOS individual map.
private enum AppScreenChromeMetrics {
    static let tabletHorizontalGutter: CGFloat = 42
    static let tabletTopGutter: CGFloat = 18
    static let tabletBottomGutter: CGFloat = 22
    static let backButtonSize: CGFloat = 52
    static let backIconSize: CGFloat = 34
    static let utilityButtonSize: CGFloat = 84

    static var topSafeAreaInset: CGFloat {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first(where: \.isKeyWindow)?
            .safeAreaInsets.top ?? 0
    }

    static var fullBleedTabletHeaderTop: CGFloat {
        topSafeAreaInset + tabletTopGutter
    }
}

private struct MusicButton: View {
    @Binding var enabled: Bool
    var muteProgress: CGFloat? = nil
    var motionProfile: MotionProfile = .full
    private let onToggle: (() -> Void)?
    @State private var pressOrigin: CGPoint?

    init(enabled: Binding<Bool>, motionProfile: MotionProfile = .full) {
        _enabled = enabled
        muteProgress = nil
        self.motionProfile = motionProfile
        onToggle = nil
    }

    init(
        enabled: Bool,
        muteProgress: CGFloat,
        motionProfile: MotionProfile = .full,
        onToggle: @escaping () -> Void
    ) {
        _enabled = .constant(enabled)
        self.muteProgress = muteProgress
        self.motionProfile = motionProfile
        self.onToggle = onToggle
    }

    var body: some View {
        Button {
            if let onToggle {
                onToggle()
            } else {
                enabled.toggle()
            }
        } label: {
            HomeMusicGlyph(isEnabled: enabled, muteProgress: muteProgress)
                .frame(width: 38, height: 38)
                .frame(width: 72, height: 62)
        }
        .simultaneousGesture(
            DragGesture(minimumDistance: 0)
                .onChanged { pressOrigin = $0.startLocation }
        )
        .buttonStyle(HomePressFeedbackStyle(
            cornerRadius: 18,
            motionProfile: motionProfile,
            pressOrigin: pressOrigin
        ))
        .accessibilityLabel(enabled ? "Desactivar música" : "Activar música")
    }
}

// MARK: - Multiplayer setup and minigames

private struct MultiplayerSetupView: View {
    @Binding var players: Int
    @Binding var teams: Bool
    @Binding var rounds: Int
    let actionEffects: HomeActionEffects
    let musicEnabled: Bool
    let muteProgress: CGFloat
    let motionProfile: MotionProfile
    let onMusicToggle: () -> Void
    let onBack: () -> Void
    let onNext: () -> Void
    var showsChrome = true

    var body: some View {
        GeometryReader { geometry in
            let layout = AppWindowLayoutPolicy.multiplayerSetup(for: geometry.size)
            let compact = layout.sizeClass == .compact
            let availableRoundOptions = MultiplayerSetupCatalog.android.availableRoundCounts(
                gameCount: miniGames.count
            )

            ZStack {
                if showsChrome {
                    ScreenHeader(
                        title: "CONFIGURACIÓN DE PARTIDA",
                        onBack: { actionEffects.perform { onBack() } }
                    )
                        .padding(.horizontal, compact ? 14 : AppScreenChromeMetrics.tabletHorizontalGutter)
                        .padding(.top, compact ? 8 : AppScreenChromeMetrics.fullBleedTabletHeaderTop)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                }

                HStack(spacing: layout.cardGap) {
                    setupCard(title: "JUGADORES", subtitle: "¿Cuántos van a jugar?", iconAsset: "SetupIconPlayers", color: .adoRed, patternAsset: "SetupPatternPlayers", patternTint: .adoRed, compact: compact) {
                        SegmentedChoice(
                            options: MultiplayerSetupCatalog.android.playerCounts,
                            selection: $players,
                            accessibilityIdentifierPrefix: "multiplayer.setup.players",
                            actionEffects: actionEffects,
                            compact: compact,
                            motionProfile: motionProfile
                        )
                    }
                    .frame(width: layout.cardWidth)
                    setupCard(title: "EQUIPOS", subtitle: "¿Se juega por equipos?", iconAsset: "SetupIconTeams", color: .adoPurpleDeep, patternAsset: "SetupPatternTeams", patternTint: .adoPurple, compact: compact) {
                        TeamChoice(
                            selection: $teams,
                            actionEffects: actionEffects,
                            compact: compact,
                            motionProfile: motionProfile
                        )
                    }
                    .frame(width: layout.cardWidth)
                    setupCard(title: "RONDAS", subtitle: "¿Cuántas rondas?", iconAsset: "SetupIconRounds", color: .setupGreen, patternAsset: "SetupPatternRounds", patternTint: .adoWhite, patternAlpha: 0.14, compact: compact) {
                        RoundsChoice(
                            selection: $rounds,
                            values: availableRoundOptions,
                            actionEffects: actionEffects,
                            compact: compact,
                            motionProfile: motionProfile
                        )
                    }
                    .frame(width: layout.cardWidth)
                }
                .frame(width: layout.rowWidth, height: layout.cardHeight)
                .position(
                    x: geometry.size.width / 2,
                    y: layout.rowTop + layout.cardHeight / 2
                )

                Button {
                    actionEffects.perform { onNext() }
                } label: {
                    HStack(spacing: compact ? 10 : 18) {
                        Text("SIGUIENTE")
                            .font(.android(size: compact ? 14 : 24, weight: .black))
                        AndroidAssetImage(name: "SetupIconNext")
                            .frame(width: compact ? 32 : 44, height: compact ? 28 : 38)
                    }
                    .foregroundColor(.adoWhite)
                    .frame(width: layout.actionButtonWidth, height: layout.actionButtonHeight)
                    .background(.adoRed)
                    .clipShape(RoundedRectangle(cornerRadius: 22))
                    .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoWhite, lineWidth: 2))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Siguiente")
                .accessibilityIdentifier("multiplayer.setup.next")
                .position(
                    x: geometry.size.width / 2,
                    y: layout.actionButtonCenterY
                )

                if showsChrome {
                    MusicButton(
                        enabled: musicEnabled,
                        muteProgress: muteProgress,
                        motionProfile: motionProfile,
                        onToggle: onMusicToggle
                    )
                        .scaleEffect(compact ? 0.72 : 1)
                        .frame(width: compact ? 60 : AppScreenChromeMetrics.utilityButtonSize, height: compact ? 60 : AppScreenChromeMetrics.utilityButtonSize)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                        .padding(.trailing, compact ? 10 : AppScreenChromeMetrics.tabletHorizontalGutter)
                        .padding(.bottom, compact ? 12 : AppScreenChromeMetrics.tabletBottomGutter)
                }
            }
        }
        .ignoresSafeArea()
        .onAppear(perform: normalizeRoundSelection)
        .onChange(of: rounds) { _ in normalizeRoundSelection() }
    }

    private func normalizeRoundSelection() {
        let options = MultiplayerSetupCatalog.android.availableRoundCounts(gameCount: miniGames.count)
        guard !options.contains(rounds),
              let nearest = options.min(by: { abs($0 - rounds) < abs($1 - rounds) }) else { return }
        rounds = nearest
    }

    @ViewBuilder
    private func setupCard<Content: View>(title: String, subtitle: String, iconAsset: String, color: Color, patternAsset: String, patternTint: Color, patternAlpha: Double = 0.34, compact: Bool = false, @ViewBuilder content: @escaping () -> Content) -> some View {
        GeometryReader { geometry in
            let headerHeight = geometry.size.height * (compact ? 0.42 : 0.46)
            let iconHeight: CGFloat = compact
                ? (iconAsset == "SetupIconRounds" ? 80 : 62)
                : (iconAsset == "SetupIconRounds" ? 154 : iconAsset == "SetupIconTeams" ? 112 : 120)
            let iconWidth: CGFloat = compact
                ? (iconAsset == "SetupIconRounds" ? 68 : 86)
                : (iconAsset == "SetupIconRounds" ? 132 : 166)
            VStack(spacing: 0) {
                ZStack {
                    color
                    Image(patternAsset)
                        .renderingMode(.template)
                        .resizable()
                        .scaledToFill()
                        .clipped()
                        .foregroundColor(patternTint)
                    .opacity(patternAlpha)
                    AndroidAssetImage(name: iconAsset)
                        .frame(width: iconWidth, height: iconHeight)
                }
                .frame(maxWidth: .infinity)
                .frame(height: headerHeight)
                VStack(spacing: 0) {
                    Text(title)
                        .font(.android(size: compact ? 13 : 24, weight: .black))
                        .foregroundColor(.adoInk)
                        .lineLimit(1)
                    if compact {
                        Spacer().frame(height: 4)
                        Text(subtitle)
                            .font(.android(size: 9, weight: .medium))
                            .foregroundColor(.adoInk)
                            .lineLimit(1)
                        Spacer().frame(height: 7)
                        content()
                    } else {
                        Spacer().frame(height: 8)
                        Text(subtitle)
                            .font(.android(size: 17, weight: .medium))
                            .foregroundColor(.adoInk)
                            .lineLimit(1)
                        Spacer().frame(height: 20)
                        content()
                    }
                }
                .padding(.horizontal, compact ? 8 : 24)
                .padding(.vertical, compact ? 8 : 24)
                .frame(
                    maxWidth: .infinity,
                    maxHeight: .infinity,
                    alignment: compact ? .top : .center
                )
                .background(.adoWhite)
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
            .background(.adoWhite)
        }
        .clipShape(RoundedRectangle(cornerRadius: 20))
        .overlay {
            RoundedRectangle(cornerRadius: 20)
                .stroke(.adoWhite, lineWidth: 2)
                .allowsHitTesting(false)
        }
    }
}

private struct SegmentedChoice<Value: Hashable>: View {
    let options: [Value]
    @Binding var selection: Value
    let accessibilityIdentifierPrefix: String
    let actionEffects: HomeActionEffects
    var compact = false
    var motionProfile: MotionProfile = .full

    private var selectedIndex: Int {
        options.firstIndex(of: selection) ?? 0
    }

    var body: some View {
        AnimatedSelectionTrack(
            segmentCount: max(options.count, 1),
            selectedFraction: options.count > 1
                ? CGFloat(selectedIndex) / CGFloat(options.count - 1)
                : 0,
            selectedColor: .adoRed,
            compact: compact
        ) {
            HStack(spacing: 0) {
                ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                    Button {
                        actionEffects.perform { selection = option }
                    } label: {
                        Text(String(describing: option))
                            .font(.android(size: compact ? 20 : 25, weight: .black))
                            .foregroundColor(
                                interpolatedColor(
                                    from: .adoInk,
                                    to: .adoWhite,
                                    fraction: optionSelectionFraction(
                                        index: index,
                                        count: options.count,
                                        fraction: options.count > 1
                                            ? CGFloat(selectedIndex) / CGFloat(options.count - 1)
                                            : 0
                                    )
                                )
                            )
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .contentShape(Rectangle())
                    .accessibilityLabel(String(describing: option))
                    .accessibilityIdentifier("\(accessibilityIdentifierPrefix).\(String(describing: option))")
                    .accessibilityValue(selection == option ? "Seleccionado" : "No seleccionado")

                    if index < options.count - 1 {
                        Rectangle()
                            .fill(.adoInk)
                            .frame(width: compact ? 1 : 2, height: compact ? 22 : 44)
                    }
                }
            }
        }
        .frame(height: compact ? 38 : 70)
        .animation(selectionAnimation(for: motionProfile), value: selectedIndex)
    }
}

private struct AnimatedSelectionTrack<Content: View>: View {
    let segmentCount: Int
    let selectedFraction: CGFloat
    let selectedColor: Color
    var compact = false
    let content: () -> Content

    init(
        segmentCount: Int,
        selectedFraction: CGFloat,
        selectedColor: Color,
        compact: Bool = false,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.segmentCount = segmentCount
        self.selectedFraction = selectedFraction
        self.selectedColor = selectedColor
        self.compact = compact
        self.content = content
    }

    var body: some View {
        GeometryReader { geometry in
            let separatorWidth: CGFloat = segmentCount > 1 ? (compact ? 1 : 2) : 0
            let contentInset: CGFloat = 2
            let dividerCount = CGFloat(max(segmentCount - 1, 0))
            let slotCount = CGFloat(max(segmentCount, 1))
            let availableWidth = geometry.size.width - contentInset * 2 - separatorWidth * dividerCount
            let segmentWidth = max(availableWidth / slotCount, 0)
            let travel = (segmentWidth + separatorWidth) * dividerCount
            let clampedFraction = min(max(selectedFraction, 0), 1)
            let indicatorOffset = contentInset + travel * clampedFraction
            let selectedCornerRadius: CGFloat = compact ? 9 : 20
            let trackCornerRadius: CGFloat = compact ? 11 : 20

            ZStack(alignment: .topLeading) {
                RoundedRectangle(cornerRadius: selectedCornerRadius)
                    .fill(selectedColor)
                    .frame(width: segmentWidth, height: max(geometry.size.height - contentInset * 2, 1))
                    .overlay {
                        RoundedRectangle(cornerRadius: selectedCornerRadius)
                            .strokeBorder(.adoWhite, lineWidth: compact ? 1 : 2)
                    }
                    .offset(x: indicatorOffset, y: contentInset)

                content()
                    .padding(contentInset)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(.adoWhite)
            .clipShape(RoundedRectangle(cornerRadius: trackCornerRadius))
            .overlay {
                RoundedRectangle(cornerRadius: trackCornerRadius)
                    .strokeBorder(.adoInk, lineWidth: compact ? 1 : 2)
                    .allowsHitTesting(false)
            }
        }
    }
}

private struct RoundsChoice: View {
    @Binding var selection: Int
    let values: [Int]
    let actionEffects: HomeActionEffects
    let compact: Bool
    var motionProfile: MotionProfile = .full
    @State private var visualFraction: CGFloat = 0
    @State private var isDragging = false

    private var safeValues: [Int] { values.isEmpty ? [1] : values }

    private var selectedIndex: Int {
        safeValues.firstIndex(of: selection) ?? 0
    }

    private var targetFraction: CGFloat {
        safeValues.count > 1 ? CGFloat(selectedIndex) / CGFloat(safeValues.count - 1) : 0
    }

    private func select(_ value: Int) {
        guard safeValues.contains(value), value != selection else { return }
        actionEffects.perform { selection = value }
    }

    var body: some View {
        GeometryReader { geometry in
            let thumbSize: CGFloat = compact ? 40 : 52
            let thumbRadius = thumbSize / 2
            let travel = max(geometry.size.width - thumbSize, 0)
            let activeX = thumbRadius + travel * visualFraction
            let thumbValue = safeValues[min(max(Int((visualFraction * CGFloat(max(safeValues.count - 1, 0))).rounded()), 0), max(safeValues.count - 1, 0))]

            ZStack {
                Canvas { context, size in
                    let centerY = size.height / 2
                    let startX = safeValues.count > 1 ? thumbRadius : size.width * 0.11
                    let endX = safeValues.count > 1 ? size.width - thumbRadius : size.width * 0.89
                    let track = Path { path in
                        path.move(to: CGPoint(x: startX, y: centerY))
                        path.addLine(to: CGPoint(x: endX, y: centerY))
                    }
                    context.stroke(track, with: .color(Color(red: 0.72, green: 0.72, blue: 0.72)), style: StrokeStyle(lineWidth: 4, lineCap: .round))

                    let activeTrack = Path { path in
                        path.move(to: CGPoint(x: startX, y: centerY))
                        path.addLine(to: CGPoint(x: safeValues.count > 1 ? activeX : endX, y: centerY))
                    }
                    context.stroke(activeTrack, with: .color(.setupGreen), style: StrokeStyle(lineWidth: 4, lineCap: .round))
                }

                Circle()
                    .fill(Color.setupGreen)
                    .frame(width: thumbSize, height: thumbSize)
                    .overlay {
                        Text("\(thumbValue)")
                            .font(.android(size: compact ? 17 : 22, weight: .black))
                            .foregroundColor(.adoWhite)
                    }
                    .position(x: activeX, y: geometry.size.height / 2)
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        isDragging = true
                        visualFraction = safeValues.count > 1
                            ? min(max((value.location.x - thumbRadius) / max(travel, 1), 0), 1)
                            : 0
                    }
                    .onEnded { value in
                        let fraction = safeValues.count > 1
                            ? min(max((value.location.x - thumbRadius) / max(travel, 1), 0), 1)
                            : 0
                        let index = min(max(Int((fraction * CGFloat(max(safeValues.count - 1, 0))).rounded()), 0), max(safeValues.count - 1, 0))
                        isDragging = false
                        select(safeValues[index])
                        withAnimation(selectionAnimation(for: motionProfile)) {
                            visualFraction = safeValues.count > 1
                                ? CGFloat(index) / CGFloat(safeValues.count - 1)
                                : 0
                        }
                    }
            )
            .onAppear {
                visualFraction = targetFraction
            }
            .onChange(of: selection) { _ in
                guard !isDragging else { return }
                withAnimation(selectionAnimation(for: motionProfile)) {
                    visualFraction = targetFraction
                }
            }
        }
        .frame(height: compact ? 44 : 58)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Número de rondas")
        .accessibilityValue("\(selection)")
        .accessibilityIdentifier("multiplayer.setup.rounds")
        .accessibilityAdjustableAction { direction in
            let currentIndex = safeValues.firstIndex(of: selection) ?? 0
            switch direction {
            case .increment:
                select(safeValues[min(currentIndex + 1, safeValues.count - 1)])
            case .decrement:
                select(safeValues[max(currentIndex - 1, 0)])
            @unknown default:
                break
            }
        }
    }

}

private struct TeamChoice: View {
    @Binding var selection: Bool
    let actionEffects: HomeActionEffects
    var compact = false
    var motionProfile: MotionProfile = .full

    var body: some View {
        GeometryReader { geometry in
            let controlHeight: CGFloat = compact ? 38 : 70
            let pointerHeight: CGFloat = compact ? 9 : 18
            let fraction: CGFloat = selection ? 1 : 0
            ZStack(alignment: .topLeading) {
                AnimatedSelectionTrack(
                    segmentCount: 2,
                    selectedFraction: fraction,
                    selectedColor: .adoPurpleDeep,
                    compact: compact
                ) {
                    HStack(spacing: 0) {
                        teamButton("NO", identifier: "multiplayer.setup.teams.no", index: 0, fraction: fraction) {
                            selection = false
                        }
                        Rectangle()
                            .fill(.adoInk)
                            .frame(width: compact ? 1 : 2, height: compact ? 22 : 44)
                        teamButton("SÍ", identifier: "multiplayer.setup.teams.yes", index: 1, fraction: fraction) {
                            selection = true
                        }
                    }
                }
                .frame(height: controlHeight)
                .animation(selectionAnimation(for: motionProfile), value: selection)

                TeamSelectionPointer(
                    x: geometry.size.width * (0.25 + 0.5 * fraction),
                    y: controlHeight + pointerHeight / 2 - 5,
                    width: compact ? 16 : 30,
                    height: pointerHeight
                )
                .allowsHitTesting(false)
                .animation(selectionAnimation(for: motionProfile), value: selection)
            }
        }
        .frame(height: compact ? 47 : 86)
    }

    private func teamButton(
        _ title: String,
        identifier: String,
        index: Int,
        fraction: CGFloat,
        action: @escaping () -> Void
    ) -> some View {
        Button {
            actionEffects.perform(action: action)
        } label: {
            Text(title)
                .font(.android(size: compact ? 20 : 25, weight: .black))
                .foregroundColor(interpolatedColor(
                    from: .adoInk,
                    to: .adoWhite,
                    fraction: optionSelectionFraction(index: index, count: 2, fraction: fraction)
                ))
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .contentShape(Rectangle())
        .accessibilityIdentifier(identifier)
        .accessibilityValue(optionSelectionFraction(index: index, count: 2, fraction: fraction) >= 0.5 ? "Seleccionado" : "No seleccionado")
    }
}

private struct TeamSelectionPointer: View {
    let x: CGFloat
    let y: CGFloat
    let width: CGFloat
    let height: CGFloat

    var body: some View {
        TriangleShape()
            .fill(.adoPurpleDeep)
            .rotationEffect(.degrees(180))
            .frame(width: width, height: height)
            .position(x: x, y: y)
    }
}

private struct TriangleShape: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.midX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
        path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
        path.closeSubpath()
        return path
    }
}

private func selectionAnimation(for profile: MotionProfile) -> Animation? {
    switch profile {
    case .full:
        return .easeInOut(duration: 0.22)
    case .reduced:
        return .easeInOut(duration: 0.11)
    case .off:
        return nil
    }
}

private func optionSelectionFraction(index: Int, count: Int, fraction: CGFloat) -> CGFloat {
    guard count > 1 else { return 1 }
    let visualSlot = min(max(fraction, 0), 1) * CGFloat(count - 1)
    return min(max(1 - abs(visualSlot - CGFloat(index)), 0), 1)
}

private func interpolatedColor(from start: Color, to end: Color, fraction: CGFloat) -> Color {
    let startColor = UIColor(start)
    let endColor = UIColor(end)
    var sr: CGFloat = 0
    var sg: CGFloat = 0
    var sb: CGFloat = 0
    var sa: CGFloat = 0
    var er: CGFloat = 0
    var eg: CGFloat = 0
    var eb: CGFloat = 0
    var ea: CGFloat = 0
    startColor.getRed(&sr, green: &sg, blue: &sb, alpha: &sa)
    endColor.getRed(&er, green: &eg, blue: &eb, alpha: &ea)
    let progress = min(max(fraction, 0), 1)
    return Color(
        red: sr + (er - sr) * progress,
        green: sg + (eg - sg) * progress,
        blue: sb + (eb - sb) * progress,
        opacity: sa + (ea - sa) * progress
    )
}

private struct MiniGamesView: View {
    let players: Int
    let teams: Bool
    let rounds: Int
    let actionEffects: HomeActionEffects
    let musicEnabled: Bool
    let muteProgress: CGFloat
    let motionProfile: MotionProfile
    let onMusicToggle: () -> Void
    @Binding var selectedIDs: [String]
    let onBack: () -> Void
    let nextRandomSeed: () -> UInt64
    let onPlay: ([String]) -> Void
    var showsChrome = true
    var onRandomVisibilityChanged: (Bool) -> Void = { _ in }

    private var selectionLimit: Int {
        MultiplayerSetupCatalog.android.availableRoundCounts(gameCount: miniGames.count).contains(rounds)
            ? rounds
            : 0
    }
    private var selectionState: MiniGameSelectionState {
        MiniGameSelectionState.normalized(
            selectedIDs: selectedIDs,
            availableIDs: Set(miniGames.map(\.id)),
            requiredCount: selectionLimit
        )
    }
    @State private var showRandom = false
    @State private var randomSeed: UInt64 = 0
    @State private var randomButtonPressOrigin: CGPoint?

    var body: some View {
        GeometryReader { geometry in
            let compact = AppWindowLayoutPolicy.sizeClass(for: geometry.size) == .compact
            let regularContentHeight = max(geometry.size.height - 92 - 16, 1)
            let regularColumnHeight = regularContentHeight * 0.88
            let footerHeight = compact
                ? 44
                : min(max(regularContentHeight * 0.11, 62), 78)
            let playButtonWidth = min(max(geometry.size.width * 0.90 * 0.105, 148), 196)
            let settingsRowWidth = geometry.size.width * 0.90 * (0.84 * (0.82 / 0.90))
            ZStack {
                if showRandom {
                    MiniGameRandomView(
                        games: miniGames,
                        rounds: selectionLimit,
                        seed: randomSeed,
                        onComplete: { ids in
                            selectedIDs = ids
                            showRandom = false
                            onRandomVisibilityChanged(false)
                            onPlay(ids)
                        }
                    )
                    .id(randomSeed)
                    .transition(.opacity)
                } else {
                    if compact {
                        VStack(spacing: 6) {
                            if showsChrome {
                                ScreenHeader(
                                    title: "SELECTOR DE MINIJUEGOS",
                                    onBack: { actionEffects.perform { onBack() } }
                                )
                                    .padding(.horizontal, 12)
                                    .padding(.top, 8)
                            }
                            MiniGameGridPanel(
                                selectedIDs: selectedIDs,
                                requiredCount: selectionLimit,
                                onToggle: toggle,
                                games: miniGames,
                                compact: true
                            )
                            .frame(width: geometry.size.width * 0.90, height: geometry.size.height * 0.54)
                            .offset(x: -24)
                            HStack(spacing: 6) {
                                settingsBar(compact: true, height: footerHeight)
                                randomButton(compact: true, height: footerHeight)
                                playButton(compact: true, height: footerHeight)
                            }
                            .frame(width: geometry.size.width * 0.90, height: 46)
                            .offset(x: -24)
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    } else {
                        if showsChrome {
                            ScreenHeader(
                                title: "SELECTOR DE MINIJUEGOS",
                                onBack: { actionEffects.perform { onBack() } }
                            )
                                .padding(.horizontal, AppScreenChromeMetrics.tabletHorizontalGutter)
                                .padding(.top, AppScreenChromeMetrics.fullBleedTabletHeaderTop)
                                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                        }

                        VStack(spacing: 20) {
                            MiniGameGridPanel(
                                selectedIDs: selectedIDs,
                                requiredCount: selectionLimit,
                                onToggle: toggle,
                                games: miniGames
                            )
                            .frame(maxWidth: .infinity, maxHeight: .infinity)

                            HStack(spacing: 12) {
                                settingsBar(compact: false, height: footerHeight)
                                randomButton(compact: false, height: footerHeight)
                                playButton(compact: false, height: footerHeight, width: playButtonWidth)
                            }
                            .frame(width: settingsRowWidth, height: footerHeight)
                        }
                        .frame(width: geometry.size.width * 0.90, height: regularColumnHeight)
                        .position(
                            x: geometry.size.width / 2,
                            y: 92 + regularContentHeight / 2 - 34
                        )
                    }
                    if showsChrome {
                        MusicButton(
                            enabled: musicEnabled,
                            muteProgress: muteProgress,
                            motionProfile: motionProfile,
                            onToggle: onMusicToggle
                        )
                        .scaleEffect(compact ? 0.72 : 1)
                        .frame(width: compact ? 58 : 84, height: compact ? 58 : 84)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                        .padding(.trailing, compact ? 8 : AppScreenChromeMetrics.tabletHorizontalGutter)
                        .padding(.bottom, compact ? 8 : AppScreenChromeMetrics.tabletBottomGutter)
                    }
                }
            }
            .animation(selectionAnimation(for: motionProfile), value: showRandom)
        }
        .ignoresSafeArea()
        .onAppear {
            selectedIDs = selectionState.selectedIDs
        }
    }

    private func settingsBar(compact: Bool, height: CGFloat) -> some View {
        HStack(spacing: compact ? 8 : 14) {
            settingItem(
                icon: "MiniGamePlayers",
                label: "\(players) JUGADORES",
                compact: compact,
                iconSize: CGSize(width: compact ? 25 : 34, height: compact ? 21 : 29)
            )
            Rectangle()
                .fill(.adoInk.opacity(0.22))
                .frame(width: 1, height: compact ? 22 : 28)
            settingItem(
                icon: "MiniGameRounds",
                label: "\(rounds) RONDAS",
                compact: compact,
                iconSize: CGSize(width: compact ? 22 : 30, height: compact ? 23 : 31)
            )
            Rectangle()
                .fill(.adoInk.opacity(0.22))
                .frame(width: 1, height: compact ? 22 : 28)
            settingItem(
                icon: "MiniGameVS",
                label: teams ? "POR EQUIPOS" : "SIN EQUIPOS",
                compact: compact,
                iconSize: CGSize(width: compact ? 30 : 42, height: compact ? 19 : 26)
            )
        }
        .padding(.horizontal, compact ? 8 : 18)
        .frame(maxWidth: .infinity)
        .frame(height: height)
        .background(.adoWhite)
        .clipShape(RoundedRectangle(cornerRadius: 22))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoInk.opacity(0.24), lineWidth: 1))
        .shadow(color: .adoPurpleDeep.opacity(0.2), radius: 4, x: 0, y: 2)
    }

    private func randomButton(compact: Bool, height: CGFloat) -> some View {
        let isEnabled = selectionLimit > 0
        return Button {
            actionEffects.perform {
                randomSeed = nextRandomSeed()
                showRandom = true
                onRandomVisibilityChanged(true)
            }
        } label: {
            Image("MiniGameRandom")
                .resizable()
                .renderingMode(.template)
                .foregroundColor(.adoWhite)
                .scaledToFit()
                .frame(width: compact ? 29 : 43, height: compact ? 29 : 43)
                .opacity(isEnabled ? 1 : 0.48)
                .frame(width: height, height: height)
                .background(isEnabled ? .adoRed : .adoRedDark)
                .clipShape(Circle())
                .overlay(
                    Circle().stroke(
                        .adoWhite.opacity(isEnabled ? 0.86 : 0.52),
                        lineWidth: 1
                    )
                )
                .shadow(color: .adoPurpleDeep.opacity(0.2), radius: 4, x: 0, y: 2)
        }
        .simultaneousGesture(
            DragGesture(minimumDistance: 0)
                .onChanged { randomButtonPressOrigin = $0.startLocation }
        )
        .buttonStyle(HomePressFeedbackStyle(
            cornerRadius: height / 2,
            motionProfile: motionProfile,
            pressOrigin: randomButtonPressOrigin
        ))
        .disabled(!isEnabled)
        .accessibilityLabel("Al azar")
    }

    private func playButton(compact: Bool, height: CGFloat, width: CGFloat? = nil) -> some View {
        Button {
            actionEffects.perform { onPlay(selectionState.selectedIDs) }
        } label: {
            Text("JUGAR")
                .font(.android(size: compact ? 10 : 18, weight: .black))
                .foregroundColor(.adoWhite)
                .frame(width: width ?? (compact ? 84 : 112), height: height)
                .background(selectionState.canPlay ? .adoRed : .clear)
                .clipShape(RoundedRectangle(cornerRadius: 22))
                .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoWhite.opacity(0.72), lineWidth: 1))
                .opacity(selectionState.canPlay ? 1 : 0.4)
        }
        .buttonStyle(.plain)
        .disabled(!selectionState.canPlay)
    }

    private func settingItem(
        icon: String,
        label: String,
        compact: Bool,
        iconSize: CGSize
    ) -> some View {
        HStack(spacing: compact ? 4 : 7) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(width: iconSize.width, height: iconSize.height)
                .accessibilityHidden(true)
            Text(label)
                .font(.android(size: compact ? 11 : 15, weight: .black))
                .foregroundColor(.adoInk)
                .lineLimit(1)
                .minimumScaleFactor(0.65)
                .frame(maxWidth: .infinity)
        }
        .frame(maxWidth: .infinity)
    }

    private func toggle(_ game: MiniGameDefinition) {
        actionEffects.perform {
            selectedIDs = selectionState.toggling(
                game.id,
                availableIDs: Set(miniGames.map(\.id))
            ).selectedIDs
        }
    }
}

private struct MiniGameScrollFrames: Equatable {
    var contentMinX: CGFloat?
    var viewportMinX: CGFloat?
}

private struct MiniGameScrollFramesKey: PreferenceKey {
    static var defaultValue = MiniGameScrollFrames(contentMinX: nil, viewportMinX: nil)

    static func reduce(value: inout MiniGameScrollFrames, nextValue: () -> MiniGameScrollFrames) {
        let next = nextValue()
        if next.contentMinX != nil { value.contentMinX = next.contentMinX }
        if next.viewportMinX != nil { value.viewportMinX = next.viewportMinX }
    }
}

private struct MiniGameEdgeFadeMask: View {
    let fadeLeft: Bool
    let fadeRight: Bool
    let fadeWidth: CGFloat
    let viewportWidth: CGFloat

    private var stops: [Gradient.Stop] {
        let edge = min(fadeWidth / max(viewportWidth, 1), 0.45)
        if fadeLeft && fadeRight {
            return [
                .init(color: .clear, location: 0),
                .init(color: .black, location: edge),
                .init(color: .black, location: 1 - edge),
                .init(color: .clear, location: 1)
            ]
        }
        if fadeLeft {
            return [
                .init(color: .clear, location: 0),
                .init(color: .black, location: edge),
                .init(color: .black, location: 1)
            ]
        }
        if fadeRight {
            return [
                .init(color: .black, location: 0),
                .init(color: .black, location: 1 - edge),
                .init(color: .clear, location: 1)
            ]
        }
        return [.init(color: .black, location: 0), .init(color: .black, location: 1)]
    }

    var body: some View {
        LinearGradient(stops: stops, startPoint: .leading, endPoint: .trailing)
    }
}

private struct MiniGameGridPanel: View {
    let selectedIDs: [String]
    let requiredCount: Int
    let onToggle: (MiniGameDefinition) -> Void
    let games: [MiniGameDefinition]
    var compact = false
    @State private var scrollOffset: CGFloat = 0
    @State private var lastScrollAnchorStep = -1

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                if compact {
                    let horizontalSpacing: CGFloat = 10
                    let rowCardWidth: CGFloat = 92
                    let viewportWidth = max(geometry.size.width - 36, 1)
                    let viewportHeight = max(geometry.size.height - 20, 1)
                    let columnCount = max((games.count + 1) / 2, 1)
                    let rowWidth = rowCardWidth * CGFloat(columnCount)
                        + horizontalSpacing * CGFloat(max(columnCount - 1, 0))
                    let scrollRange = max(rowWidth - viewportWidth, 0)
                    let needsScroll = scrollRange > 0
                    let fadeLeft = scrollOffset > 1
                    let fadeRight = needsScroll && scrollOffset < scrollRange - 1
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: horizontalSpacing) {
                            ForEach(Array(stride(from: 0, to: games.count, by: 2)), id: \.self) { start in
                                VStack(spacing: 8) {
                                    ForEach(Array(games[start..<min(start + 2, games.count)])) { game in
                                        let order = selectedIDs.firstIndex(of: game.id).map { $0 + 1 }
                                        MiniGameCard(
                                            game: game,
                                            selectedOrder: order,
                                            requiredCount: requiredCount,
                                            compact: true
                                        ) { onToggle(game) }
                                            .frame(width: rowCardWidth)
                                    }
                                }
                                .frame(maxHeight: .infinity)
                            }
                        }
                        .frame(width: max(rowWidth, viewportWidth), height: viewportHeight, alignment: .leading)
                        .background {
                            GeometryReader { contentGeometry in
                                Color.clear.preference(
                                    key: MiniGameScrollFramesKey.self,
                                    value: MiniGameScrollFrames(
                                        contentMinX: contentGeometry.frame(in: .global).minX,
                                        viewportMinX: nil
                                    )
                                )
                            }
                        }
                    }
                    .frame(width: viewportWidth, height: viewportHeight)
                    .background {
                        GeometryReader { viewportGeometry in
                            Color.clear.preference(
                                key: MiniGameScrollFramesKey.self,
                                value: MiniGameScrollFrames(
                                    contentMinX: nil,
                                    viewportMinX: viewportGeometry.frame(in: .global).minX
                                )
                            )
                        }
                    }
                    .mask {
                        MiniGameEdgeFadeMask(
                            fadeLeft: fadeLeft,
                            fadeRight: fadeRight,
                            fadeWidth: 48,
                            viewportWidth: viewportWidth
                        )
                    }
                    .onPreferenceChange(MiniGameScrollFramesKey.self) { frames in
                        guard let contentMinX = frames.contentMinX,
                              let viewportMinX = frames.viewportMinX else { return }
                        scrollOffset = min(max(viewportMinX - contentMinX, 0), scrollRange)
                    }
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                } else {
                    let horizontalSpacing: CGFloat = 22
                    let verticalSpacing: CGFloat = 20
                    let inset = min(max(geometry.size.height * 0.085, 24), 46)
                    let viewportWidth = max(geometry.size.width - inset * 2, 1)
                    let viewportHeight = max(geometry.size.height - inset * 2, 1)
                    let layoutWidth = geometry.size.width * (0.82 / 0.90)
                    let sizingInset = min(max(layoutWidth * 0.09, 24), 92)
                    let sizingWidth = max(layoutWidth - sizingInset * 2, 1)
                    let visibleColumns = min(max(games.count, 1), 4)
                    let cardWidth = max(
                        (sizingWidth - horizontalSpacing * CGFloat(visibleColumns - 1)) / CGFloat(visibleColumns),
                        1
                    )
                    let cardHeight = max((viewportHeight - verticalSpacing) / 2, 1)

                    if games.count <= 2 {
                        let rowCardWidth = min(max(cardWidth, 96), max(viewportHeight - 42, 120))
                        let rowCardHeight = min(viewportHeight, rowCardWidth + 42)
                        let rowWidth = rowCardWidth * CGFloat(games.count)
                            + horizontalSpacing * CGFloat(max(games.count - 1, 0))
                        let scrollRange = max(rowWidth - viewportWidth, 0)
                        let needsScroll = scrollRange > 0
                        let fadeLeft = scrollOffset > 1
                        let fadeRight = needsScroll && scrollOffset < scrollRange - 1
                        let fadeWidth = min(max(geometry.size.width * 0.16, 128), 192)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(alignment: .center, spacing: horizontalSpacing) {
                                ForEach(games) { game in
                                    let order = selectedIDs.firstIndex(of: game.id).map { $0 + 1 }
                                    MiniGameCard(
                                        game: game,
                                        selectedOrder: order,
                                        requiredCount: requiredCount
                                    ) { onToggle(game) }
                                        .frame(width: rowCardWidth, height: rowCardHeight, alignment: .top)
                                }
                            }
                            .frame(
                                width: max(rowWidth, viewportWidth),
                                height: viewportHeight,
                                alignment: .leading
                            )
                            .background {
                                GeometryReader { contentGeometry in
                                    Color.clear.preference(
                                        key: MiniGameScrollFramesKey.self,
                                        value: MiniGameScrollFrames(
                                            contentMinX: contentGeometry.frame(in: .global).minX,
                                            viewportMinX: nil
                                        )
                                    )
                                }
                            }
                        }
                        .frame(width: viewportWidth, height: viewportHeight, alignment: .topLeading)
                        .background {
                            GeometryReader { viewportGeometry in
                                Color.clear.preference(
                                    key: MiniGameScrollFramesKey.self,
                                    value: MiniGameScrollFrames(
                                        contentMinX: nil,
                                        viewportMinX: viewportGeometry.frame(in: .global).minX
                                    )
                                )
                            }
                        }
                        .mask {
                            MiniGameEdgeFadeMask(
                                fadeLeft: fadeLeft,
                                fadeRight: fadeRight,
                                fadeWidth: fadeWidth,
                                viewportWidth: viewportWidth
                            )
                        }
                        .onPreferenceChange(MiniGameScrollFramesKey.self) { frames in
                            guard let contentMinX = frames.contentMinX,
                                  let viewportMinX = frames.viewportMinX else { return }
                            scrollOffset = min(max(viewportMinX - contentMinX, 0), scrollRange)
                        }
                        .position(x: geometry.size.width / 2, y: geometry.size.height / 2)
                    } else {
                    let columnCount = (games.count + 1) / 2
                    let rowWidth = cardWidth * CGFloat(columnCount) + horizontalSpacing * CGFloat(max(columnCount - 1, 0))
                    let needsScroll = rowWidth > viewportWidth
                    let scrollRange = max(rowWidth - viewportWidth, 0)
                    let fadeLeft = scrollOffset > 1
                    let fadeRight = needsScroll && scrollOffset < scrollRange - 1
                    let fadeWidth = min(max(geometry.size.width * 0.16, 128), 192)
                    let fraction = scrollRange > 0 ? min(max(scrollOffset / scrollRange, 0), 1) : 0

                    ScrollViewReader { proxy in
                        ZStack {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: horizontalSpacing) {
                                    ForEach(Array(stride(from: 0, to: games.count, by: 2)), id: \.self) { start in
                                        VStack(spacing: verticalSpacing) {
                                            ForEach(Array(games[start..<min(start + 2, games.count)])) { game in
                                                let order = selectedIDs.firstIndex(of: game.id).map { $0 + 1 }
                                                MiniGameCard(
                                                    game: game,
                                                    selectedOrder: order,
                                                    requiredCount: requiredCount
                                                ) { onToggle(game) }
                                                    .frame(width: cardWidth, height: cardHeight)
                                            }
                                        }
                                        .id("miniGameGridColumn-\(start / 2)")
                                    }
                                }
                                .frame(
                                    width: max(rowWidth, viewportWidth),
                                    height: viewportHeight,
                                    alignment: needsScroll ? .leading : .center
                                )
                                .background {
                                    GeometryReader { contentGeometry in
                                        Color.clear.preference(
                                            key: MiniGameScrollFramesKey.self,
                                            value: MiniGameScrollFrames(
                                                contentMinX: contentGeometry.frame(in: .global).minX,
                                                viewportMinX: nil
                                            )
                                        )
                                    }
                                }
                            }
                            .frame(width: viewportWidth, height: viewportHeight)
                            .background {
                                GeometryReader { viewportGeometry in
                                    Color.clear.preference(
                                        key: MiniGameScrollFramesKey.self,
                                        value: MiniGameScrollFrames(
                                            contentMinX: nil,
                                            viewportMinX: viewportGeometry.frame(in: .global).minX
                                        )
                                    )
                                }
                            }
                            .mask {
                                MiniGameEdgeFadeMask(
                                    fadeLeft: fadeLeft,
                                    fadeRight: fadeRight,
                                    fadeWidth: fadeWidth,
                                    viewportWidth: viewportWidth
                                )
                            }
                            .clipped()
                            .onPreferenceChange(MiniGameScrollFramesKey.self) { frames in
                                guard let contentMinX = frames.contentMinX,
                                      let viewportMinX = frames.viewportMinX else { return }
                                scrollOffset = min(max(viewportMinX - contentMinX, 0), scrollRange)
                            }
                            .position(x: geometry.size.width / 2, y: geometry.size.height / 2)

                            if needsScroll {
                                VStack(spacing: 2) {
                                    HStack(spacing: 8) {
                                        MiniGameScrollHintArrow(pointsLeft: true)
                                        Text("DESLIZA PARA VER MÁS")
                                            .font(.android(size: 11, weight: .black))
                                            .tracking(1)
                                            .offset(y: 2)
                                        MiniGameScrollHintArrow(pointsLeft: false)
                                    }
                                    .foregroundColor(.adoWhite)
                                    .frame(height: 20)

                                    MiniGameScrollIndicator(
                                        progress: fraction,
                                        thumbFraction: viewportWidth / max(rowWidth, viewportWidth)
                                    ) { requestedProgress in
                                        let normalizedProgress = min(max(requestedProgress, 0), 1)
                                        scrollOffset = normalizedProgress * scrollRange
                                        let maxColumn = max(columnCount - visibleColumns, 0)
                                        let column = Int((normalizedProgress * CGFloat(maxColumn)).rounded())
                                        guard column != lastScrollAnchorStep else { return }
                                        lastScrollAnchorStep = column
                                        withAnimation(.easeOut(duration: 0.18)) {
                                            proxy.scrollTo("miniGameGridColumn-\(column)", anchor: .leading)
                                        }
                                    }
                                    .frame(height: max(inset - 22, 14))
                                }
                                .frame(width: viewportWidth, height: inset)
                                .position(x: geometry.size.width / 2, y: geometry.size.height - inset / 2)
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(compact ? Color.adoPurpleDeep.opacity(0.76) : .clear)
        .clipShape(RoundedRectangle(cornerRadius: 20))
        .overlay {
            if compact {
                RoundedRectangle(cornerRadius: 20)
                    .stroke(.adoWhite.opacity(0.72), lineWidth: 1)
            }
        }
    }
}

private struct MiniGameScrollHintArrow: View {
    let pointsLeft: Bool

    var body: some View {
        Image(systemName: pointsLeft ? "chevron.left" : "chevron.right")
            .font(.system(size: 8, weight: .semibold))
            .frame(width: 6, height: 8)
            .accessibilityHidden(true)
    }
}

private struct MiniGameScrollIndicator: View {
    let progress: CGFloat
    let thumbFraction: CGFloat
    let onSeek: (CGFloat) -> Void

    var body: some View {
        GeometryReader { geometry in
            let trackInset: CGFloat = 8
            let trackWidth = max(geometry.size.width - trackInset * 2, 1)
            let viewportFraction = min(max(progress, 0), 1)
            let thumbWidth = min(max(trackWidth * min(max(thumbFraction, 0), 1), 36), trackWidth)
            let travel = max(trackWidth - thumbWidth, 0)

            ZStack(alignment: .leading) {
                Capsule()
                    .fill(.adoInk.opacity(0.24))
                    .frame(width: trackWidth, height: 3)
                Capsule()
                    .fill(.adoRed)
                    .frame(width: thumbWidth, height: min(geometry.size.height, 8))
                    .offset(x: travel * viewportFraction)
            }
            .frame(width: trackWidth, height: 8)
            .padding(.horizontal, trackInset)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        let requested = (value.location.x - trackInset - thumbWidth / 2) / max(travel, 1)
                        onSeek(min(max(requested, 0), 1))
                    }
                    .onEnded { value in
                        let requested = (value.location.x - trackInset - thumbWidth / 2) / max(travel, 1)
                        onSeek(min(max(requested, 0), 1))
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Barra de desplazamiento horizontal de minijuegos")
        .accessibilityValue("\(Int(min(max(progress, 0), 1) * 100))%")
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment:
                onSeek(min(progress + 0.1, 1))
            case .decrement:
                onSeek(max(progress - 0.1, 0))
            @unknown default:
                break
            }
        }
    }
}

private struct MiniGameRandomView: View {
    let games: [MiniGameDefinition]
    let rounds: Int
    let seed: UInt64
    let onComplete: ([String]) -> Void
    @State private var indexes: [Int]
    @State private var isSpinning = true

    init(
        games: [MiniGameDefinition],
        rounds: Int,
        seed: UInt64,
        onComplete: @escaping ([String]) -> Void
    ) {
        self.games = games
        self.rounds = rounds
        self.seed = seed
        self.onComplete = onComplete
        _indexes = State(initialValue: Array(0..<max(rounds, 1)).map { $0 % max(games.count, 1) })
    }

    var body: some View {
        GeometryReader { geometry in
            let reelCount = max(rounds, 1)
            let displayIndexes = indexes.isEmpty
                ? Array(0..<reelCount).map { $0 % max(games.count, 1) }
                : indexes
            let rows: [[Int]] = randomReelRows(displayIndexes)
            let horizontalSpacing: CGFloat = 16
            let verticalSpacing: CGFloat = 16
            let rowWidth = geometry.size.width * 0.86
            let columnCount = max(rows.map(\.count).max() ?? 1, 1)
            let squareWidth = max((rowWidth - horizontalSpacing * CGFloat(columnCount - 1)) / CGFloat(columnCount), 1)
            let squareHeight = max((geometry.size.height * 0.78 - verticalSpacing * CGFloat(max(rows.count - 1, 0))) / CGFloat(max(rows.count, 1)), 1)
            let squareSize = min(squareWidth, squareHeight, 320) * 0.8

            VStack(spacing: verticalSpacing) {
                ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                    HStack(spacing: horizontalSpacing) {
                        ForEach(Array(row.enumerated()), id: \.offset) { _, index in
                            if !games.isEmpty {
                                MiniGameRandomSlot(
                                    game: games[index % games.count],
                                    isSpinning: isSpinning,
                                    size: squareSize
                                )
                            }
                        }
                    }
                    .frame(width: rowWidth, alignment: .center)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
        }
        .ignoresSafeArea()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("minigame.random")
        .accessibilityLabel(isSpinning ? "Selección aleatoria en curso" : "Juegos seleccionados al azar")
        .task(id: seed) {
            guard rounds > 0, !games.isEmpty,
                  let selectedIDs = MiniGameRoundSelector.selectGameIDs(
                    availableGameIDs: games.map(\.id),
                    totalRounds: rounds,
                    seed: seed
                  ) else {
                onComplete([])
                return
            }

            isSpinning = true
            var spinRandom = MiniGameSpinRandom(seed: seed ^ 0x5EED)
            let targetIndexes = selectedIDs.compactMap { selectedID in
                games.firstIndex { $0.id == selectedID }
            }
            var stoppedReels = Set<Int>()
            let framesBeforeFirstStop = 18
            let stopIntervalFrames = 4
            let totalFrames = framesBeforeFirstStop + (max(rounds, 1) - 1) * stopIntervalFrames

            for frame in 0..<totalFrames {
                var nextIndexes = indexes
                for index in nextIndexes.indices where !stoppedReels.contains(index) {
                    guard games.count > 1 else { continue }
                    let offset = spinRandom.nextInt(upperBound: games.count - 1) + 1
                    nextIndexes[index] = (nextIndexes[index] + offset) % games.count
                }

                let completedFrames = frame + 1
                var reelStoppedThisFrame = false
                if completedFrames >= framesBeforeFirstStop,
                   (completedFrames - framesBeforeFirstStop) % stopIntervalFrames == 0 {
                    let reelIndex = (completedFrames - framesBeforeFirstStop) / stopIntervalFrames
                    if targetIndexes.indices.contains(reelIndex) {
                        nextIndexes[reelIndex] = targetIndexes[reelIndex]
                        stoppedReels.insert(reelIndex)
                        reelStoppedThisFrame = true
                    }
                }
                indexes = nextIndexes

                let frameDelay = UInt64(120 + frame * 2 + (reelStoppedThisFrame ? 86 : 0)) * 1_000_000
                do {
                    try await Task.sleep(nanoseconds: frameDelay)
                } catch {
                    return
                }
                if Task.isCancelled { return }
            }

            isSpinning = false
            do {
                try await Task.sleep(nanoseconds: 2_000_000_000)
            } catch {
                return
            }
            guard !Task.isCancelled else { return }
            onComplete(selectedIDs)
        }
    }
}

private struct MiniGameRandomSlot: View {
    let game: MiniGameDefinition
    let isSpinning: Bool
    let size: CGFloat

    var body: some View {
        ZStack(alignment: .bottom) {
            MiniGameArtworkImage(artworkKey: game.artworkKey)
                .frame(width: size, height: size)
                .background(game.color)
                .clipShape(RoundedRectangle(cornerRadius: 18))

            Text(game.title)
                .font(.android(size: 19, weight: .black))
                .foregroundColor(.adoWhite)
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .truncationMode(.tail)
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
                .frame(maxWidth: .infinity)
                .background(Color.adoPurpleDeep.opacity(0.78))
        }
        .frame(width: size, height: size)
        .background(game.color)
        .clipShape(RoundedRectangle(cornerRadius: 18))
        .overlay {
            RoundedRectangle(cornerRadius: 18)
                .stroke(.adoWhite.opacity(isSpinning ? 0.72 : 1), lineWidth: isSpinning ? 2 : 3)
        }
        .accessibilityLabel(game.title)
    }
}

private func randomReelRows(_ indexes: [Int]) -> [[Int]] {
    switch indexes.count {
    case ...3:
        return [indexes]
    case 4:
        return [Array(indexes.prefix(2)), Array(indexes.dropFirst(2))]
    default:
        return stride(from: 0, to: indexes.count, by: 3).map {
            Array(indexes[$0..<min($0 + 3, indexes.count)])
        }
    }
}

private struct MiniGameSpinRandom {
    private var state: UInt64

    init(seed: UInt64) { state = seed }

    mutating func nextInt(upperBound: Int) -> Int {
        guard upperBound > 0 else { return 0 }
        state &+= 0x9E3779B97F4A7C15
        var value = state
        value = (value ^ (value >> 30)) &* 0xBF58476D1CE4E5B9
        value = (value ^ (value >> 27)) &* 0x94D049BB133111EB
        value ^= value >> 31
        return Int(value % UInt64(upperBound))
    }
}

private struct MiniGameCard: View {
    let game: MiniGameDefinition
    let selectedOrder: Int?
    let requiredCount: Int
    var compact = false
    let onTap: () -> Void

    var body: some View {
        GeometryReader { geometry in
            let availableArtworkSide = compact
                ? geometry.size.width
                : max(geometry.size.height - 42, 1)
            let artworkSide = min(geometry.size.width, availableArtworkSide)
            let cardScale = compact ? 1 : min(max(artworkSide / 132, 0.75), 1.5)
            ZStack {
                VStack(spacing: compact ? 4 : 8 * cardScale) {
                    ZStack(alignment: .topLeading) {
                        MiniGameArtworkImage(artworkKey: game.artworkKey)
                            .frame(width: artworkSide, height: artworkSide)
                            .background(game.color)
                            .clipShape(RoundedRectangle(cornerRadius: compact ? 8 : 14))
                        if let selectedOrder {
                            Text("\(selectedOrder)")
                                .font(.android(size: compact ? 12 : 18 * cardScale, weight: .black))
                                .foregroundColor(.adoWhite)
                                .frame(width: compact ? 22 : 32 * cardScale, height: compact ? 22 : 32 * cardScale)
                                .background(.adoRed)
                                .clipShape(Circle())
                                .overlay(Circle().stroke(.adoWhite, lineWidth: compact ? 2 : 2 * cardScale))
                                .padding(compact ? 4 : 6 * cardScale)
                        }
                    }
                    .overlay(RoundedRectangle(cornerRadius: compact ? 8 : 14).stroke(selectedOrder == nil ? .adoInk.opacity(0.28) : .adoRedLight, lineWidth: selectedOrder == nil ? 1 : 3))
                    .shadow(color: .adoPurpleDeep.opacity(compact ? 0.18 : 0.30), radius: compact ? 4 : 12 * cardScale, x: 0, y: compact ? 2 : 4 * cardScale)
                    Text(game.title)
                        .font(.android(size: compact ? 10 : 13 * cardScale, weight: .black))
                        .foregroundColor(.adoWhite)
                        .lineLimit(1)
                        .minimumScaleFactor(0.65)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .allowsHitTesting(false)

                Button(action: onTap) {
                    Color.clear
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("minigame.option.\(game.id)")
                .accessibilityLabel(game.title)
                .accessibilityValue(
                    selectedOrder.map { "Seleccionado \($0) de \(requiredCount)" }
                        ?? "No seleccionado"
                )
            }
        }
        .frame(minHeight: compact ? 108 : nil)
    }
}

private struct MiniGameArtworkImage: View {
    let artworkKey: String

    var body: some View {
        Group {
            if let url = Bundle.main.url(
                forResource: artworkKey,
                withExtension: "png",
                subdirectory: "MiniGameAssets"
            ), let image = UIImage(contentsOfFile: url.path) {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
            } else {
                Color.clear
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityIdentifier("minigame.artwork.\(artworkKey)")
        .accessibilityLabel("Arte de minijuego")
    }
}

private extension MiniGameDefinition {
    var color: Color {
        Color(
            red: Double((accentARGB >> 16) & 0xFF) / 255,
            green: Double((accentARGB >> 8) & 0xFF) / 255,
            blue: Double(accentARGB & 0xFF) / 255,
            opacity: Double((accentARGB >> 24) & 0xFF) / 255
        )
    }
}

// MARK: - Individual map

private struct IndividualMapView: View {
    @ObservedObject var composition: AppComposition
    let homeActionEffects: HomeActionEffects
    let onBack: () -> Void
    let motionProfile: MotionProfile
    let musicEnabled: Bool
    let muteProgress: CGFloat
    let onMusicToggle: () -> Void

    var body: some View {
        ZStack(alignment: .top) {
            Color.white.ignoresSafeArea()
            IllustratedMapRenderer(
                motionProfile: motionProfile,
                unlockedPlaceIDs: composition.individualProgression.unlockedPlaceIDs,
                onPlaceSelected: { placeID in
                    homeActionEffects.perform {
                        composition.presentIndividualPlacePopup(placeID: placeID)
                    }
                }
            )
                .ignoresSafeArea()
                HStack {
                    Button {
                        homeActionEffects.perform { onBack() }
                    } label: {
                        AndroidAssetImage(name: "AdoIconBack")
                            .frame(width: AppScreenChromeMetrics.backIconSize, height: AppScreenChromeMetrics.backIconSize)
                            .frame(width: AppScreenChromeMetrics.backButtonSize, height: AppScreenChromeMetrics.backButtonSize)
                            .background(.adoPurpleDeep.opacity(0.78))
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(.adoPurpleDeep, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Back")
                    .accessibilityIdentifier("navigation.back")
                    Spacer()
                    Text("RUTA INDIVIDUAL")
                        .font(.android(size: 26, weight: .black))
                        .foregroundColor(.adoPurpleDeep)
                        .padding(.horizontal, 20)
                        .frame(height: AppScreenChromeMetrics.backButtonSize)
                        .background(.adoWhite.opacity(0.96))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    Spacer()
                    Color.clear
                        .frame(width: AppScreenChromeMetrics.backButtonSize, height: AppScreenChromeMetrics.backButtonSize)
                        .accessibilityHidden(true)
                }
                .padding(.horizontal, AppScreenChromeMetrics.tabletHorizontalGutter)
                .padding(.top, AppScreenChromeMetrics.tabletTopGutter)

            MusicButton(
                enabled: musicEnabled,
                muteProgress: muteProgress,
                onToggle: onMusicToggle
            )
            .frame(width: AppScreenChromeMetrics.utilityButtonSize, height: AppScreenChromeMetrics.utilityButtonSize * 0.82)
            .background(.adoPurpleDeep.opacity(0.78))
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(.adoWhite.opacity(0.82), lineWidth: 1))
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            .padding(.trailing, AppScreenChromeMetrics.tabletHorizontalGutter)
            .padding(.bottom, AppScreenChromeMetrics.tabletBottomGutter)
            .ignoresSafeArea(edges: .bottom)

            if let placeID = composition.individualPopupPlaceID,
               let popupState = composition.individualProgression.popupState(for: placeID) {
                IndividualPlacePopupView(
                    state: popupState,
                    motionProfile: motionProfile,
                    homeActionEffects: homeActionEffects,
                    onDismiss: composition.dismissIndividualPlacePopup,
                    onLevelSelected: { level in
                        composition.launchIndividualGameplay(placeID: placeID, level: level)
                    }
                )
                .zIndex(2)
            }
        }
    }
}

private struct RoadMapCanvas: View {
    var body: some View {
        Canvas { context, size in
            let unit = min(size.width / 18, size.height / 12)
            let road = unit * 0.72
            let yellow = Color(red: 0.96, green: 0.72, blue: 0.11)
            let asphalt = Color(red: 0.31, green: 0.31, blue: 0.35)
            let marking = Color.white.opacity(0.9)

            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(red: 0.15, green: 0.32, blue: 0.19)))

            func line(_ start: CGPoint, _ end: CGPoint, width: CGFloat, color: Color, dash: [CGFloat] = []) {
                var path = Path()
                path.move(to: start)
                path.addLine(to: end)
                context.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .butt, dash: dash))
            }

            let horizontalY: [CGFloat] = [0.25, 0.53, 0.80].map { size.height * $0 }
            let verticalX: [CGFloat] = [0.18, 0.46, 0.74].map { size.width * $0 }
            for y in horizontalY {
                line(CGPoint(x: -40, y: y), CGPoint(x: size.width + 40, y: y), width: road + 9, color: yellow)
                line(CGPoint(x: -40, y: y), CGPoint(x: size.width + 40, y: y), width: road, color: asphalt)
                line(CGPoint(x: -40, y: y), CGPoint(x: size.width + 40, y: y), width: 4, color: marking, dash: [20, 18])
            }
            for x in verticalX {
                line(CGPoint(x: x, y: -40), CGPoint(x: x, y: size.height + 40), width: road + 9, color: yellow)
                line(CGPoint(x: x, y: -40), CGPoint(x: x, y: size.height + 40), width: road, color: asphalt)
                line(CGPoint(x: x, y: -40), CGPoint(x: x, y: size.height + 40), width: 4, color: marking, dash: [20, 18])
            }

            let roundabout = CGPoint(x: size.width * 0.60, y: size.height * 0.53)
            let radius = unit * 1.0
            context.fill(Path(ellipseIn: CGRect(x: roundabout.x - radius - road / 2, y: roundabout.y - radius - road / 2, width: (radius + road / 2) * 2, height: (radius + road / 2) * 2)), with: .color(asphalt))
            context.fill(Path(ellipseIn: CGRect(x: roundabout.x - radius + road / 2, y: roundabout.y - radius + road / 2, width: (radius - road / 2) * 2, height: (radius - road / 2) * 2)), with: .color(.white))
            context.stroke(Path(ellipseIn: CGRect(x: roundabout.x - radius - road / 2, y: roundabout.y - radius - road / 2, width: (radius + road / 2) * 2, height: (radius + road / 2) * 2)), with: .color(yellow), style: StrokeStyle(lineWidth: 4, dash: [13, 17]))

            for crosswalk in [CGPoint(x: size.width * 0.34, y: horizontalY[1]), CGPoint(x: size.width * 0.86, y: horizontalY[1]), CGPoint(x: verticalX[1], y: size.height * 0.38)] {
                for index in 0..<5 {
                    let offset = CGFloat(index - 2) * 10
                    let rect = CGRect(x: crosswalk.x + offset - 3, y: crosswalk.y - road / 2 + 6, width: 6, height: road - 12)
                    context.fill(Path(rect), with: .color(marking))
                }
            }
        }
    }
}

// MARK: - Podium

private struct PodiumView: View {
    let players: Int
    let teams: Bool
    let rounds: Int
    let onHome: () -> Void
    @State private var revealCount = 0

    private var standings: [(String, Int)] {
        let count = teams ? 2 : min(max(players, 2), 4)
        let labels = teams ? ["EQUIPO 1", "EQUIPO 2"] : (1...count).map { "JUGADOR \($0)" }
        return labels.enumerated().map { index, label in (label, rounds * 100 + 120 - index * (teams ? 75 : 55)) }
    }

    var body: some View {
        GeometryReader { geometry in
            let compact = geometry.size.width < 760 || geometry.size.height < 600
            ZStack {
                AdoBackground()
                VStack(spacing: 0) {
                    Text("PODIO")
                        .font(.android(size: compact ? 26 : 30, weight: .black))
                        .foregroundColor(.adoWhite)
                    Text("\(players) jugadores  ·  \(teams ? "Por equipos" : "Sin equipos")  ·  \(rounds) rondas")
                        .font(.android(size: compact ? 12 : 16, weight: .bold))
                        .foregroundColor(.adoRed)
                        .padding(.top, compact ? 4 : 8)
                    podiumBoard(compact: compact)
                        .frame(width: geometry.size.width * (compact ? 0.84 : 0.70), height: geometry.size.height * (compact ? 0.47 : 0.40))
                        .padding(.top, compact ? 8 : 20)
                    if revealCount >= standings.count {
                        PodiumCelebration(standings: standings, teams: teams, compact: compact)
                            .frame(height: compact ? 52 : 92)
                            .padding(.top, compact ? 6 : 16)
                            .transition(.opacity)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.top, compact ? 12 : 24)
                .padding(.bottom, compact ? 12 : 36)

                Button(action: onHome) {
                    HomeActionIcon()
                        .padding(compact ? 12 : 17)
                        .frame(width: compact ? 58 : 72, height: compact ? 58 : 72)
                        .background(.adoRed)
                        .clipShape(RoundedRectangle(cornerRadius: compact ? 14 : 18))
                        .overlay(RoundedRectangle(cornerRadius: compact ? 14 : 18).stroke(.adoWhite, lineWidth: 2))
                }
                .buttonStyle(.plain)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                .padding(.trailing, compact ? 10 : 28)
                .padding(.bottom, compact ? 10 : 22)
            }
        }
        .ignoresSafeArea()
        .onAppear {
            revealCount = 0
            for index in standings.indices {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.35 + Double(index) * 0.3) {
                    withAnimation(.easeOut(duration: 0.35)) { revealCount = index + 1 }
                }
            }
        }
    }

    @ViewBuilder
    private func podiumBoard(compact: Bool) -> some View {
        VStack(spacing: 0) {
            Text("RESULTADOS FINALES")
                .font(.android(size: compact ? 15 : 20, weight: .black))
                .foregroundColor(.adoInk)
            Text(teams ? "Clasificación por equipos" : "Clasificación individual")
                .font(.android(size: compact ? 10 : 14, weight: .medium))
                .foregroundColor(.adoPurple)
                .padding(.top, compact ? 3 : 6)
                .padding(.bottom, compact ? 7 : 14)
            ForEach(Array(standings.enumerated()), id: \.offset) { index, standing in
                if index < revealCount {
                    HStack(spacing: compact ? 7 : 14) {
                        Text("\(index + 1)")
                            .font(.android(size: compact ? 12 : 16, weight: .black))
                            .foregroundColor(.adoWhite)
                            .frame(width: compact ? 26 : 34, height: compact ? 26 : 34)
                            .background(index == 0 ? .adoRed : .adoPurple)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(.adoWhite.opacity(0.86), lineWidth: 1))
                        AdoMobilityIcon(kind: teams ? .group : .person, tint: .adoWhite)
                            .frame(width: compact ? (teams ? 26 : 22) : (teams ? 34 : 29), height: compact ? 26 : 34)
                        Text(standing.0)
                            .font(.android(size: compact ? 12 : 17, weight: .black))
                            .foregroundColor(.adoWhite)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text("\(standing.1) PTS")
                            .font(.android(size: compact ? 12 : 17, weight: .black))
                            .foregroundColor(.adoWhite.opacity(index == 0 ? 1 : 0.88))
                    }
                    .padding(.horizontal, compact ? 10 : 16)
                    .frame(maxWidth: .infinity)
                    .frame(height: compact ? 40 : 62)
                    .background(index == 0 ? .adoRed : .adoPurpleDeep)
                    .clipShape(RoundedRectangle(cornerRadius: compact ? 10 : 16))
                    .overlay(RoundedRectangle(cornerRadius: compact ? 10 : 16).stroke(index == 0 ? .adoGold : .adoWhite.opacity(0.42), lineWidth: index == 0 ? 2 : 1))
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                }
                if index < standings.count - 1 && index < revealCount - 1 {
                    Spacer().frame(height: compact ? 5 : 8)
                }
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, compact ? 14 : 30)
        .padding(.vertical, compact ? 12 : 24)
        .background(.adoWhite.opacity(0.96))
        .clipShape(RoundedRectangle(cornerRadius: compact ? 18 : 26))
        .overlay(RoundedRectangle(cornerRadius: compact ? 18 : 26).stroke(.adoWhite, lineWidth: 2))
    }
}

private struct PodiumCelebration: View {
    let standings: [(String, Int)]
    let teams: Bool
    var compact = false
    @State private var bob = false

    var body: some View {
        HStack(alignment: .bottom, spacing: compact ? 14 : 28) {
            ForEach(Array(standings.prefix(3).enumerated()), id: \.offset) { index, standing in
                VStack(spacing: compact ? 1 : 3) {
                    AdoMobilityIcon(kind: teams ? .group : .person, tint: index == 0 ? .adoGold : .adoWhite)
                        .frame(width: compact ? (teams ? 28 : 24) : (teams ? 42 : 36), height: compact ? (teams ? 30 : 28) : (teams ? 46 : 42))
                        .offset(y: bob ? -5 : 0)
                    Text(standing.0)
                        .font(.android(size: compact ? 8 : 11, weight: .bold))
                        .foregroundColor(.adoWhite)
                        .lineLimit(1)
                }
            }
        }
        .onAppear {
            withAnimation(.easeInOut(duration: 1.35).repeatForever(autoreverses: true)) { bob = true }
        }
    }
}

private struct HomeActionIcon: View {
    var body: some View {
        Canvas { context, size in
            var roof = Path()
            roof.move(to: CGPoint(x: size.width * 0.12, y: size.height * 0.48))
            roof.addLine(to: CGPoint(x: size.width * 0.50, y: size.height * 0.12))
            roof.addLine(to: CGPoint(x: size.width * 0.88, y: size.height * 0.48))
            context.stroke(
                roof,
                with: .color(.adoWhite),
                style: StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round)
            )
            context.stroke(
                Path(roundedRect: CGRect(x: size.width * 0.25, y: size.height * 0.43, width: size.width * 0.50, height: size.height * 0.40), cornerRadius: 3),
                with: .color(.adoWhite),
                style: StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round)
            )
        }
    }
}

private enum MobilityIconKind {
    case person
    case group
    case shield
    case visibility
}

private struct AdoMobilityIcon: View {
    let kind: MobilityIconKind
    let tint: Color

    var body: some View {
        Canvas { context, size in
            let scale = min(size.width, size.height) / 100
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            func x(_ value: CGFloat, shift: CGFloat = 0) -> CGFloat { center.x + (value - 50 + shift) * scale }
            func y(_ value: CGFloat) -> CGFloat { center.y + (value - 50) * scale }
            let stroke = StrokeStyle(lineWidth: max(2.2, 5 * scale), lineCap: .round, lineJoin: .round)

            func person(_ shift: CGFloat, _ personScale: CGFloat) {
                context.stroke(Path(ellipseIn: CGRect(x: x(42 + shift * personScale), y: y(15), width: 16 * scale * personScale, height: 16 * scale * personScale)), with: .color(tint), style: stroke)
                var path = Path()
                path.move(to: CGPoint(x: x(50 + shift), y: y(32)))
                path.addLine(to: CGPoint(x: x(50 + shift), y: y(60)))
                path.move(to: CGPoint(x: x(50 + shift), y: y(40)))
                path.addLine(to: CGPoint(x: x(36 + shift), y: y(51)))
                path.move(to: CGPoint(x: x(50 + shift), y: y(40)))
                path.addLine(to: CGPoint(x: x(64 + shift), y: y(51)))
                path.move(to: CGPoint(x: x(50 + shift), y: y(60)))
                path.addLine(to: CGPoint(x: x(38 + shift), y: y(82)))
                path.move(to: CGPoint(x: x(50 + shift), y: y(60)))
                path.addLine(to: CGPoint(x: x(62 + shift), y: y(82)))
                context.stroke(path, with: .color(tint), style: stroke)
            }

            switch kind {
            case .person:
                person(0, 1)
            case .group:
                person(-19, 0.74)
                person(0, 1)
                person(19, 0.74)
            case .shield:
                var shield = Path()
                shield.move(to: CGPoint(x: x(50), y: y(12)))
                shield.addLine(to: CGPoint(x: x(82), y: y(24)))
                shield.addLine(to: CGPoint(x: x(76), y: y(62)))
                shield.addCurve(to: CGPoint(x: x(50), y: y(92)), control1: CGPoint(x: x(72), y: y(78)), control2: CGPoint(x: x(59), y: y(88)))
                shield.addCurve(to: CGPoint(x: x(24), y: y(62)), control1: CGPoint(x: x(41), y: y(88)), control2: CGPoint(x: x(28), y: y(78)))
                shield.addLine(to: CGPoint(x: x(18), y: y(24)))
                shield.closeSubpath()
                context.stroke(shield, with: .color(tint), style: stroke)
            case .visibility:
                var vest = Path()
                vest.move(to: CGPoint(x: x(34), y: y(16)))
                vest.addLine(to: CGPoint(x: x(50), y: y(28)))
                vest.addLine(to: CGPoint(x: x(66), y: y(16)))
                vest.addLine(to: CGPoint(x: x(82), y: y(82)))
                vest.addLine(to: CGPoint(x: x(18), y: y(82)))
                vest.closeSubpath()
                context.stroke(vest, with: .color(tint), style: stroke)
                var band = Path()
                band.move(to: CGPoint(x: x(31), y: y(53)))
                band.addLine(to: CGPoint(x: x(69), y: y(53)))
                context.stroke(band, with: .color(tint), style: stroke)
            }
        }
    }
}

// MARK: - Store and modal screens

private struct StoreItemModel: Identifiable {
    let id: String
    let name: String
    let description: String
    let category: String
    let icon: MobilityIconKind
    let cost: Int
}

private struct StoreView: View {
    @Binding var musicEnabled: Bool
    let onBack: () -> Void
    @State private var selectedTab = "TODOS"
    @State private var coins = 1250
    @State private var ownedItems = Set<String>()

    private let items = [
        StoreItemModel(id: "patrulla", name: "Patrulla vial", description: "Promueve la seguridad en cada camino.", category: "PERSONAJES", icon: .person, cost: 350),
        StoreItemModel(id: "autobus", name: "Autobús escolar", description: "Transporte seguro para todos.", category: "VEHÍCULOS", icon: .group, cost: 800),
        StoreItemModel(id: "casco", name: "Casco seguro", description: "Protección que salva vidas.", category: "ACCESORIOS", icon: .shield, cost: 250),
        StoreItemModel(id: "chaleco", name: "Chaleco reflectante", description: "Visible de día, seguro de noche.", category: "ACCESORIOS", icon: .visibility, cost: 200)
    ]

    var body: some View {
        GeometryReader { geometry in
            AdoBackground()
            let horizontalPadding = min(max(geometry.size.width * 0.07, 24), 96)
            VStack(spacing: 0) {
                HStack {
                    Button(action: onBack) {
                        AndroidAssetImage(name: "AdoIconBack")
                            .frame(width: 32, height: 32)
                            .frame(width: 56, height: 56)
                            .background(.adoPurpleDeep.opacity(0.72))
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(.adoWhite.opacity(0.70), lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    Spacer()
                    Text("TIENDA")
                        .font(.android(size: 32, weight: .black))
                        .foregroundColor(.adoWhite)
                    Spacer()
                    HStack(spacing: 8) {
                        AndroidAssetImage(name: "AdoIconCoin")
                            .frame(width: 30, height: 30)
                        Text("\(coins)")
                            .font(.android(size: 18, weight: .black))
                            .foregroundColor(.adoInk)
                    }
                    .frame(width: 190, height: 48)
                    .background(.adoWhite)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(.adoPurpleLight.opacity(0.70), lineWidth: 1))
                }
                .frame(height: 64)
                .padding(.top, 18)

                HStack(spacing: 12) {
                    ForEach(["TODOS", "PERSONAJES", "VEHÍCULOS", "ACCESORIOS"], id: \.self) { tab in
                        Button { selectedTab = tab } label: {
                            VStack(spacing: 0) {
                                Text(tab)
                                    .font(.android(size: 13, weight: .black))
                                    .foregroundColor(selectedTab == tab ? .adoRed : .adoWhite)
                                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                                    .background(selectedTab == tab ? .adoWhite : .clear)
                                Rectangle()
                                    .fill(selectedTab == tab ? .adoRed : .adoWhite.opacity(0.30))
                                    .frame(height: 4)
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .frame(height: 56)
                .padding(.top, 12)

                let visibleItems = selectedTab == "TODOS" ? items : items.filter { $0.category == selectedTab }
                ScrollView(showsIndicators: false) {
                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 18), GridItem(.flexible(), spacing: 18)], spacing: 16) {
                        ForEach(visibleItems) { item in
                            StoreItemCard(item: item, owned: ownedItems.contains(item.id)) {
                                guard !ownedItems.contains(item.id), coins >= item.cost else { return }
                                coins -= item.cost
                                ownedItems.insert(item.id)
                            }
                        }
                    }
                    .padding(.bottom, 16)
                }
                .padding(.top, 14)
            }
            .padding(.horizontal, horizontalPadding)

            MusicButton(enabled: $musicEnabled)
                .frame(width: 84, height: 84)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                .padding(.trailing, 28)
                .padding(.bottom, 22)
        }
        .ignoresSafeArea()
    }
}

private struct StoreItemCard: View {
    let item: StoreItemModel
    let owned: Bool
    let onBuy: () -> Void

    var body: some View {
        HStack(spacing: 18) {
            AdoMobilityIcon(kind: item.icon, tint: .adoPurple)
                .frame(width: 138, height: 174)
                .background(.adoPurple.opacity(0.13))
                .clipShape(RoundedRectangle(cornerRadius: 8))
            VStack(alignment: .leading, spacing: 0) {
                Text(item.name)
                    .font(.android(size: 18, weight: .black))
                    .foregroundColor(.adoInk)
                    .lineLimit(1)
                Text(item.description)
                    .font(.android(size: 13, weight: .medium))
                    .foregroundColor(.adoInk.opacity(0.72))
                    .lineLimit(2)
                    .padding(.top, 5)
                HStack(spacing: 5) {
                    AndroidAssetImage(name: "AdoIconCoin")
                        .frame(width: 24, height: 24)
                    Text("\(item.cost)")
                        .font(.android(size: 16, weight: .bold))
                        .foregroundColor(.adoInk)
                }
                .padding(.top, 12)
                Button(action: onBuy) {
                    Text(owned ? "ADQUIRIDO" : "ADQUIRIR")
                        .font(.android(size: 12, weight: .black))
                        .foregroundColor(owned ? .adoInk : .adoWhite)
                        .frame(maxWidth: .infinity, minHeight: 38)
                        .background(owned ? .adoPurpleLight.opacity(0.40) : .adoRed)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(.adoWhite, lineWidth: 1))
                }
                .buttonStyle(.plain)
                .padding(.top, 10)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(16)
        .frame(maxWidth: .infinity, minHeight: 218)
        .background(.adoWhite)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(.adoPurpleLight.opacity(0.65), lineWidth: 1))
    }
}

private struct InfoOverlay: View {
    let onDismiss: () -> Void
    let actionEffects: HomeActionEffects
    let linkAction: FundacionAdoInfoLinkAction
    let motionProfile: MotionProfile

    @State private var externalLinkError: String?
    @State private var popupAlpha: Double
    @State private var popupScale: CGFloat
    @State private var isDismissing = false

    init(
        onDismiss: @escaping () -> Void,
        actionEffects: HomeActionEffects,
        linkAction: FundacionAdoInfoLinkAction,
        motionProfile: MotionProfile
    ) {
        self.onDismiss = onDismiss
        self.actionEffects = actionEffects
        self.linkAction = linkAction
        self.motionProfile = motionProfile
        let openingPlan = InfoPopupTransitionPolicy.plan(profile: motionProfile, direction: .open)
        _externalLinkError = State(initialValue: nil)
        _popupAlpha = State(initialValue: openingPlan.start.alpha)
        _popupScale = State(initialValue: openingPlan.start.scale)
    }

    private let routes = [
        ("DESARROLLO DE MUJERES", "Impulsamos grupos de mujeres organizadas para consolidar emprendimientos productivos.", "FundacionRouteWomen"),
        ("CUIDADO DEL MEDIO AMBIENTE", "Fomentamos estrategias de manejo sostenible de los recursos naturales.", "FundacionRouteEnvironment"),
        ("EDUCACIÓN VIAL Y PROTECCIÓN CIVIL", "Fortalecemos iniciativas de protección civil y promovemos opciones de movilidad.", "FundacionRouteRoadSafety"),
        ("VOLUNTARIADO CORPORATIVO", "Fortalecemos capacidades a través de los conocimientos de nuestros voluntarios.", "FundacionRouteVolunteering")
    ]

    var body: some View {
        GeometryReader { geometry in
            let layout = InfoPopupLayoutPolicy.metrics(for: geometry.size)
            let compact = layout.isCompact
            let maxPopupHeight = geometry.size.height * layout.heightFraction
            let popupContent = VStack(spacing: compact ? 10 : 18) {
                Text("Trabajamos por comunidades sostenibles en el Sur, Golfo y Sureste de México.")
                    .font(.android(size: compact ? 13 : 20, weight: .medium))
                    .foregroundColor(.adoInk)
                    .multilineTextAlignment(.center)
                HStack(spacing: compact ? 12 : 22) {
                    Rectangle().fill(.adoPurple).frame(height: 2)
                    Text("NUESTRAS RUTAS")
                        .font(.android(size: compact ? 17 : 25, weight: .black))
                        .foregroundColor(.adoPurple)
                        .lineLimit(1)
                    Rectangle().fill(.adoPurple).frame(height: 2)
                }
                LazyVGrid(columns: [GridItem(.flexible(), spacing: compact ? 12 : 20), GridItem(.flexible(), spacing: compact ? 12 : 20)], spacing: compact ? 10 : 18) {
                    ForEach(routes, id: \.0) { route in
                        InfoRouteCard(route: route, compact: compact)
                    }
                }
                Button(action: openCanonicalLink) {
                    Text("CONOCE MÁS")
                        .font(.android(size: compact ? 12 : 16, weight: .black))
                        .foregroundColor(.adoWhite)
                        .frame(width: compact ? 170 : 260, height: compact ? 40 : 58)
                        .background(.adoRed)
                        .clipShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("info.externalLink")

                if let externalLinkError {
                    Text(externalLinkError)
                        .font(.android(size: 11, weight: .medium))
                        .foregroundColor(.adoRed)
                        .multilineTextAlignment(.center)
                        .accessibilityIdentifier("info.link.fallback")
                }
            }
            .padding(.horizontal, compact ? 18 : 54)
            .padding(.top, compact ? 10 : 32)
            .padding(.bottom, compact ? 10 : 16)

            ZStack {
                Color.black.opacity(0.58)
                    .ignoresSafeArea()
                    .onTapGesture(perform: requestDismiss)
                VStack(spacing: 0) {
                    InfoModalHeader(
                        compact: compact,
                        onDismiss: { actionEffects.perform { requestDismiss() } }
                    )
                    ScrollView(showsIndicators: false) {
                        popupContent
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .background(.adoWhite)
                }
                .frame(width: geometry.size.width * layout.widthFraction, alignment: .top)
                .frame(maxHeight: maxPopupHeight, alignment: .top)
                .fixedSize(horizontal: false, vertical: true)
                .background(.adoWhite)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(.adoPurpleLight.opacity(0.70), lineWidth: 1))
                .contentShape(Rectangle())
                .onTapGesture { }
                .scaleEffect(popupScale)
                .opacity(popupAlpha)
            }
        }
        .ignoresSafeArea()
        .accessibilityAction(.escape) { requestDismiss() }
        .onAppear(perform: animateEntrance)
    }

    private func openCanonicalLink() {
        linkAction.perform { message in
            DispatchQueue.main.async {
                externalLinkError = message
            }
        }
    }

    private func animateEntrance() {
        let plan = InfoPopupTransitionPolicy.plan(profile: motionProfile, direction: .open)
        guard !plan.isImmediate else {
            popupAlpha = plan.end.alpha
            popupScale = plan.end.scale
            return
        }

        let duration = Double(plan.durationMilliseconds) / 1_000
        let overshootDuration = duration * Double(plan.overshootFraction)
        let overshootCurve = plan.overshootTimingCurve
        withAnimation(.timingCurve(
            overshootCurve.x1,
            overshootCurve.y1,
            overshootCurve.x2,
            overshootCurve.y2,
            duration: overshootDuration
        )) {
            popupAlpha = plan.end.alpha
            popupScale = plan.overshootScale
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + overshootDuration) {
            guard !isDismissing else { return }
            let settleCurve = plan.settleTimingCurve
            withAnimation(.timingCurve(
                settleCurve.x1,
                settleCurve.y1,
                settleCurve.x2,
                settleCurve.y2,
                duration: duration - overshootDuration
            )) {
                popupScale = plan.end.scale
            }
        }
    }

    private func requestDismiss() {
        guard !isDismissing else { return }
        isDismissing = true

        let plan = InfoPopupTransitionPolicy.plan(profile: motionProfile, direction: .close)
        guard !plan.isImmediate else {
            onDismiss()
            return
        }

        let duration = Double(plan.durationMilliseconds) / 1_000
        withAnimation(.linear(duration: duration)) {
            popupAlpha = plan.end.alpha
            popupScale = plan.end.scale
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + duration) {
            onDismiss()
        }
    }
}

private struct InfoModalHeader: View {
    let compact: Bool
    let onDismiss: () -> Void

    var body: some View {
        HStack(spacing: compact ? 8 : 10) {
            Image("FundacionAdoHorizontalHeader")
                .resizable()
                .scaledToFit()
                .frame(width: compact ? 204 : 277, height: compact ? 28 : 38)
                .accessibilityLabel("Fundación ADO")
            Spacer(minLength: 8)
            Text("La parte más humana de MOBILITY ADO®")
                .font(.android(size: compact ? 12 : 18, weight: .medium))
                .foregroundColor(.adoWhite)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity)
            Button(action: onDismiss) {
                Text("×")
                    .font(.android(size: compact ? 29 : 34, weight: .bold))
                    .foregroundColor(.adoWhite)
                    .frame(width: compact ? 36 : 44, height: compact ? 36 : 44)
                    .background(.adoPurpleDeep)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .keyboardShortcut(.cancelAction)
            .accessibilityLabel("Cerrar información")
            .accessibilityIdentifier("info.close")
        }
        .padding(.horizontal, compact ? 18 : 28)
        .frame(height: compact ? 68 : 114)
        .background(.adoPurple)
        .overlay(alignment: .bottom) { Rectangle().fill(.adoRed).frame(height: 5) }
    }
}

private struct InfoRouteCard: View {
    let route: (String, String, String)
    let compact: Bool

    var body: some View {
        HStack(spacing: compact ? 8 : 20) {
            Image(route.2)
                .resizable()
                .scaledToFit()
                .frame(width: compact ? 64 : 136, height: compact ? 64 : 136)
            VStack(alignment: .leading, spacing: compact ? 5 : 10) {
                Text(route.0)
                    .font(.android(size: compact ? 12 : 20, weight: .black))
                    .foregroundColor(.adoPurple)
                    .lineLimit(compact ? 2 : 3)
                Text(route.1)
                    .font(.android(size: compact ? 10.5 : 17, weight: .medium))
                    .foregroundColor(.adoInk)
                    .lineLimit(compact ? 3 : 4)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, compact ? 10 : 22)
        .frame(maxWidth: .infinity, minHeight: compact ? 84 : 190)
        .background(Color(red: 0.965, green: 0.957, blue: 0.965))
    }
}

private struct LoginOverlay: View {
    let onDismiss: () -> Void
    @State private var username = ""
    @State private var password = ""
    @State private var message = ""

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                Color.black.opacity(0.58)
                    .ignoresSafeArea()
                    .onTapGesture(perform: onDismiss)
                VStack(spacing: 0) {
                    ModalHeader(title: "GUARDA TU PROGRESO", subtitle: "GUARDA Y RECUPERA TU PROGRESO", onDismiss: onDismiss)
                    VStack(spacing: 0) {
                        OutlinedField(label: "Usuario", text: $username, secure: false)
                        OutlinedField(label: "Contraseña", text: $password, secure: true).padding(.top, 12)
                        Button {
                            message = "El guardado de progreso estará disponible próximamente."
                        } label: {
                            Text("GUARDAR")
                                .font(.android(size: 14, weight: .black))
                                .foregroundColor(.adoWhite)
                                .frame(maxWidth: .infinity, minHeight: 48)
                                .background(.adoRed)
                                .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                        .padding(.top, 18)
                        Button("RECUPERAR PROGRESO") {
                            message = "La recuperación de progreso estará disponible próximamente."
                        }
                        .font(.android(size: 14, weight: .black))
                        .foregroundColor(.adoPurple)
                        .padding(.top, 16)
                        if !message.isEmpty {
                            Text(message)
                                .font(.android(size: 12, weight: .medium))
                                .foregroundColor(.adoPurpleDeep)
                                .multilineTextAlignment(.center)
                                .padding(.top, 12)
                        }
                    }
                    .padding(.horizontal, 48)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .frame(width: geometry.size.width * 0.48, height: geometry.size.height * 0.72)
                .background(.adoWhite)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(.adoPurpleLight.opacity(0.70), lineWidth: 1))
                .contentShape(Rectangle())
                .onTapGesture { }
            }
        }
        .ignoresSafeArea()
    }
}

private struct ModalHeader: View {
    let title: String
    let subtitle: String
    let onDismiss: () -> Void

    var body: some View {
        ZStack {
            Color.adoPurple
            VStack(spacing: 2) {
                Text(title)
                    .font(.android(size: 24, weight: .black))
                    .foregroundColor(.adoWhite)
                Text(subtitle)
                    .font(.android(size: 14, weight: .bold))
                    .foregroundColor(.adoWhite)
            }
            Button(action: onDismiss) {
                Text("×")
                    .font(.android(size: 25, weight: .bold))
                    .foregroundColor(.adoWhite)
                    .frame(width: 38, height: 38)
                    .background(.adoPurpleDeep)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            .padding(14)
        }
        .frame(height: 94)
    }
}

private struct OutlinedField: View {
    let label: String
    @Binding var text: String
    let secure: Bool

    var body: some View {
        ZStack(alignment: .topLeading) {
            RoundedRectangle(cornerRadius: 5).stroke(.adoPurpleLight.opacity(0.85), lineWidth: 1)
            Group {
                if secure {
                    SecureField("", text: $text)
                } else {
                    TextField("", text: $text)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                }
            }
            .font(.android(size: 16))
            .foregroundColor(.adoInk)
            .padding(.horizontal, 12)
            .padding(.top, 12)
            Text(label)
                .font(.android(size: 12, weight: .medium))
                .foregroundColor(.adoPurple)
                .padding(.horizontal, 4)
                .background(.adoWhite)
                .padding(.leading, 10)
                .offset(y: -8)
        }
        .frame(height: 58)
    }
}

private struct InfoSheet: View {
    var body: some View {
        InfoOverlay(
            onDismiss: {},
            actionEffects: HomeActionEffects(signalConfirmationSFX: {}),
            linkAction: FundacionAdoInfoLinkAction(dependencies: .test),
            motionProfile: .off
        )
    }
}

private struct LoginSheet: View {
    @Environment(\.presentationMode) private var presentationMode
    var body: some View { LoginOverlay { presentationMode.wrappedValue.dismiss() } }
}

#Preview {
    ContentView()
}
