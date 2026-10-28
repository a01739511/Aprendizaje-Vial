import SwiftUI
import UIKit
import ImageIO

enum IndividualPlacePopupLayoutPolicy {
    static func isCompact(height: CGFloat) -> Bool { height < 500 }
}

struct IndividualPlacePopupActionRouter {
    let homeActionEffects: HomeActionEffects

    func close(_ onDismiss: () -> Void) {
        homeActionEffects.perform(action: onDismiss)
    }

    func select(
        level: IndividualLevelState,
        onLevelSelected: () -> Bool,
        onDismiss: () -> Void
    ) {
        homeActionEffects.perform(isEnabled: level.isSelectable) {
            guard onLevelSelected() else { return }
            onDismiss()
        }
    }
}

struct IndividualPlacePopupView: View {
    let state: IndividualPlacePopupState
    let motionProfile: MotionProfile
    private let actionRouter: IndividualPlacePopupActionRouter
    let onDismiss: () -> Void
    let onLevelSelected: (Int) -> Bool
    @State private var popupAlpha: CGFloat
    @State private var popupScale: CGFloat
    @State private var isDismissing = false

    init(
        state: IndividualPlacePopupState,
        motionProfile: MotionProfile,
        homeActionEffects: HomeActionEffects,
        onDismiss: @escaping () -> Void,
        onLevelSelected: @escaping (Int) -> Bool
    ) {
        self.state = state
        self.motionProfile = motionProfile
        actionRouter = IndividualPlacePopupActionRouter(homeActionEffects: homeActionEffects)
        self.onDismiss = onDismiss
        self.onLevelSelected = onLevelSelected
        let openingPlan = InfoPopupTransitionPolicy.plan(profile: motionProfile, direction: .open)
        _popupAlpha = State(initialValue: openingPlan.start.alpha)
        _popupScale = State(initialValue: openingPlan.start.scale)
    }

