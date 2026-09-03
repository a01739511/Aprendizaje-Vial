//
//  ContentView.swift
//  Aprendizaje Vial
//
//  Native SwiftUI counterpart of the current Android experience.
//  The platform implementations intentionally stay independent: Android
//  remains under android/ and this file is only part of ios/.
//

import SwiftUI

// MARK: - App shell

private enum AppScreen {
    case intro
    case home
    case individual
    case multiplayerSetup
    case miniGames
    case podium
    case store
}

private struct MiniGame: Identifiable, Hashable {
    let id: String
    let title: String
    let color: Color
}

private let miniGames = [
    MiniGame(id: "pulso-rapido", title: "Pulso rápido", color: Color(red: 0.09, green: 0.66, blue: 0.81)),
    MiniGame(id: "memoria-expres", title: "Memoria exprés", color: Color(red: 0.48, green: 0.27, blue: 0.65)),
    MiniGame(id: "reto-ritmo", title: "Reto de ritmo", color: Color(red: 1.00, green: 0.75, blue: 0.09)),
    MiniGame(id: "carrera-relampago", title: "Carrera relámpago", color: Color(red: 0.91, green: 0.18, blue: 0.27)),
    MiniGame(id: "punto-exacto", title: "Punto exacto", color: Color(red: 0.46, green: 0.78, blue: 0.21)),
    MiniGame(id: "orden-sorpresa", title: "Orden sorpresa", color: Color(red: 1.00, green: 0.53, blue: 0.09)),
    MiniGame(id: "sincronia", title: "Sincronía", color: Color(red: 0.11, green: 0.71, blue: 0.74)),
    MiniGame(id: "adivina-primero", title: "Adivina primero", color: Color(red: 0.51, green: 0.29, blue: 0.68))
]

struct ContentView: View {
    @State private var screen: AppScreen = .intro
    @State private var musicEnabled = true
    @State private var players = 2
    @State private var teams = false
    @State private var rounds = 3
    @State private var selectedMiniGameIDs: [String] = []
    @State private var showInfo = false
    @State private var showLogin = false

    var body: some View {
        ZStack {
            switch screen {
            case .intro:
                AdoIntroView {
                    // The Android intro hands the frame to Home atomically;
                    // avoid retaining both full-screen layers during a fade.
                    screen = .home
                }
            case .home:
                HomeScreen(
                    musicEnabled: $musicEnabled,
                    onIndividual: { open(.individual) },
                    onMultiplayer: {
                        players = 2
                        teams = false
                        rounds = 3
                        selectedMiniGameIDs = []
                        open(.multiplayerSetup)
                    },
                    onStore: { open(.store) },
                    onInfo: { showInfo = true },
                    onLogin: { showLogin = true }
                )
            case .individual:
                IndividualMapView(onBack: { open(.home) })
            case .multiplayerSetup:
                MultiplayerSetupView(
                    players: $players,
                    teams: $teams,
                    rounds: $rounds,
                    musicEnabled: $musicEnabled,
                    onBack: { open(.home) },
                    onNext: { open(.miniGames) }
                )
            case .miniGames:
                MiniGamesView(
                    players: players,
                    teams: teams,
                    rounds: rounds,
                    musicEnabled: $musicEnabled,
                    selectedIDs: $selectedMiniGameIDs,
                    onBack: { open(.multiplayerSetup) },
                    onPlay: { open(.podium) }
                )
            case .podium:
                PodiumView(players: players, teams: teams, rounds: rounds, onHome: { open(.home) })
            case .store:
                StoreView(musicEnabled: $musicEnabled, onBack: { open(.home) })
            }
        }
        .preferredColorScheme(.dark)
        .overlay {
            if showInfo {
                InfoOverlay { showInfo = false }
            }
            if showLogin {
                LoginOverlay { showLogin = false }
            }
        }
    }

    private func open(_ destination: AppScreen) {
        withAnimation(.easeInOut(duration: 0.25)) { screen = destination }
    }
}

// MARK: - Design tokens

private extension Color {
    static let adoPurple = Color(red: 0.38, green: 0.10, blue: 0.40)
    static let adoPurpleDeep = Color(red: 0.16, green: 0.08, blue: 0.19)
    static let adoHomeBackground = Color(red: 0.37, green: 0.13, blue: 0.40)
    static let adoPurpleLight = Color(red: 0.61, green: 0.35, blue: 0.63)
    static let adoRed = Color(red: 0.86, green: 0.10, blue: 0.11)
    static let adoRedLight = Color(red: 0.94, green: 0.32, blue: 0.33)
    static let adoGold = Color(red: 1.00, green: 0.77, blue: 0.24)
    static let adoInk = Color(red: 0.20, green: 0.09, blue: 0.22)
    static let adoWhite = Color(red: 1.00, green: 0.98, blue: 0.99)
    static let setupGreen = Color(red: 0.12, green: 0.43, blue: 0.17)
}

// Explicit ShapeStyle members keep custom brand colors usable with SwiftUI's
// concise modifier syntax on the Swift 5 language mode used by this target.
private extension ShapeStyle where Self == Color {
    static var adoPurple: Color { Color.adoPurple }
    static var adoPurpleDeep: Color { Color.adoPurpleDeep }
    static var adoHomeBackground: Color { Color.adoHomeBackground }
    static var adoPurpleLight: Color { Color.adoPurpleLight }
    static var adoRed: Color { Color.adoRed }
    static var adoRedLight: Color { Color.adoRedLight }
    static var adoGold: Color { Color.adoGold }
    static var adoInk: Color { Color.adoInk }
    static var adoWhite: Color { Color.adoWhite }
    static var setupGreen: Color { Color.setupGreen }
}

