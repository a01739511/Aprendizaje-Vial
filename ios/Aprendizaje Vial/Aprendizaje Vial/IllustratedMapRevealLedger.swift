import Foundation

/// Stable resource identities keep viewport changes from replaying a completed reveal.
struct IllustratedMapRevealLedger {
    private var firstAppearance: [String: TimeInterval] = [:]

    mutating func publish(_ keys: Set<String>, at time: TimeInterval) {
        for key in keys where firstAppearance[key] == nil { firstAppearance[key] = time }
    }

    func alpha(for key: String, at time: TimeInterval, profile: MotionProfile) -> Double {
        guard let start = firstAppearance[key] else { return 0 }
        let duration = Self.duration(for: profile)
        guard duration > 0 else { return 1 }
        return min(1, max(0, (time - start) / duration))
    }

    static func duration(for profile: MotionProfile) -> TimeInterval {
        let fullDuration = Double(AndroidMotionContract.profileAwareTokens["ContentFadeIn"]!.durationMilliseconds) / 1_000
        switch profile {
        case .full: return fullDuration
        case .reduced: return fullDuration / 2
        case .off: return 0
        }
    }
}

/// The image renderer samples this alpha; a profile change starts from that same clock.
struct IllustratedMapRevealPlayback {
    private let clock: () -> TimeInterval
    private var startedAt: TimeInterval
    private var startAlpha: Double
    private var duration: TimeInterval
    private var profile: MotionProfile

    init(
        initialAlpha: Double,
        profile: MotionProfile,
        clock: @escaping () -> TimeInterval = { ProcessInfo.processInfo.systemUptime }
    ) {
        self.clock = clock
        self.startedAt = clock()
        self.startAlpha = profile == .off ? 1 : initialAlpha
        self.duration = IllustratedMapRevealLedger.duration(for: profile) * (1 - initialAlpha)
        self.profile = profile
    }

    var alpha: Double {
        guard duration > 0 else { return 1 }
        let progress = min(1, max(0, (clock() - startedAt) / duration))
        return startAlpha + (1 - startAlpha) * progress
    }

    var isAnimating: Bool { alpha < 1 }

    mutating func retarget(to profile: MotionProfile) {
        guard profile != self.profile else { return }
        let visibleAlpha = alpha
        startAlpha = visibleAlpha
        startedAt = clock()
        duration = visibleAlpha < 1 ? IllustratedMapRevealLedger.duration(for: profile) : 0
        self.profile = profile
    }
}
