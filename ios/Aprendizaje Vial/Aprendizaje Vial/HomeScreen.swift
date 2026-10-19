import SwiftUI

struct HomeScreen: View {
    let musicEnabled: Bool
    var muteProgress: CGFloat = 0
    var isHomeVisible = true
    var motionProfile: MotionProfile = .full
    var homeReentrySignal: Int = 0
    let onIndividual: () -> Void
    let onMultiplayer: () -> Void
    let onStore: () -> Void
    let onLogin: () -> Void
    let onInfo: () -> Void
    let onMusicToggle: () -> Void

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                let compact = AppWindowLayoutPolicy.sizeClass(for: geometry.size) == .compact
                CornerQuarters(
                    isHomeVisible: isHomeVisible,
                    motionProfile: motionProfile,
                    homeReentrySignal: homeReentrySignal,
                    compact: compact
                )
                landscapeHome(for: geometry.size)
            }
        }
        .ignoresSafeArea()
    }

    private func landscapeHome(for size: CGSize) -> some View {
        let sizeClass = AppWindowLayoutPolicy.sizeClass(for: size)
        let compact = sizeClass == .compact
        let baseLogoWidth = min(max(min(size.width * 0.90, size.height * 1.40), 340), 720)
        let logoWidth = baseLogoWidth * (compact ? 0.75 : 1)
        let cardHeight = size.height * 0.22
        let cardCornerRadius = compact ? max(6, 24 * (cardHeight / 176)) : 24
        let cardGap: CGFloat = sizeClass == .compact ? 6 : 18
        let logoLabelSize = min(max(size.height * 0.028, 18), 24) * (compact ? 0.95 : 1)
        let modeIconSize = sizeClass == .compact
            ? min(max(size.height * 0.045, 34), 42)
            : min(max(size.height * 0.065, 52), 64)
        let utilityButtonSize = min(max(min(size.height * 0.16, size.width * 0.11), 76), 112)
        let sideIconSize = min(max(utilityButtonSize * 0.44, 32), 46)
        let mainContentHeight = logoWidth * 724 / 2172 + size.height * 0.006 + cardHeight
        let actionRowHeight = utilityButtonSize * 0.82
        let actionRowBottom = size.height * 0.975
        let mainContentBottom = actionRowBottom - actionRowHeight - 12
        let mainContentCenterY = min(size.height * 0.5, mainContentBottom - mainContentHeight * 0.5)

        return ZStack {
            VStack(spacing: size.height * 0.006) {
                AdoLogoLockup(width: logoWidth)
                HStack(spacing: cardGap) {
                    ModeCard(
                        title: "INDIVIDUAL",
                        iconAsset: "IconPerson",
                        backgroundAsset: "BgSingle",
                        color: .adoRed,
                        iconSize: modeIconSize,
                        cornerRadius: cardCornerRadius,
                        labelSize: logoLabelSize,
                        motionProfile: motionProfile,
                        accessibilityHint: "Abre el mapa para elegir un lugar y nivel.",
                        onTap: onIndividual
                    )
                    ModeCard(
                        title: "MULTIJUGADOR",
                        iconAsset: "IconGroup",
                        backgroundAsset: "BgGroup",
                        color: .adoPurple,
                        iconSize: modeIconSize,
                        cornerRadius: cardCornerRadius,
                        labelSize: logoLabelSize,
                        motionProfile: motionProfile,
                        accessibilityHint: "Abre la configuración de una partida multijugador.",
                        onTap: onMultiplayer
                    )
                }
                .frame(width: size.width * 0.60, height: cardHeight)
            }
            .position(x: size.width * 0.5, y: mainContentCenterY)

            HStack(spacing: 16) {
                UtilityTile(
                    title: "INFO",
                    icon: AndroidAssetImage(name: "AdoIconInfo"),
                    iconSize: sideIconSize,
                    showLabel: false,
                    showBorder: false,
                    accessibilityLabel: "Información, Fundación ADO",
                    accessibilityHint: "Abre el panel de información de Fundación ADO.",
                    motionProfile: motionProfile,
                    onTap: onInfo
                )
                .frame(width: utilityButtonSize, height: utilityButtonSize * 0.82)

                UtilityTile(
                    title: "MÚSICA",
                    icon: HomeMusicGlyph(isEnabled: musicEnabled, muteProgress: muteProgress),
                    iconSize: sideIconSize,
                    showLabel: false,
                    showBorder: false,
                    accessibilityLabel: "Música",
                    accessibilityValue: musicEnabled ? "Activada" : "Desactivada",
                    accessibilityHint: musicEnabled
                        ? "Doble toque para desactivar la música y los efectos de sonido."
                        : "Doble toque para activar la música y los efectos de sonido.",
                    motionProfile: motionProfile,
                    onTap: onMusicToggle
                )
                .frame(width: utilityButtonSize, height: utilityButtonSize * 0.82)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .padding(.bottom, compact ? size.height * 0.025 : max(42, size.height * 0.025))

        }
    }
}