private struct AndroidAssetImage: View {
    let name: String

    var body: some View {
        Image(name)
            .resizable()
            .scaledToFit()
    }
}

private struct AdoLogoLockup: View {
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
    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30.0)) { timeline in
            GeometryReader { geometry in
                let tile: CGFloat = 92
                let period = tile * 4
                let elapsed = timeline.date.timeIntervalSinceReferenceDate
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
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }

    private static let patternAssets = ["AdoChallenge", "AdoFocus", "AdoAction", "AdoResults"]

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

private struct CornerQuarters: View {
    @State private var topStartExitProgress: CGFloat = 0
    @State private var topEndExitProgress: CGFloat = 0
    @State private var bottomEndExitProgress: CGFloat = 0
    @State private var bottomStartExitProgress: CGFloat = 0
    @State private var animationTask: Task<Void, Never>?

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
        .onAppear { startExitAnimation() }
        .onDisappear { animationTask?.cancel() }
    }

    private func startExitAnimation() {
        animationTask?.cancel()
        topStartExitProgress = 0
        topEndExitProgress = 0
        bottomEndExitProgress = 0
        bottomStartExitProgress = 0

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
        AndroidAssetImage(name: assetName)
            .frame(width: size, height: size)
            .scaleEffect(x: mirrorX ? -1 : 1, y: mirrorY ? -1 : 1)
            .offset(
                x: size * 1.20 * exitProgress * exitDirectionX,
                y: size * 1.20 * exitProgress * exitDirectionY
            )
    }
}

// MARK: - Intro

private struct AdoIntroView: View {
    let onFinished: () -> Void
    @State private var revealed = false

    var body: some View {
        ZStack {
            Color.white.ignoresSafeArea()
            Image("IntroArtwork")
                .resizable()
                .scaledToFit()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .scaleEffect(revealed ? 1 : 0.72)
                .opacity(revealed ? 1 : 0)
                .animation(.easeOut(duration: 0.75), value: revealed)
        }
        .onAppear {
            revealed = true
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.75) {
                onFinished()
            }
        }
    }
}

private struct IntroTriangle: View {
    let color: Color
    let rotation: Double
    let offset: CGFloat

    var body: some View {
        TriangleShape()
            .fill(color.opacity(0.88))
            .frame(width: 150, height: 125)
            .rotationEffect(.degrees(rotation))
            .offset(x: offset, y: offset * 0.35)
            .animation(.easeInOut(duration: 0.95), value: offset)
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

// MARK: - Home

private struct HomeScreen: View {
    @Binding var musicEnabled: Bool
    let onIndividual: () -> Void
    let onMultiplayer: () -> Void
    let onStore: () -> Void
    let onInfo: () -> Void
    let onLogin: () -> Void

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                AdoBackground()
                CornerQuarters()

                if geometry.size.width > geometry.size.height * 1.10 {
                    landscapeHome(for: geometry.size)
                } else {
                    portraitHome
                }
            }
        }
        .ignoresSafeArea()
    }

    private func landscapeHome(for size: CGSize) -> some View {
        let logoWidth = min(max(min(size.width * 0.90, size.height * 1.40), 340), 720)
        let cardHeight = size.height * 0.22
        let logoLabelSize = min(max(size.height * 0.028, 18), 24)
        let modeIconSize = min(max(size.height * 0.065, 52), 64)
        let utilityButtonSize = min(max(min(size.height * 0.16, size.width * 0.11), 76), 112)

        return ZStack {
            VStack(spacing: size.height * 0.006) {
                AdoLogoLockup(width: logoWidth)
                HStack(spacing: 18) {
                    ModeCard(title: "INDIVIDUAL", iconAsset: "IconPerson", backgroundAsset: "BgSingle", color: .adoRed, iconSize: modeIconSize, labelSize: logoLabelSize, onTap: onIndividual)
                    ModeCard(title: "MULTIJUGADOR", iconAsset: "IconGroup", backgroundAsset: "BgGroup", color: .adoPurple, iconSize: modeIconSize, labelSize: logoLabelSize, onTap: onMultiplayer)
                }
                .frame(width: size.width * 0.60, height: cardHeight)
            }

            HStack(spacing: 18) {
                UtilityTile(title: "INFO", assetName: "AdoIconInfo", showLabel: false, showBorder: false, onTap: onInfo)
                    .frame(width: utilityButtonSize, height: utilityButtonSize * 0.82)
                UtilityTile(title: "MÚSICA", assetName: musicEnabled ? "AdoIconMusicOn" : "AdoIconMusicOff", showLabel: false, showBorder: false) {
                    musicEnabled.toggle()
                }
                .frame(width: utilityButtonSize, height: utilityButtonSize * 0.82)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .padding(.bottom, size.height * 0.025)
        }
    }

    private var portraitHome: some View {
        ScrollView(showsIndicators: false) {
            VStack(spacing: 22) {
                AdoLogoLockup(compact: true)
                    .padding(.top, 38)
                ModeCard(title: "INDIVIDUAL", iconAsset: "IconPerson", backgroundAsset: "BgSingle", color: .adoRed, onTap: onIndividual)
                    .frame(maxWidth: 340)
                    .frame(height: 150)
                ModeCard(title: "MULTIJUGADOR", iconAsset: "IconGroup", backgroundAsset: "BgGroup", color: .adoPurple, onTap: onMultiplayer)
                    .frame(maxWidth: 340)
                    .frame(height: 150)
                HStack(spacing: 14) {
                    UtilityTile(title: "INFO", assetName: "AdoIconInfo", showLabel: false, showBorder: false, onTap: onInfo)
                    UtilityTile(title: "MÚSICA", assetName: musicEnabled ? "AdoIconMusicOn" : "AdoIconMusicOff", showLabel: false, showBorder: false) {
                        musicEnabled.toggle()
                    }
                }
                .padding(.bottom, 28)
            }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 22)
        }
    }
}

