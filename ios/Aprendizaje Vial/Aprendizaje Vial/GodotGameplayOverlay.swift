import SwiftUI

struct GodotGameplayOverlay: View {
    @ObservedObject private var runtimeStatus = GodotGameplayRuntimeStatus.shared
    var onBack: () -> Void

    var body: some View {
        Group {
            if let message = runtimeStatus.state.message {
                VStack(spacing: 16) {
                    Text(message)
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 16)
                        .background(.black.opacity(0.62), in: Capsule())
                        .accessibilityIdentifier("gameplay.godot.status")
                    Button("Volver", action: onBack)
                        .accessibilityIdentifier("gameplay.godot.error.back")
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(runtimeStatus.state == .unavailable)
    }
}

#if DEBUG
struct GodotRuntimeStateProbe: View {
    @ObservedObject private var status = GodotGameplayRuntimeStatus.shared
    var body: some View {
        Text(String(describing: status.state))
            .font(.system(size: 1))
            .foregroundStyle(.clear)
            .accessibilityIdentifier("gameplay.godot.runtime-state")
    }
}
#endif