struct ModeCard: View {
    let title: String
    let iconAsset: String
    let backgroundAsset: String
    let color: Color
    var iconSize: CGFloat = 72
    var cornerRadius: CGFloat = 24
    var labelSize: CGFloat = 19
    var motionProfile: MotionProfile = .full
    var accessibilityHint: String = ""
    let onTap: () -> Void
    @State private var pressOrigin: CGPoint?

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
                        .font(.android(size: labelSize, weight: .black))
                        .foregroundColor(.adoInk)
                    .frame(maxWidth: .infinity)
                    .frame(height: geometry.size.height * 0.45)
                        .background(.adoWhite)
                }
            }
        }
        .simultaneousGesture(
            DragGesture(minimumDistance: 0)
                .onChanged { pressOrigin = $0.startLocation }
        )
        .buttonStyle(HomePressFeedbackStyle(
            cornerRadius: cornerRadius,
            motionProfile: motionProfile,
            pressOrigin: pressOrigin
        ))
        .background(.adoWhite)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius))
        .overlay(RoundedRectangle(cornerRadius: cornerRadius).stroke(.adoWhite, lineWidth: 2))
        .accessibilityLabel(title.capitalized)
        .accessibilityHint(accessibilityHint)
    }
}

private struct UtilityTile<IconContent: View>: View {
    let title: String
    let icon: IconContent
    var iconSize: CGFloat = 42
    var showLabel = true
    var showBorder = true
    var accessibilityLabel: String? = nil
    var accessibilityValue: String? = nil
    var accessibilityHint: String? = nil
    var motionProfile: MotionProfile = .full
    let onTap: () -> Void
    @State private var pressOrigin: CGPoint?

    var body: some View {
        Button { onTap() } label: {
            VStack(spacing: 4) {
                icon.frame(width: iconSize, height: iconSize)
                if showLabel {
                    Text(title)
                        .font(.android(size: 12, weight: .bold))
                }
            }
            .foregroundColor(.adoWhite)
            .frame(maxWidth: .infinity, minHeight: showLabel ? 84 : 66)
            .padding(.horizontal, 6)
            .background(Color.clear)
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(.adoWhite.opacity(showBorder ? 0.95 : 0), lineWidth: 2))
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
        .accessibilityLabel(accessibilityLabel ?? title)
        .accessibilityValue(accessibilityValue ?? "")
        .accessibilityHint(accessibilityHint ?? "")
    }
}

/// Mirrors Android Compose's default bounded ripple on Home's interactive controls.
struct HomePressFeedbackStyle: ButtonStyle {
    let cornerRadius: CGFloat
    let motionProfile: MotionProfile
    let pressOrigin: CGPoint?

    func makeBody(configuration: Configuration) -> some View {
        let animation: Animation? = switch motionProfile {
        case .full: .easeOut(duration: 0.18)
        case .reduced: .easeOut(duration: 0.09)
        case .off: nil
        }

        configuration.label
            .overlay {
                GeometryReader { geometry in
                    let diameter = hypot(geometry.size.width, geometry.size.height) * 2
                    let origin = pressOrigin ?? CGPoint(
                        x: geometry.size.width / 2,
                        y: geometry.size.height / 2
                    )
                    Circle()
                        .fill(Color.adoWhite.opacity(configuration.isPressed ? 0.14 : 0))
                        .frame(width: diameter, height: diameter)
                        .scaleEffect(configuration.isPressed ? 0.5 : 0.02)
                        .position(origin)
                }
                .clipShape(RoundedRectangle(cornerRadius: cornerRadius))
                .allowsHitTesting(false)
            }
            .clipShape(RoundedRectangle(cornerRadius: cornerRadius))
            .animation(animation, value: configuration.isPressed)
    }
}

struct HomeMusicGlyph: View {
    let isEnabled: Bool
    var muteProgress: CGFloat? = nil

    var body: some View {
        let progress = min(max(muteProgress ?? (isEnabled ? 0 : 1), 0), 1)
        AndroidAssetImage(name: "AdoIconMusicOn")
            .overlay {
                if progress > 0 {
                    Canvas { context, size in
                        let line = HomeMusicMuteLineLayout(size: size)
                        var path = Path()
                        path.move(to: line.start)
                        path.addLine(to: CGPoint(
                            x: line.start.x + (line.end.x - line.start.x) * progress,
                            y: line.start.y + (line.end.y - line.start.y) * progress
                        ))
                        context.stroke(
                            path,
                            with: .color(Color(red: 219.0 / 255, green: 25.0 / 255, blue: 27.0 / 255)),
                            style: StrokeStyle(lineWidth: line.strokeWidth, lineCap: .round)
                        )
                    }
                }
            }
            .accessibilityHidden(true)
    }
}