    var body: some View {
        GeometryReader { geometry in
            let compact = IndividualPlacePopupLayoutPolicy.isCompact(height: geometry.size.height)
            let popupWidth = geometry.size.width * 0.825
            let popupHeight = geometry.size.height * 0.825
            let headerHeight: CGFloat = compact ? 58 : 82
            let contentTopPadding: CGFloat = compact ? 12.5 : 20
            let contentBottomPadding: CGFloat = compact ? 14 : 20
            let contentHeight = max(0, popupHeight - headerHeight - contentTopPadding - contentBottomPadding)
            ZStack {
                Color.black.opacity(0.58)
                    .ignoresSafeArea()
                    .onTapGesture(perform: requestDismiss)

                VStack(spacing: 0) {
                    header(compact: compact)
                        .frame(height: headerHeight)
                    GeometryReader { contentGeometry in
                        let gap: CGFloat = compact ? 11.5 : 16
                        let contentWidth = max(0, contentGeometry.size.width - gap)
                        HStack(spacing: gap) {
                            levelsColumn(compact: compact)
                                .frame(width: contentWidth * 0.456, height: contentGeometry.size.height)
                            Group {
                                if state.placeID == "G2" || state.placeID == "G9" {
                                    IndividualPlaceFrontArtwork(placeID: state.placeID)
                                        .frame(width: contentWidth * 0.544, height: contentGeometry.size.height)
                                        .accessibilityElement(children: .ignore)
                                        .accessibilityLabel(
                                            state.placeID == "G2"
                                                ? "Fachada de la escuela"
                                                : "Pista de la escuela de manejo"
                                        )
                                        .accessibilityAddTraits(.isImage)
                                } else {
                                    IndividualPlaceFrontArtwork(placeID: state.placeID)
                                        .frame(width: contentWidth * 0.544, height: contentGeometry.size.height)
                                        .accessibilityHidden(true)
                                }
                            }
                            .allowsHitTesting(false)
                        }
                    }
                    .frame(height: contentHeight)
                    .padding(.leading, compact ? 19.5 : 24)
                    .padding(.top, contentTopPadding)
                    .padding(.trailing, compact ? 12 : 16)
                    .padding(.bottom, contentBottomPadding)
                }
                .frame(width: popupWidth, height: popupHeight, alignment: .top)
                .background {
                    RoundedRectangle(cornerRadius: 8)
                        .fill(Color.adoWhite)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("Superficie del popup de \(state.name)")
                        .accessibilityIdentifier("individual.place.popup")
                        .accessibilityValue(compact ? "compact" : "regular")
                        .accessibilityAction(.escape) { requestDismiss() }
                }
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .overlay {
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(Color.adoPurpleLight.opacity(0.70), lineWidth: 1)
                }
                .scaleEffect(popupScale)
                .frame(width: popupWidth, height: popupHeight)
                .opacity(popupAlpha)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .ignoresSafeArea()
        .onAppear(perform: animateEntrance)
    }

    private func header(compact: Bool) -> some View {
        ZStack {
            Image("IndividualPlaceNavPattern")
                .resizable()
                .scaledToFill()
                .opacity(0.42)
                .clipped()
                .accessibilityHidden(true)
            Text(state.name)
                .font(.android(size: compact ? 22 : 38, weight: .black))
                .foregroundColor(.adoWhite)
                .lineLimit(1)
                .minimumScaleFactor(0.65)
                .padding(.horizontal, compact ? 31 : 38)
                .padding(.vertical, compact ? 9 : 8)
                .background(Color.adoPurple, in: Capsule())
                .overlay(Capsule().stroke(Color.adoPurpleLight.opacity(0.95), lineWidth: 2))
            Button { actionRouter.close(requestDismiss) } label: {
                Text("×")
                    .font(.android(size: compact ? 22 : 26, weight: .bold))
                    .foregroundColor(.adoWhite)
                    .frame(width: compact ? 34 : 42, height: compact ? 34 : 42)
                    .background(Color.adoPurpleDeep, in: Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Cerrar")
            .accessibilityIdentifier("individual.place.popup.close")
            .frame(maxWidth: .infinity, alignment: .trailing)
            .padding(.trailing, compact ? 8 : 14)
        }
        .frame(height: compact ? 58 : 82)
        .background(Color.adoPurple)
    }

    private func levelsColumn(compact: Bool) -> some View {
        GeometryReader { geometry in
            let height = geometry.size.height
            let dotSize = clamped(height * 0.043, lower: 13, upper: 28)
            let headingSize = clamped(height * 0.082, lower: 22, upper: 40)
            let progressSize = clamped(height * 0.033, lower: 12, upper: 18)
            let mainLevelSize = clamped(height * 0.066, lower: 19, upper: 38)
            let cardLevelSize = clamped(height * 0.054, lower: 17, upper: 34)
            let difficultySize = clamped(height * 0.033, lower: 12, upper: 18)

            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .bottom, spacing: height * 0.011) {
                    VStack(alignment: .leading, spacing: height * 0.006) {
                        Text("Niveles")
                            .font(.android(size: headingSize, weight: .black))
                            .foregroundColor(.adoPurpleDeep)
                            .lineLimit(1)
                        Text("Progreso: \(state.maxLevelCompleted)/\(state.totalLevels)")
                            .font(.android(size: progressSize, weight: .semibold))
                            .foregroundColor(.adoPurpleMuted)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                            .accessibilityIdentifier("individual.place.popup.progress")
                    }
                    .padding(.top, 4)
                    .offset(y: -6.5)
                    Spacer(minLength: 0)
                    progressTrack(dotSize: dotSize)
                        .frame(width: height * 0.47, height: dotSize)
                        .padding(.bottom, height * 0.012)
                }
                .frame(height: height * 0.16, alignment: .top)

                Spacer().frame(height: height * 0.045)
                if let firstLevel = state.levels.first {
                    levelButton(
                        firstLevel,
                        scaleHeight: height,
                        cardHeight: height * 0.1775,
                        titleSize: mainLevelSize,
                        difficultySize: difficultySize,
                        prominent: true,
                        compact: false
                    )
                }
                Spacer().frame(height: height * 0.0275)
                HStack(spacing: height * 0.02875) {
                    ForEach(Array(state.levels.dropFirst().prefix(2)), id: \.level) { level in
                        levelButton(
                            level,
                            scaleHeight: height,
                            cardHeight: height * 0.199,
                            titleSize: cardLevelSize,
                            difficultySize: difficultySize,
                            prominent: false,
                            compact: compact
                        )
                    }
                }
                .frame(height: height * 0.199)
                Spacer().frame(height: height * 0.02625)
                HStack(spacing: height * 0.02875) {
                    ForEach(Array(state.levels.dropFirst(3)), id: \.level) { level in
                        levelButton(
                            level,
                            scaleHeight: height,
                            cardHeight: height * 0.20375,
                            titleSize: cardLevelSize,
                            difficultySize: difficultySize,
                            prominent: false,
                            compact: compact
                        )
                    }
                }
                .frame(height: height * 0.20375)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
            .offset(y: -height * 0.02)
        }
    }

    private func levelButton(
        _ level: IndividualLevelState,
        scaleHeight: CGFloat,
        cardHeight: CGFloat,
        titleSize: CGFloat,
        difficultySize: CGFloat,
        prominent: Bool,
        compact: Bool
    ) -> some View {
        let background = level.isSelectable
            ? Color.adoRed
            : Color(red: 232 / 255, green: 231 / 255, blue: 238 / 255)
        let titleColor = level.isSelectable ? Color.adoWhite : Color.adoPurpleDeep
        let horizontalInset = clamped(scaleHeight * (prominent ? 0.06 : 0.033), lower: 10, upper: 24)
        let iconSize = clamped(cardHeight * (prominent ? 0.56 : 0.42), lower: prominent ? 30 : 26, upper: prominent ? 76 : 66)
        return Button {
            actionRouter.select(
                level: level,
                onLevelSelected: { onLevelSelected(level.level) },
                onDismiss: requestDismiss
            )
        } label: {
            Group {
                if prominent {
                    HStack(spacing: scaleHeight * 0.018) {
                        levelTitle(level.level, size: titleSize, color: titleColor)
                        difficultyBadge(
                            for: level.level,
                            scaleHeight: scaleHeight,
                            fontSize: difficultySize,
                            selectable: level.isSelectable
                        )
                        Spacer(minLength: 0)
                        popupLevelIcon(level.isSelectable, size: iconSize)
                    }
                } else if compact {
                    HStack(spacing: scaleHeight * 0.015) {
                        popupLevelIcon(level.isSelectable, size: iconSize)
                        VStack(alignment: .center, spacing: scaleHeight * 0.012) {
                            levelTitle(level.level, size: titleSize, color: titleColor)
                            difficultyBadge(
                                for: level.level,
                                scaleHeight: scaleHeight,
                                fontSize: difficultySize,
                                compact: true,
                                selectable: level.isSelectable
                            )
                        }
                    }
                    .fixedSize(horizontal: true, vertical: false)
                    .frame(maxWidth: .infinity, alignment: .center)
                } else {
                    HStack(spacing: scaleHeight * 0.015) {
                        popupLevelIcon(level.isSelectable, size: iconSize)
                        VStack(alignment: .center, spacing: scaleHeight * 0.012) {
                            levelTitle(level.level, size: titleSize, color: titleColor)
                            difficultyBadge(
                                for: level.level,
                                scaleHeight: scaleHeight,
                                fontSize: difficultySize,
                                selectable: level.isSelectable
                            )
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
            }
            .padding(.horizontal, horizontalInset)
            .frame(maxWidth: .infinity)
            .frame(height: cardHeight)
            .background(background, in: RoundedRectangle(cornerRadius: prominent ? 15 : 16))
            .overlay {
                RoundedRectangle(cornerRadius: prominent ? 15 : 16)
                    .stroke(
                        level.isSelectable
                            ? Color.adoPurpleLight.opacity(0.72)
                            : Color(red: 198 / 255, green: 72 / 255, blue: 222 / 255),
                        lineWidth: 1
                    )
            }
            .opacity(level.isSelectable ? 1 : 0.55)
        }
        .buttonStyle(.plain)
        .disabled(!level.isSelectable)
        .accessibilityLabel("Nivel \(level.level), \(difficultyLabel(for: level.level).lowercased())")
        .accessibilityValue(level.isCompleted ? "Completado" : (level.isSelectable ? "Disponible" : "Bloqueado"))
        .accessibilityIdentifier("individual.place.popup.level.\(level.level)")
    }

    private func difficultyLabel(for level: Int) -> String {
        switch level {
        case 1: return "FÁCIL"
        case 2, 3: return "MEDIO"
        default: return "DIFÍCIL"
        }
    }

    private func levelTitle(_ level: Int, size: CGFloat, color: Color) -> some View {
        Text("Nivel \(level)")
            .font(.android(size: size, weight: .black))
            .foregroundColor(color)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
    }

    private func difficultyBadge(
        for level: Int,
        scaleHeight: CGFloat,
        fontSize: CGFloat,
        compact: Bool = false,
        selectable: Bool = false
    ) -> some View {
        let background: Color
        let foreground: Color
        if selectable {
            background = .adoWhite.opacity(0.28)
            foreground = .adoWhite
        } else {
            switch level {
            case 1:
                background = .adoWhite.opacity(0.28)
                foreground = .adoWhite
            case 2, 3:
                background = Color(red: 213 / 255, green: 107 / 255, blue: 221 / 255)
                foreground = .adoPurpleDeep
            default:
                background = .adoPurple
                foreground = .adoWhite
            }
        }
        return Text(difficultyLabel(for: level))
            .font(.android(size: compact ? clamped(scaleHeight * 0.027, lower: 10, upper: 14) : fontSize, weight: .black))
            .foregroundColor(foreground)
            .lineLimit(1)
            .padding(.horizontal, compact ? clamped(scaleHeight * 0.02, lower: 6, upper: 12) : clamped(scaleHeight * 0.028, lower: 8, upper: 16))
            .padding(.vertical, compact ? clamped(scaleHeight * 0.007, lower: 2, upper: 4) : clamped(scaleHeight * 0.009, lower: 3, upper: 6))
            .background(background, in: Capsule())
    }

    private func progressTrack(dotSize: CGFloat) -> some View {
        HStack(spacing: 0) {
            ForEach(1...state.totalLevels, id: \.self) { step in
                Circle()
                    .fill(step <= state.maxLevelCompleted ? Color.adoPurpleLight : Color.adoWhite)
                    .overlay(Circle().stroke(Color.adoPurpleMuted, lineWidth: 2))
                    .frame(width: dotSize, height: dotSize)
                if step < state.totalLevels {
                    Rectangle()
                        .fill(Color.adoPurpleLight)
                        .frame(maxWidth: .infinity)
                        .frame(height: 2)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(state.maxLevelCompleted) de \(state.totalLevels) niveles completados")
    }

    private func clamped(_ value: CGFloat, lower: CGFloat, upper: CGFloat) -> CGFloat {
        min(max(value, lower), upper)
    }

    private func popupLevelIcon(_ selectable: Bool, size: CGFloat) -> some View {
        Image(selectable ? "IndividualPlacePlay" : "IndividualPlaceLock")
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
            .accessibilityHidden(true)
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
        let plan = InfoPopupTransitionPolicy.plan(profile: motionProfile, direction: .close)
        let shouldStartTransition = !isDismissing
        if shouldStartTransition {
            isDismissing = true

            if !plan.isImmediate {
                let duration = Double(plan.durationMilliseconds) / 1_000
                withAnimation(.linear(duration: duration)) {
                    popupAlpha = plan.end.alpha
                    popupScale = plan.end.scale
                }
            }
        }

        let duration = plan.isImmediate ? 0 : Double(plan.durationMilliseconds) / 1_000
        let dismiss = onDismiss
        DispatchQueue.main.asyncAfter(deadline: .now() + duration, execute: dismiss)
    }
}

private struct IndividualPlaceFrontArtwork: View {
    let placeID: String
    private let image: UIImage?

    init(placeID: String) {
        self.placeID = placeID
        let name = switch placeID {
        case "G2": "escuela_frontal"
        case "G9": "escuela_manejo_pista"
        default: "individual_place_front_pin"
        }
        let fileExtension = placeID == "G9" ? "webp" : "png"
        guard let url = Bundle.main.url(
            forResource: name,
            withExtension: fileExtension,
            subdirectory: "IndividualMapAssets"
        ), let imageSource = CGImageSourceCreateWithURL(url as CFURL, nil),
           let cgImage = CGImageSourceCreateImageAtIndex(imageSource, 0, nil) else {
            image = nil
            return
        }
        image = UIImage(cgImage: cgImage, scale: 1, orientation: .up)
    }

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                if (placeID == "G2" || placeID == "G9"), let image {
                    decorativeImage(image)
                        .resizable()
                        .scaledToFill()
                        .frame(width: geometry.size.width, height: geometry.size.height)
                        .clipped()
                } else {
                    VStack(spacing: 0) {
                        if let image {
                            decorativeImage(image)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 57, height: 57)
                        } else {
                            Image(systemName: "mappin.and.ellipse")
                                .resizable()
                                .scaledToFit()
                                .foregroundColor(.adoPurple)
                                .frame(width: 57, height: 57)
                                .accessibilityHidden(true)
                        }
                        Spacer().frame(height: 14)
                        Text("VISTA FRONTAL")
                            .font(.android(size: 12, weight: .bold))
                            .foregroundColor(.adoPurpleDeep)
                            .lineLimit(1)
                        Spacer().frame(height: 6)
                        Text("Imagen del lugar \(placeID)")
                            .font(.android(size: 10, weight: .regular))
                            .foregroundColor(.adoPurpleMuted)
                            .lineLimit(1)
                    }
                    .frame(width: geometry.size.width, height: geometry.size.height)
                }
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
            .background(Color.adoPurpleLight.opacity(0.18))
            .clipShape(RoundedRectangle(cornerRadius: 14))
            .overlay {
                RoundedRectangle(cornerRadius: 14)
                    .stroke(Color(red: 198 / 255, green: 72 / 255, blue: 222 / 255), lineWidth: 1)
            }
        }
    }

    private func decorativeImage(_ image: UIImage) -> Image {
        guard let cgImage = image.cgImage else { return Image(uiImage: image) }
        return Image(decorative: cgImage, scale: image.scale)
    }
}
