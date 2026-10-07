import SwiftUI

struct CupGameplayPlaceholderView: View {
    let currentRound: Int
    let totalRounds: Int
    let gameID: String
    let onFinish: () -> Void
    let onBack: () -> Void

    var body: some View {
        IndividualGameplayPlaceholderView(
            onFinish: onFinish,
            gameplayRoundAccessibilityValue: "Ronda \(currentRound) de \(totalRounds): \(gameID)"
        )
            .overlay(alignment: .topLeading) {
                Button(action: onBack) {
                    Label("Volver", systemImage: "chevron.left")
                }
                .buttonStyle(.borderless)
                .accessibilityIdentifier("gameplay.placeholder.back")
                .padding(20)
            }
    }
}
