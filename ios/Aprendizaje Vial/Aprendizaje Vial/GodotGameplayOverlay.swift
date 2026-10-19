import SwiftUI

struct GodotGameplayOverlay: View {
    @ObservedObject private var runtimeStatus = GodotGameplayRuntimeStatus.shared

    var body: some View {
        Group {
            if let message = runtimeStatus.state.message {
                Text(message)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 24)
                    .padding(.vertical, 16)
                    .background(.black.opacity(0.62), in: Capsule())
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .allowsHitTesting(false)
                    .accessibilityIdentifier("gameplay.godot.status")
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }
}
