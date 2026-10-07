import SwiftUI

struct HomeScreen: View {
    let musicEnabled: Bool
    var muteProgress: CGFloat = 0
    let onIndividual: () -> Void
    let onMultiplayer: () -> Void
    let onInfo: () -> Void
    let onMusicToggle: () -> Void

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                CornerQuarters()
                landscapeHome(for: geometry.size)
            }
        }
        .ignoresSafeArea()
    }

    private func landscapeHome(for size: CGSize) -> some View {
        let sizeClass = AppWindowLayoutPolicy.sizeClass(for: size)
        let logoWidth = min(max(min(size.width * 0.90, size.height * 1.40), 340), 720)
        let cardHeight = size.height * 0.22
        let cardGap: CGFloat = sizeClass == .compact ? 6 : 18
        let logoLabelSize = min(max(size.height * 0.028, 18), 24)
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
                        labelSize: logoLabelSize,
                        accessibilityHint: "Abre el mapa para elegir un lugar y nivel.",
                        onTap: onIndividual
                    )
                    ModeCard(
                        title: "MULTIJUGADOR",
                        iconAsset: "IconGroup",
                        backgroundAsset: "BgGroup",
                        color: .adoPurple,
                        iconSize: modeIconSize,
                        labelSize: logoLabelSize,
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
                    onTap: onMusicToggle
                )
                .frame(width: utilityButtonSize, height: utilityButtonSize * 0.82)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .padding(.bottom, size.height * 0.025)
        }
    }
}

struct ModeCard: View {
    let title: String
    let iconAsset: String
    let backgroundAsset: String
    let color: Color
    var iconSize: CGFloat = 72
    var labelSize: CGFloat = 19
    var accessibilityHint: String = ""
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
    let onTap: () -> Void

    var body: some View {
        Button { onTap() } label: {
            VStack(spacing: 4) {
                icon.frame(width: iconSize, height: iconSize)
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
        .accessibilityLabel(accessibilityLabel ?? title)
        .accessibilityValue(accessibilityValue ?? "")
        .accessibilityHint(accessibilityHint ?? "")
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
