import SwiftUI

struct IndividualGameplayPlaceholderView: View {
    let onFinish: () -> Void
    var gameplayRoundAccessibilityValue: String = ""

    var body: some View {
        ZStack {
            Color.white.ignoresSafeArea()

            VStack(spacing: 16) {
                Text("Gameplay")
                    .foregroundColor(.black)
                    .accessibilityIdentifier("gameplay.placeholder.title")
                    .accessibilityValue(gameplayRoundAccessibilityValue)

                Button("Finalizar gameplay", action: onFinish)
                    .buttonStyle(.borderedProminent)
                    .accessibilityIdentifier("gameplay.placeholder.finish")
            }
            .padding(24)
        }
    }
}