private struct ModeCard: View {
    let title: String
    let iconAsset: String
    let backgroundAsset: String
    let color: Color
    var iconSize: CGFloat = 72
    var labelSize: CGFloat = 19
    let onTap: () -> Void

    var body: some View {
        Button { onTap() } label: {
            GeometryReader { geometry in
                VStack(spacing: 0) {
                    ZStack {
                        color
                        AndroidAssetImage(name: backgroundAsset)
                            .scaledToFill()
                            .clipped()
                            .opacity(0.22)
                        AndroidAssetImage(name: iconAsset)
                            .frame(width: iconSize, height: iconSize)
                    }
                    .frame(maxWidth: .infinity)
                    .frame(height: geometry.size.height * 0.55)
                    Text(title)
                        .font(.system(size: labelSize, weight: .black, design: .rounded))
                        .foregroundColor(.adoInk)
                        .frame(maxWidth: .infinity)
                        .frame(height: geometry.size.height * 0.45)
                        .background(.adoWhite)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: 20))
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(.adoWhite, lineWidth: 2))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title.capitalized)
    }
}

private struct UtilityTile: View {
    let title: String
    let assetName: String
    var showLabel = true
    var showBorder = true
    let onTap: () -> Void

    var body: some View {
        Button { onTap() } label: {
            VStack(spacing: 4) {
                AndroidAssetImage(name: assetName)
                    .frame(width: 42, height: 42)
                if showLabel {
                    Text(title)
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                }
            }
            .foregroundColor(.adoWhite)
            .frame(maxWidth: .infinity, minHeight: showLabel ? 84 : 66)
            .padding(.horizontal, 6)
            .background(Color.clear)
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(.adoWhite.opacity(showBorder ? 0.95 : 0), lineWidth: 2))
        }
        .buttonStyle(.plain)
    }
}

private struct ScreenHeader: View {
    let title: String
    let onBack: () -> Void

    var body: some View {
        HStack {
            Button(action: onBack) {
                AndroidAssetImage(name: "AdoIconBack")
                    .frame(width: 34, height: 34)
                    .frame(width: 52, height: 52)
                    .background(.adoPurpleDeep.opacity(0.78))
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(.adoWhite.opacity(0.72), lineWidth: 1))
            }
            .buttonStyle(.plain)
            Spacer()
            Text(title)
                .font(.system(size: 27, weight: .black, design: .rounded))
                .foregroundColor(.adoWhite)
                .multilineTextAlignment(.center)
            Spacer()
            Color.clear.frame(width: 52, height: 52)
        }
    }
}

private struct MusicButton: View {
    @Binding var enabled: Bool

    var body: some View {
        Button { enabled.toggle() } label: {
            AndroidAssetImage(name: enabled ? "AdoIconMusicOn" : "AdoIconMusicOff")
                .frame(width: 38, height: 38)
                .frame(width: 72, height: 62)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(enabled ? "Desactivar música" : "Activar música")
    }
}

// MARK: - Multiplayer setup and minigames

private struct MultiplayerSetupView: View {
    @Binding var players: Int
    @Binding var teams: Bool
    @Binding var rounds: Int
    @Binding var musicEnabled: Bool
    let onBack: () -> Void
    let onNext: () -> Void

    var body: some View {
        GeometryReader { geometry in
            let compact = geometry.size.width < 760 || geometry.size.height < 600
            let spacing: CGFloat = compact ? 10 : 36
            let rowWidth = geometry.size.width * (compact ? 0.90 : 0.89)
            let cardWidth = compact
                ? (rowWidth - spacing * 2) / 3
                : min(geometry.size.width * 0.27, 500)
            let cardHeight = compact
                ? min(max(geometry.size.height * 0.43, 154), 190)
                : min(max(geometry.size.height * 0.48, 390), 540)

            ZStack {
                AdoBackground()

                ScreenHeader(title: "CONFIGURA TU PARTIDA", onBack: onBack)
                    .padding(.horizontal, compact ? 14 : 42)
                    .padding(.top, compact ? 8 : 18)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)

                HStack(spacing: spacing) {
                    setupCard(title: "JUGADORES", subtitle: "¿Cuántos van a jugar?", iconAsset: "SetupIconPlayers", color: .adoRed, patternAsset: "SetupPatternPlayers", patternTint: .adoRed, compact: compact) {
                        SegmentedChoice(options: [2, 3, 4], selection: $players, compact: compact)
                    }
                    .frame(width: cardWidth)
                    setupCard(title: "EQUIPOS", subtitle: "¿Se juega por equipos?", iconAsset: "SetupIconTeams", color: .adoPurpleDeep, patternAsset: "SetupPatternTeams", patternTint: .adoPurple, compact: compact) {
                        TeamChoice(selection: $teams, compact: compact)
                    }
                    .frame(width: cardWidth)
                    setupCard(title: "RONDAS", subtitle: "¿Cuántas rondas?", iconAsset: "SetupIconRounds", color: .setupGreen, patternAsset: "SetupPatternRounds", patternTint: .adoWhite, patternAlpha: 0.14, compact: compact) {
                        RoundsChoice(selection: $rounds, compact: compact)
                    }
                    .frame(width: cardWidth)
                }
                .frame(width: rowWidth, height: cardHeight)
                .position(x: geometry.size.width / 2 - (compact ? 24 : 0), y: geometry.size.height * (compact ? 0.50 : 0.48))

                Button(action: onNext) {
                    HStack(spacing: compact ? 10 : 18) {
                        Text("SIGUIENTE")
                            .font(.system(size: compact ? 14 : 24, weight: .black, design: .rounded))
                        AndroidAssetImage(name: "SetupIconNext")
                            .frame(width: compact ? 32 : 44, height: compact ? 28 : 38)
                    }
                    .foregroundColor(.adoWhite)
                    .frame(width: compact ? min(geometry.size.width * 0.38, 330) : geometry.size.width * 0.28, height: compact ? 56 : 82)
                    .background(.adoRed)
                    .clipShape(RoundedRectangle(cornerRadius: 22))
                    .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoWhite, lineWidth: 2))
                }
                .buttonStyle(.plain)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                .offset(x: compact ? -24 : 0)
                .padding(.bottom, compact ? 20 : 54)

