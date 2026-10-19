import SwiftUI

struct PlayerNamesEditorView: View {
    private let playerCount: Int
    private let onDismiss: () -> Void
    private let onSave: ([String]) -> Void
    private let motionProfile: MotionProfile
    @State private var draftNames: [String]
    @State private var measuredBodyHeight: CGFloat? = nil
    @State private var isVisible = false
    @FocusState private var focusedPlayer: Int?

    init(
        playerCount: Int,
        playerNames: [String],
        motionProfile: MotionProfile,
        onDismiss: @escaping () -> Void,
        onSave: @escaping ([String]) -> Void
    ) {
        let safePlayerCount = min(max(playerCount, 2), 4)
        self.playerCount = safePlayerCount
        self.motionProfile = motionProfile
        self.onDismiss = onDismiss
        self.onSave = onSave
        _draftNames = State(initialValue: (0..<safePlayerCount).map { index in
            MultiplayerPlayerNamePolicy.normalized(
                playerNames.indices.contains(index) ? playerNames[index] : nil,
                playerIndex: index
            )
        })
    }

    var body: some View {
        GeometryReader { geometry in
            let compact = AppWindowLayoutPolicy.sizeClass(for: geometry.size) == .compact
            let setupCardWidth = AppWindowLayoutPolicy.multiplayerSetup(for: geometry.size).cardWidth
            let maximumDialogWidth: CGFloat = compact ? 760 : 860
            let minimumDialogWidth = compact
                ? max(setupCardWidth * 2.15, geometry.size.width * 0.74)
                : max(setupCardWidth * 2.1, geometry.size.width * 0.60)
            let viewportWidthLimit = geometry.size.width * (compact ? 0.88 : 0.82)
            let dialogWidth = min(min(minimumDialogWidth, viewportWidthLimit), maximumDialogWidth)
            let rows = (playerCount + 1) / 2
            let headerHeight: CGFloat = compact ? 58 : 72
            let contentPadding: CGFloat = compact ? 16 : 24
            // Compose's outlined fields include larger native label and text
            // insets than SwiftUI's custom field. These values keep the visible
            // gaps and total dialog height aligned across platforms.
            let contentSpacing: CGFloat = compact ? 16 : 20
            let rowSpacing: CGFloat = compact ? 12 : 16
            let fieldHeight: CGFloat = compact ? 56 : 58
            let descriptionHeight: CGFloat = compact ? 16 : 18
            let actionHeight: CGFloat = compact ? 38 : 46
            let estimatedBodyHeight = contentPadding * 2 + descriptionHeight +
                contentSpacing * CGFloat(rows + 1) + CGFloat(rows) * fieldHeight +
                CGFloat(max(rows - 1, 0)) * rowSpacing + actionHeight
            let maximumDialogHeight = min(max(geometry.size.height - 32, 220), 520)
            let maximumBodyHeight = max(maximumDialogHeight - headerHeight, 1)
            let bodyHeight = min(max(measuredBodyHeight ?? estimatedBodyHeight, 1), maximumBodyHeight)
            let dialogHeight = headerHeight + bodyHeight
            let radius: CGFloat = compact ? 20 : 28

            ZStack {
                Color.black.opacity(0.60)
                    .ignoresSafeArea()
                    .onTapGesture(perform: dismissEditor)

                VStack(spacing: 0) {
                    header(compact: compact, height: headerHeight)

                    ScrollView(.vertical, showsIndicators: false) {
                        formBody(
                            compact: compact,
                            contentPadding: contentPadding,
                            contentSpacing: contentSpacing,
                            rowSpacing: rowSpacing,
                            fieldHeight: fieldHeight,
                            descriptionHeight: descriptionHeight,
                            actionHeight: actionHeight
                        )
                        .frame(maxWidth: .infinity)
                        .background {
                            GeometryReader { bodyGeometry in
                                Color.clear.preference(
                                    key: PlayerNamesEditorBodyHeightKey.self,
                                    value: bodyGeometry.size.height
                                )
                            }
                        }
                    }
                    .frame(height: bodyHeight)
                    .background(Color.adoWhite)
                }
                .frame(width: dialogWidth, height: dialogHeight)
                .background(Color.adoWhite)
                .clipShape(RoundedRectangle(cornerRadius: radius))
                .overlay(RoundedRectangle(cornerRadius: radius).stroke(.adoWhite, lineWidth: 2))
                .shadow(color: .black.opacity(0.28), radius: compact ? 12 : 20, y: 10)
                .scaleEffect(isVisible ? 1 : 0.94)
                .opacity(isVisible ? 1 : 0)
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
            .onPreferenceChange(PlayerNamesEditorBodyHeightKey.self) { measuredHeight in
                guard measuredHeight > 0 else { return }
                if measuredBodyHeight == nil || abs((measuredBodyHeight ?? 0) - measuredHeight) > 0.5 {
                    measuredBodyHeight = measuredHeight
                }
            }
            .onAppear {
                withAnimation(.easeOut(duration: animationDuration)) {
                    isVisible = true
                }
            }
        }
        .ignoresSafeArea()
        .accessibilityAddTraits(.isModal)
        .accessibilityIdentifier("setup-player-names-dialog")
    }

    private func formBody(
        compact: Bool,
        contentPadding: CGFloat,
        contentSpacing: CGFloat,
        rowSpacing: CGFloat,
        fieldHeight: CGFloat,
        descriptionHeight: CGFloat,
        actionHeight: CGFloat
    ) -> some View {
        let rowCount = (playerCount + 1) / 2

        return VStack(spacing: contentSpacing) {
            Text("Así aparecerán durante la partida.")
                .font(.android(size: compact ? 12 : 14, weight: .medium))
                .foregroundColor(.adoInk.opacity(0.75))
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
                .frame(height: descriptionHeight)

            ForEach(0..<rowCount, id: \.self) { row in
                HStack(spacing: rowSpacing) {
                    nameField(at: row * 2, compact: compact, height: fieldHeight)
                        .frame(maxWidth: .infinity)

                    if row * 2 + 1 < playerCount {
                        nameField(at: row * 2 + 1, compact: compact, height: fieldHeight)
                            .frame(maxWidth: .infinity)
                    } else {
                        Spacer(minLength: 0)
                    }
                }
                .frame(height: fieldHeight)
            }

            HStack(spacing: 10) {
                Spacer(minLength: 0)
                Button(action: dismissEditor) {
                    Text("CANCELAR")
                        .font(.android(size: compact ? 13 : 16, weight: .black))
                        .foregroundColor(.adoInk)
                        .padding(.horizontal, compact ? 10 : 14)
                        .padding(.vertical, compact ? 8 : 12)
                        .frame(height: actionHeight)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("multiplayer.setup.playerNames.cancel")

                Button(action: saveNames) {
                    Text("GUARDAR")
                        .font(.android(size: compact ? 13 : 16, weight: .black))
                        .foregroundColor(.adoWhite)
                        .padding(.horizontal, compact ? 12 : 16)
                        .padding(.vertical, compact ? 8 : 12)
                        .frame(height: actionHeight)
                        .background(.adoRed, in: RoundedRectangle(cornerRadius: 12))
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("multiplayer.setup.playerNames.save")
            }
            .frame(maxWidth: .infinity)
            .frame(height: actionHeight)
        }
        .padding(contentPadding)
        .frame(maxWidth: .infinity)
        .background(Color.adoWhite)
    }

    private func header(compact: Bool, height: CGFloat) -> some View {
        GeometryReader { geometry in
            ZStack {
                Color.adoRed
                Image("SetupPatternPlayers")
                    .renderingMode(.template)
                    .resizable()
                    .scaledToFill()
                    .frame(width: geometry.size.width, height: geometry.size.height)
                    .foregroundColor(.adoRedDark.opacity(0.28))
                    .clipped()
                Text("NOMBRES DE JUGADORES")
                    .font(.android(size: compact ? 18 : 22, weight: .black))
                    .foregroundColor(.adoWhite)
                    .multilineTextAlignment(.center)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                    .padding(.horizontal, compact ? 16 : 24)
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
            .clipped()
        }
        .frame(height: height)
        .clipped()
        .accessibilityAddTraits(.isHeader)
    }

    private func nameField(at index: Int, compact: Bool, height: CGFloat) -> some View {
        ZStack(alignment: .leading) {
            Color.adoWhite

            TextField("", text: nameBinding(at: index))
                .font(.android(size: 16, weight: .regular))
                .foregroundColor(.black)
                .textInputAutocapitalization(.words)
                .disableAutocorrection(true)
                .submitLabel(index == playerCount - 1 ? .done : .next)
                .focused($focusedPlayer, equals: index)
                .onSubmit {
                    focusedPlayer = index == playerCount - 1 ? nil : index + 1
                }
                .padding(.horizontal, compact ? 12 : 16)
        }
        .frame(height: height)
        .overlay {
            RoundedRectangle(cornerRadius: 4)
                .stroke(
                    focusedPlayer == index ? Color.adoRed : Color.adoRed.opacity(0.58),
                    lineWidth: 1
                )
                .allowsHitTesting(false)
        }
        .overlay(alignment: .topLeading) {
            Text("Jugador \(index + 1)")
                .font(.android(size: 12, weight: .medium))
                .foregroundColor(focusedPlayer == index ? .adoRed : .adoInk.opacity(0.72))
                .padding(.horizontal, 5)
                .background(Color.adoWhite)
                .padding(.leading, compact ? 12 : 16)
                .offset(y: -(compact ? 6 : 7))
                .allowsHitTesting(false)
        }
        .accessibilityIdentifier("multiplayer.setup.playerName.\(index + 1)")
    }

    private func nameBinding(at index: Int) -> Binding<String> {
        Binding(
            get: { draftNames[index] },
            set: { value in
                draftNames[index] = String(value.prefix(MultiplayerPlayerNamePolicy.maximumLength))
            }
        )
    }

    private var animationDuration: Double {
        switch motionProfile {
        case .full: return 0.18
        case .reduced: return 0.09
        case .off: return 0
        }
    }

    private func dismissEditor() {
        focusedPlayer = nil
        withAnimation(.easeOut(duration: animationDuration), onDismiss)
    }

    private func saveNames() {
        focusedPlayer = nil
        let names = draftNames.prefix(playerCount).enumerated().map { index, name in
            MultiplayerPlayerNamePolicy.normalized(name, playerIndex: index)
        }
        withAnimation(.easeOut(duration: animationDuration)) {
            onSave(names)
        }
    }
}

private struct PlayerNamesEditorBodyHeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 0

    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = max(value, nextValue())
    }
}