                MusicButton(enabled: $musicEnabled)
                    .scaleEffect(compact ? 0.72 : 1)
                    .frame(width: compact ? 60 : 84, height: compact ? 60 : 84)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                    .padding(.trailing, compact ? 10 : 28)
                    .padding(.bottom, compact ? 12 : 22)
            }
        }
        .ignoresSafeArea()
    }

    @ViewBuilder
    private func setupCard<Content: View>(title: String, subtitle: String, iconAsset: String, color: Color, patternAsset: String, patternTint: Color, patternAlpha: Double = 0.34, compact: Bool = false, @ViewBuilder content: @escaping () -> Content) -> some View {
        GeometryReader { geometry in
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
                        .frame(
                            width: compact ? (iconAsset == "SetupIconRounds" ? 68 : 86) : (iconAsset == "SetupIconRounds" ? 132 : 150),
                            height: compact ? (iconAsset == "SetupIconRounds" ? 80 : 62) : (iconAsset == "SetupIconRounds" ? 130 : 82)
                        )
                }
                .frame(maxWidth: .infinity)
                .frame(height: geometry.size.height * (compact ? 0.42 : 0.46))
                VStack(spacing: compact ? 2 : 8) {
                    Text(title)
                        .font(.system(size: compact ? 13 : 24, weight: .black, design: .rounded))
                        .foregroundColor(.adoInk)
                        .lineLimit(1)
                    Text(subtitle)
                        .font(.system(size: compact ? 9 : 17, weight: .medium, design: .rounded))
                        .foregroundColor(.adoInk)
                        .lineLimit(1)
                    Spacer(minLength: compact ? 4 : 20)
                    content()
                }
                .padding(.horizontal, compact ? 8 : 24)
                .padding(.vertical, compact ? 8 : 24)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                .background(.adoWhite)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(.adoWhite, lineWidth: 2))
    }
}

private struct SegmentedChoice<Value: Hashable>: View {
    let options: [Value]
    @Binding var selection: Value
    var compact = false

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                Button {
                    selection = option
                } label: {
                    Text(String(describing: option))
                        .font(.system(size: compact ? 14 : 25, weight: .black, design: .rounded))
                        .foregroundColor(selection == option ? .adoWhite : .adoInk)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(selection == option ? .adoRed : .adoWhite)
                        .clipShape(RoundedRectangle(cornerRadius: compact ? 10 : 16))
                        .overlay(RoundedRectangle(cornerRadius: compact ? 10 : 16).stroke(selection == option ? .adoWhite : .clear, lineWidth: compact ? 1 : 2))
                }
                .buttonStyle(.plain)
                if index < options.count - 1 {
                    Rectangle().fill(.adoInk).frame(width: compact ? 1 : 2, height: compact ? 22 : 44)
                }
            }
        }
        .padding(compact ? 2 : 2)
        .frame(height: compact ? 38 : 70)
        .background(.adoWhite)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: compact ? 11 : 20).stroke(.adoInk, lineWidth: compact ? 1 : 2))
    }
}

private struct RoundsChoice: View {
    @Binding var selection: Int
    let compact: Bool
    private let values = [1, 3, 5]

    var body: some View {
        GeometryReader { geometry in
            let trackInset: CGFloat = compact ? 8 : 4
            let trackWidth = max(1, geometry.size.width - trackInset * 2)
            let index = values.firstIndex(of: selection) ?? 0
            let progress = CGFloat(index) / CGFloat(values.count - 1)
            let thumbX = trackInset + trackWidth * progress
            let trackHeight: CGFloat = 8
            let thumbSize: CGFloat = compact ? 40 : 52
            ZStack(alignment: .leading) {
                Capsule()
                    .fill(Color(red: 0.72, green: 0.72, blue: 0.72))
                    .frame(width: trackWidth, height: trackHeight)
                    .offset(x: trackInset)
                Capsule()
                    .fill(Color.setupGreen)
                    .frame(width: max(trackHeight, thumbX), height: trackHeight)
                    .offset(x: trackInset - trackHeight / 2)
                Circle()
                    .fill(Color.setupGreen)
                    .frame(width: thumbSize, height: thumbSize)
                    .overlay {
                        Text("\(selection)")
                            .font(.system(size: compact ? 17 : 22, weight: .black, design: .rounded))
                            .foregroundColor(.adoWhite)
                    }
                    .position(x: thumbX, y: geometry.size.height / 2)
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        updateSelection(locationX: value.location.x, width: geometry.size.width, inset: trackInset)
                    }
            )
        }
        .frame(height: compact ? 44 : 58)
    }

    private func updateSelection(locationX: CGFloat, width: CGFloat, inset: CGFloat) {
        let usableWidth = max(1, width - inset * 2)
        let fraction = min(max((locationX - inset) / usableWidth, 0), 1)
        let index = min(max(Int((fraction * CGFloat(values.count - 1)).rounded()), 0), values.count - 1)
        selection = values[index]
    }
}

private struct TeamChoice: View {
    @Binding var selection: Bool
    var compact = false

    var body: some View {
        GeometryReader { geometry in
            let controlHeight: CGFloat = compact ? 38 : 70
            let pointerHeight: CGFloat = compact ? 9 : 18
            ZStack(alignment: .topLeading) {
                HStack(spacing: 0) {
                    teamButton("NO", selected: !selection) { selection = false }
                    Rectangle().fill(.adoInk).frame(width: compact ? 1 : 2, height: compact ? 22 : 44)
                    teamButton("SÍ", selected: selection) { selection = true }
                }
                .padding(2)
                .frame(width: geometry.size.width, height: controlHeight)
                .background(.adoWhite)
                .clipShape(RoundedRectangle(cornerRadius: compact ? 11 : 20))
                .overlay(RoundedRectangle(cornerRadius: compact ? 11 : 20).stroke(.adoInk, lineWidth: compact ? 1 : 2))

                TeamSelectionPointer(
                    x: selection ? geometry.size.width * 0.75 : geometry.size.width * 0.25,
                    y: controlHeight + pointerHeight / 2 - 3,
                    width: compact ? 16 : 30,
                    height: pointerHeight
                )
            }
        }
        .frame(height: compact ? 47 : 86)
    }

    private func teamButton(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: compact ? 14 : 25, weight: .black, design: .rounded))
                .foregroundColor(selected ? .adoWhite : .adoInk)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(selected ? .adoPurple : .adoWhite)
                .clipShape(RoundedRectangle(cornerRadius: compact ? 10 : 16))
                .overlay(RoundedRectangle(cornerRadius: compact ? 10 : 16).stroke(selected ? .adoWhite : .clear, lineWidth: compact ? 1 : 2))
        }
        .buttonStyle(.plain)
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

private struct MiniGamesView: View {
    let players: Int
    let teams: Bool
    let rounds: Int
    @Binding var musicEnabled: Bool
    @Binding var selectedIDs: [String]
    let onBack: () -> Void
    let onPlay: () -> Void

    private var selectionLimit: Int { min(max(rounds, 1), miniGames.count) }
    @State private var showRandom = false

    var body: some View {
        GeometryReader { geometry in
            let compact = geometry.size.width < 760 || geometry.size.height < 600
            ZStack {
                AdoBackground()

                if compact {
                    VStack(spacing: 6) {
                        ScreenHeader(title: "MINIJUEGOS", onBack: onBack)
                            .padding(.horizontal, 12)
                            .padding(.top, 8)
                        MiniGameGridPanel(
                            selectedIDs: selectedIDs,
                            onToggle: toggle,
                            games: miniGames,
                            compact: true
                        )
                        .frame(width: geometry.size.width * 0.90, height: geometry.size.height * 0.54)
                        .offset(x: -24)
                        HStack(spacing: 6) {
                            settingsBar(compact: true)
                            randomButton(compact: true)
                            playButton(compact: true)
                        }
                        .frame(width: geometry.size.width * 0.90, height: 46)
                        .offset(x: -24)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                } else {
                    VStack(spacing: 0) {
                        ScreenHeader(title: "MINIJUEGOS", onBack: onBack)
                            .padding(.horizontal, 24)
                            .padding(.top, 18)
                        Spacer(minLength: 10)
                        MiniGameGridPanel(
                            selectedIDs: selectedIDs,
                            onToggle: toggle,
                            games: miniGames
                        )
                        .frame(width: geometry.size.width * 0.82, height: geometry.size.height * 0.64)
                        Spacer(minLength: 10)
                    }

                    HStack(spacing: 10) {
                        settingsBar(compact: false)
                        randomButton(compact: false)
                        playButton(compact: false)
                    }
                    .frame(width: geometry.size.width * 0.82)
                    .padding(.horizontal, 24)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                    .padding(.bottom, 42)
                }

                MusicButton(enabled: $musicEnabled)
                    .scaleEffect(compact ? 0.72 : 1)
                    .frame(width: compact ? 58 : 84, height: compact ? 58 : 84)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                    .padding(.trailing, compact ? 8 : 28)
                    .padding(.bottom, compact ? 8 : 22)

                if showRandom {
                    MiniGameRandomView(
                        games: miniGames,
                        rounds: selectionLimit,
                        onComplete: { ids in
                            onPlay()
                            selectedIDs = ids
                        }
                    )
                    .transition(.opacity)
                }
            }
        }
        .ignoresSafeArea()
    }

    private func settingsBar(compact: Bool) -> some View {
        HStack(spacing: 0) {
            settingLabel("\(players) JUGADORES", compact: compact)
            settingLabel("\(rounds) RONDAS", compact: compact)
            settingLabel(teams ? "POR EQUIPOS" : "SIN EQUIPOS", compact: compact)
        }
        .frame(maxWidth: .infinity, minHeight: compact ? 44 : 58)
        .background(.adoPurpleDeep.opacity(0.82))
        .clipShape(RoundedRectangle(cornerRadius: 22))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoWhite.opacity(0.72), lineWidth: 1))
    }

    private func randomButton(compact: Bool) -> some View {
        Button {
            showRandom = true
        } label: {
            Text("AL AZAR")
                .font(.system(size: compact ? 10 : 15, weight: .black, design: .rounded))
                .foregroundColor(.adoRedLight)
                .frame(width: compact ? 84 : 112, height: compact ? 44 : 58)
                .background(.adoPurpleDeep.opacity(0.86))
                .clipShape(RoundedRectangle(cornerRadius: 22))
                .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoWhite.opacity(0.7), lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func playButton(compact: Bool) -> some View {
        Button(action: onPlay) {
            Text("JUGAR")
                .font(.system(size: compact ? 10 : 15, weight: .black, design: .rounded))
                .foregroundColor(.adoWhite)
                .frame(width: compact ? 84 : 112, height: compact ? 44 : 58)
                .background(selectedIDs.count == selectionLimit ? .adoRed : .adoPurpleDeep.opacity(0.45))
                .clipShape(RoundedRectangle(cornerRadius: 22))
                .overlay(RoundedRectangle(cornerRadius: 22).stroke(.adoWhite.opacity(0.72), lineWidth: 1))
        }
        .buttonStyle(.plain)
        .disabled(selectedIDs.count != selectionLimit)
    }

    private func settingLabel(_ text: String, compact: Bool) -> some View {
        Text(text)
            .font(.system(size: compact ? 9 : 13, weight: .black, design: .rounded))
            .foregroundColor(.adoWhite)
            .lineLimit(1)
            .minimumScaleFactor(0.65)
            .frame(maxWidth: .infinity, minHeight: compact ? 40 : 50)
            .overlay(alignment: .trailing) { Rectangle().fill(.adoWhite.opacity(0.7)).frame(width: 1, height: compact ? 22 : 28) }
    }

    private func toggle(_ game: MiniGame) {
        if let index = selectedIDs.firstIndex(of: game.id) {
            selectedIDs.remove(at: index)
        } else if selectedIDs.count < selectionLimit {
            selectedIDs.append(game.id)
        } else {
            selectedIDs.removeFirst()
            selectedIDs.append(game.id)
        }
    }
}

private struct MiniGameGridPanel: View {
    let selectedIDs: [String]
    let onToggle: (MiniGame) -> Void
    let games: [MiniGame]
    var compact = false

    var body: some View {
        VStack(spacing: compact ? 8 : 16) {
            ForEach(0..<2, id: \.self) { row in
                HStack(spacing: compact ? 10 : 16) {
                    ForEach(Array(games[(row * 4)..<min(row * 4 + 4, games.count)])) { game in
                        let order = selectedIDs.firstIndex(of: game.id).map { $0 + 1 }
                        MiniGameCard(game: game, selectedOrder: order, compact: compact) { onToggle(game) }
                            .frame(maxWidth: .infinity)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .padding(.horizontal, compact ? 18 : 66)
        .padding(.vertical, compact ? 10 : 34)
        .background(.adoPurpleDeep.opacity(0.76))
        .clipShape(RoundedRectangle(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(.adoWhite.opacity(0.72), lineWidth: 1))
    }
}

private struct MiniGameRandomView: View {
    let games: [MiniGame]
    let rounds: Int
    let onComplete: ([String]) -> Void
    @State private var indexes: [Int]
    @State private var isSpinning = true

    init(games: [MiniGame], rounds: Int, onComplete: @escaping ([String]) -> Void) {
        self.games = games
        self.rounds = rounds
        self.onComplete = onComplete
        _indexes = State(initialValue: Array(0..<max(rounds, 1)).map { $0 % max(games.count, 1) })
    }

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                AdoBackground()
                let count = max(rounds, 1)
                let square = min(geometry.size.width * (count <= 3 ? 0.22 : 0.20), geometry.size.height * 0.47)
                let rows: [[Int]] = count <= 3
                    ? [indexes]
                    : stride(from: 0, to: indexes.count, by: 3).map { Array(indexes[$0..<min($0 + 3, indexes.count)]) }
                VStack(spacing: 16) {
                    ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                        HStack(spacing: 16) {
                            ForEach(row, id: \.self) { index in
                                let game = games[index % games.count]
                                Text(game.title)
                                    .font(.system(size: 19, weight: .black, design: .rounded))
                                    .foregroundColor(.adoWhite)
                                    .multilineTextAlignment(.center)
                                    .frame(width: square, height: square)
                                    .background(game.color)
                                    .clipShape(RoundedRectangle(cornerRadius: 18))
                                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(.adoWhite.opacity(isSpinning ? 0.72 : 1), lineWidth: isSpinning ? 2 : 3))
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
            }
        }
        .ignoresSafeArea()
        .task {
            guard !games.isEmpty else { return }
            for frame in 0..<18 {
                try? await Task.sleep(nanoseconds: UInt64(70 + frame * 8) * 1_000_000)
                if Task.isCancelled { return }
                indexes = indexes.map { ($0 + 1) % games.count }
            }
            var result = Array(games.shuffled().prefix(min(rounds, games.count))).map { games.firstIndex(of: $0) ?? 0 }
            if result.count < max(rounds, 1) {
                result += Array(0..<max(rounds, 1) - result.count)
            }
            for index in result.indices {
                try? await Task.sleep(nanoseconds: 260 * 1_000_000)
                if Task.isCancelled { return }
                indexes[index] = result[index]
            }
            isSpinning = false
            try? await Task.sleep(nanoseconds: 900 * 1_000_000)
            if !Task.isCancelled {
                onComplete(result.map { games[$0 % games.count].id })
            }
        }
    }
}

private struct MiniGameCard: View {
    let game: MiniGame
    let selectedOrder: Int?
    var compact = false
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(spacing: compact ? 4 : 8) {
                ZStack(alignment: .topLeading) {
                    RoundedRectangle(cornerRadius: compact ? 8 : 14)
                        .fill(game.color)
                        .aspectRatio(1, contentMode: .fit)
                    if let selectedOrder {
                        Text("\(selectedOrder)")
                            .font(.system(size: compact ? 12 : 17, weight: .black, design: .rounded))
                            .foregroundColor(.adoWhite)
                            .frame(width: compact ? 22 : 30, height: compact ? 22 : 30)
                            .background(.adoRed)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(.adoWhite, lineWidth: 2))
                            .padding(compact ? 4 : 6)
                    }
                }
                .overlay(RoundedRectangle(cornerRadius: compact ? 8 : 14).stroke(selectedOrder == nil ? .adoWhite.opacity(0.9) : .adoRedLight, lineWidth: selectedOrder == nil ? 1 : 3))
                Text(game.title)
                    .font(.system(size: compact ? 10 : 13, weight: .black, design: .rounded))
                    .foregroundColor(.adoWhite)
                    .lineLimit(1)
                    .minimumScaleFactor(0.65)
            }
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Individual map

private struct IndividualMapView: View {
    let onBack: () -> Void

    var body: some View {
        ZStack {
            // Android renders this route over the white root surface and only
            // paints the road network. Keep that same canvas composition here.
            Color.white.ignoresSafeArea()
            NativeCityMapCanvas()
                .ignoresSafeArea()
            VStack {
                HStack {
                    Button(action: onBack) {
                        AndroidAssetImage(name: "AdoIconBack")
                            .frame(width: 34, height: 34)
                            .frame(width: 52, height: 52)
                            .background(.adoPurpleDeep.opacity(0.78))
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(.adoPurpleDeep, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    Spacer()
                    Text("RUTA INDIVIDUAL")
                        .font(.system(size: 26, weight: .black, design: .rounded))
                        .foregroundColor(.adoPurpleDeep)
                        .padding(.horizontal, 20)
                        .frame(height: 52)
                        .background(.adoWhite.opacity(0.96))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    Spacer()
                    Text("NIVEL 1  ·  0%")
                        .font(.system(size: 14, weight: .bold, design: .rounded))
                        .foregroundColor(.adoPurple)
                        .frame(width: 150, height: 44)
                        .background(.adoWhite)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(.adoPurpleLight, lineWidth: 1))
                }
                .padding(.horizontal, 42)
                .padding(.top, 18)
                Spacer()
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
                        .font(.system(size: compact ? 26 : 30, weight: .black, design: .rounded))
                        .foregroundColor(.adoWhite)
                    Text("\(players) jugadores  ·  \(teams ? "Por equipos" : "Sin equipos")  ·  \(rounds) rondas")
                        .font(.system(size: compact ? 12 : 16, weight: .bold, design: .rounded))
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
                .font(.system(size: compact ? 15 : 20, weight: .black, design: .rounded))
                .foregroundColor(.adoInk)
            Text(teams ? "Clasificación por equipos" : "Clasificación individual")
                .font(.system(size: compact ? 10 : 14, weight: .medium, design: .rounded))
                .foregroundColor(.adoPurple)
                .padding(.top, compact ? 3 : 6)
                .padding(.bottom, compact ? 7 : 14)
            ForEach(Array(standings.enumerated()), id: \.offset) { index, standing in
                if index < revealCount {
                    HStack(spacing: compact ? 7 : 14) {
                        Text("\(index + 1)")
                            .font(.system(size: compact ? 12 : 16, weight: .black, design: .rounded))
                            .foregroundColor(.adoWhite)
                            .frame(width: compact ? 26 : 34, height: compact ? 26 : 34)
                            .background(index == 0 ? .adoRed : .adoPurple)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(.adoWhite.opacity(0.86), lineWidth: 1))
                        AdoMobilityIcon(kind: teams ? .group : .person, tint: .adoWhite)
                            .frame(width: compact ? (teams ? 26 : 22) : (teams ? 34 : 29), height: compact ? 26 : 34)
                        Text(standing.0)
                            .font(.system(size: compact ? 12 : 17, weight: .black, design: .rounded))
                            .foregroundColor(.adoWhite)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text("\(standing.1) PTS")
                            .font(.system(size: compact ? 12 : 17, weight: .black, design: .rounded))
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
                        .font(.system(size: compact ? 8 : 11, weight: .bold, design: .rounded))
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
                        .font(.system(size: 32, weight: .black, design: .rounded))
                        .foregroundColor(.adoWhite)
                    Spacer()
                    HStack(spacing: 8) {
                        AndroidAssetImage(name: "AdoIconCoin")
                            .frame(width: 30, height: 30)
                        Text("\(coins)")
                            .font(.system(size: 18, weight: .black, design: .rounded))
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
                                    .font(.system(size: 13, weight: .black, design: .rounded))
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
                    .font(.system(size: 18, weight: .black, design: .rounded))
                    .foregroundColor(.adoInk)
                    .lineLimit(1)
                Text(item.description)
                    .font(.system(size: 13, weight: .medium, design: .rounded))
                    .foregroundColor(.adoInk.opacity(0.72))
                    .lineLimit(2)
                    .padding(.top, 5)
                HStack(spacing: 5) {
                    AndroidAssetImage(name: "AdoIconCoin")
                        .frame(width: 24, height: 24)
                    Text("\(item.cost)")
                        .font(.system(size: 16, weight: .bold, design: .rounded))
                        .foregroundColor(.adoInk)
                }
                .padding(.top, 12)
                Button(action: onBuy) {
                    Text(owned ? "ADQUIRIDO" : "ADQUIRIR")
                        .font(.system(size: 12, weight: .black, design: .rounded))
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

    private let routes = [
        ("DESARROLLO DE MUJERES", "Impulsamos grupos de mujeres organizadas para consolidar emprendimientos productivos.", "FundacionRouteWomen"),
        ("CUIDADO DEL MEDIO AMBIENTE", "Fomentamos estrategias de manejo sostenible de los recursos naturales.", "FundacionRouteEnvironment"),
        ("EDUCACIÓN VIAL Y PROTECCIÓN CIVIL", "Fortalecemos iniciativas de protección civil y promovemos opciones de movilidad.", "FundacionRouteRoadSafety"),
        ("VOLUNTARIADO CORPORATIVO", "Fortalecemos capacidades a través de los conocimientos de nuestros voluntarios.", "FundacionRouteVolunteering")
    ]

    var body: some View {
        GeometryReader { geometry in
            let compact = geometry.size.height < 600
            ZStack {
                Color.black.opacity(0.58)
                    .ignoresSafeArea()
                    .onTapGesture(perform: onDismiss)
                VStack(spacing: 0) {
                    InfoModalHeader(compact: compact, onDismiss: onDismiss)
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: compact ? 10 : 18) {
                            Text("Trabajamos por comunidades sostenibles en el Sur, Golfo y Sureste de México.")
                                .font(.system(size: compact ? 13 : 18, weight: .medium, design: .rounded))
                                .foregroundColor(.adoInk)
                                .multilineTextAlignment(.center)
                            HStack(spacing: compact ? 12 : 22) {
                                Rectangle().fill(.adoPurple).frame(height: 2)
                                Text("NUESTRAS RUTAS")
                                    .font(.system(size: compact ? 17 : 23, weight: .black, design: .rounded))
                                    .foregroundColor(.adoPurple)
                                    .lineLimit(1)
                                Rectangle().fill(.adoPurple).frame(height: 2)
                            }
                            LazyVGrid(columns: [GridItem(.flexible(), spacing: compact ? 12 : 20), GridItem(.flexible(), spacing: compact ? 12 : 20)], spacing: compact ? 10 : 16) {
                                ForEach(routes, id: \.0) { route in
                                    InfoRouteCard(route: route, compact: compact)
                                }
                            }
                            Link(destination: URL(string: "https://fundacionado.org")!) {
                                Text("CONOCE MÁS")
                                    .font(.system(size: compact ? 12 : 16, weight: .black, design: .rounded))
                                    .foregroundColor(.adoWhite)
                                    .frame(width: compact ? 170 : 260, height: compact ? 40 : 58)
                                    .background(.adoRed)
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(.horizontal, compact ? 18 : 54)
                        .padding(.vertical, compact ? 10 : 32)
                    }
                    .background(.adoWhite)
                }
                .frame(width: geometry.size.width * (compact ? 0.90 : 0.82), height: geometry.size.height * (compact ? 0.94 : 0.90))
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

private struct InfoModalHeader: View {
    let compact: Bool
    let onDismiss: () -> Void

    var body: some View {
        HStack(spacing: compact ? 8 : 10) {
            AndroidAssetImage(name: "FundacionAdoSymbolHeader")
                .frame(width: compact ? 42 : 58, height: compact ? 42 : 58)
            AndroidAssetImage(name: "FundacionAdoWordmarkHeader")
                .frame(width: compact ? 160 : 222, height: compact ? 28 : 38)
            Spacer(minLength: 8)
            Text("La parte más humana de MOBILITY ADO")
                .font(.system(size: compact ? 12 : 18, weight: .medium, design: .rounded))
                .foregroundColor(.adoWhite)
                .lineLimit(1)
            Button(action: onDismiss) {
                Text("×")
                    .font(.system(size: compact ? 29 : 34, weight: .bold))
                    .foregroundColor(.adoWhite)
                    .frame(width: compact ? 36 : 44, height: compact ? 36 : 44)
                    .background(.adoPurpleDeep)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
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
                .frame(width: compact ? 64 : 116, height: compact ? 64 : 116)
            VStack(alignment: .leading, spacing: compact ? 5 : 10) {
                Text(route.0)
                    .font(.system(size: compact ? 12 : 17, weight: .black, design: .rounded))
                    .foregroundColor(.adoPurple)
                    .lineLimit(compact ? 2 : 3)
                Text(route.1)
                    .font(.system(size: compact ? 10.5 : 15, weight: .medium, design: .rounded))
                    .foregroundColor(.adoInk)
                    .lineLimit(compact ? 3 : 4)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, compact ? 10 : 22)
        .frame(maxWidth: .infinity, minHeight: compact ? 84 : 156)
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
                                .font(.system(size: 14, weight: .black, design: .rounded))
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
                        .font(.system(size: 14, weight: .black, design: .rounded))
                        .foregroundColor(.adoPurple)
                        .padding(.top, 16)
                        if !message.isEmpty {
                            Text(message)
                                .font(.system(size: 12, weight: .medium, design: .rounded))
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
                    .font(.system(size: 24, weight: .black, design: .rounded))
                    .foregroundColor(.adoWhite)
                Text(subtitle)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundColor(.adoWhite)
            }
            Button(action: onDismiss) {
                Text("×")
                    .font(.system(size: 25, weight: .bold))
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
            .font(.system(size: 16, design: .rounded))
            .foregroundColor(.adoInk)
            .padding(.horizontal, 12)
            .padding(.top, 12)
            Text(label)
                .font(.system(size: 12, weight: .medium, design: .rounded))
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
    var body: some View { InfoOverlay(onDismiss: {}) }
}

private struct LoginSheet: View {
    @Environment(\.presentationMode) private var presentationMode
    var body: some View { LoginOverlay { presentationMode.wrappedValue.dismiss() } }
}

#Preview {
    ContentView()
}
