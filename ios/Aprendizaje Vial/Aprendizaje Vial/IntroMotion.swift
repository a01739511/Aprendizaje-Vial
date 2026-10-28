import Combine
import Foundation
import UIKit

enum MotionProfile: Equatable {
    case full
    case reduced
    case off
}

struct MotionSystemSignals: Equatable {
    let powerSaveMode: Bool
    let reduceMotionRequested: Bool

    init(powerSaveMode: Bool = false, reduceMotionRequested: Bool = false) {
        self.powerSaveMode = powerSaveMode
        self.reduceMotionRequested = reduceMotionRequested
    }
}

enum MotionProfileResolver {
    static func resolve(_ signals: MotionSystemSignals) -> MotionProfile {
        if signals.reduceMotionRequested { return .off }
        if signals.powerSaveMode { return .reduced }
        return .full
    }
}

enum AndroidMotionConsumer: String, CaseIterable {
    case destinationTransitions
    case homeCornerReentry
    case individualMapLayerReveal
    case individualPlacePopup
    case utilityPopups
    case multiplayerSelectionAndSetup
    case miniGamePlayGuidance
    case musicMuteLine
    case homeMobilityBackground
}

struct MotionTokenContract: Equatable {
    let durationMilliseconds: Int
    let distance: CGFloat

    init(durationMilliseconds: Int, distance: CGFloat = 0) {
        self.durationMilliseconds = durationMilliseconds
        self.distance = distance
    }
}

enum AndroidMotionContract {
    static let profileAwareConsumers = Set(AndroidMotionConsumer.allCases.map(\.rawValue))

    static let profileAwareTokens: [String: MotionTokenContract] = [
        "ContentFadeIn": MotionTokenContract(durationMilliseconds: 220),
        "Selection": MotionTokenContract(durationMilliseconds: 220),
        "PopupTransition": MotionTokenContract(durationMilliseconds: 150),
        "MusicMuteLine": MotionTokenContract(durationMilliseconds: 300),
        "HomeCornerReentry": MotionTokenContract(durationMilliseconds: 500, distance: 1),
        "MiniGamePlayGuidanceTransition": MotionTokenContract(durationMilliseconds: 220, distance: 32)
    ]

    static let nonAnimationTimeouts: [String: TimeInterval] = [
        "MiniGamePlayGuidanceTimeout": 2.5
    ]
}

enum MotionAnimationPolicy {
    static let fundacionAdoIntroDurationMilliseconds = 1_680
    static let godotEntryIntroDurationMilliseconds = 720
    static let godotEntryIntroPlaybackSpeed =
        Double(fundacionAdoIntroDurationMilliseconds) / Double(godotEntryIntroDurationMilliseconds)
    static let introDuration: TimeInterval = Double(fundacionAdoIntroDurationMilliseconds) / 1_000
    static let introHomeFadeDuration: TimeInterval = 0.42

    static func movesHomeBackground(profile: MotionProfile, homeVisible: Bool) -> Bool {
        homeVisible && profile != .off
    }

    static func homeCornerReentryPlan(
        profile: MotionProfile,
        isReturningHome: Bool
    ) -> HomeCornerReentryPlan {
        guard isReturningHome else {
            return HomeCornerReentryPlan(startProgress: 0, duration: 0, isImmediate: true)
        }

        switch profile {
        case .full:
            return HomeCornerReentryPlan(startProgress: 1, duration: 0.5, isImmediate: false)
        case .reduced:
            return HomeCornerReentryPlan(startProgress: 0.5, duration: 0.25, isImmediate: false)
        case .off:
            return HomeCornerReentryPlan(startProgress: 0, duration: 0, isImmediate: true)
        }
    }
}

struct HomeCornerReentryPlan: Equatable {
    let startProgress: CGFloat
    let duration: TimeInterval
    let isImmediate: Bool
}

struct IntroCanvasFit: Equatable {
    let scale: CGFloat
    let offsetX: CGFloat
    let offsetY: CGFloat
}

enum IntroCanvasLayoutPolicy {
    static let viewbox = CGSize(width: 1_920, height: 1_080)

    static func fit(width: CGFloat, height: CGFloat) -> IntroCanvasFit {
        let scale = min(width / viewbox.width, height / viewbox.height)
        return IntroCanvasFit(
            scale: scale,
            offsetX: (width - viewbox.width * scale) / 2,
            offsetY: (height - viewbox.height * scale) / 2
        )
    }
}

@MainActor
protocol IntroFrameClock: AnyObject {
    var now: TimeInterval { get }
    func start(_ onFrame: @escaping (TimeInterval) -> Void)
    func stop()
}

@MainActor
final class DisplayLinkIntroFrameClock: NSObject, IntroFrameClock {
    private var displayLink: CADisplayLink?
    private var onFrame: ((TimeInterval) -> Void)?

    var now: TimeInterval { CACurrentMediaTime() }

    func start(_ onFrame: @escaping (TimeInterval) -> Void) {
        stop()
        self.onFrame = onFrame
        let displayLink = CADisplayLink(target: self, selector: #selector(displayLinkDidFire(_:)))
        displayLink.add(to: .main, forMode: .common)
        self.displayLink = displayLink
    }

    func stop() {
        displayLink?.invalidate()
        displayLink = nil
        onFrame = nil
    }

    @objc private func displayLinkDidFire(_ displayLink: CADisplayLink) {
        onFrame?(displayLink.timestamp)
    }
}

@MainActor
final class HeldIntroFrameClock: IntroFrameClock {
    var now: TimeInterval { 0 }
    func start(_ onFrame: @escaping (TimeInterval) -> Void) {}
    func stop() {}
}

@MainActor
final class IntroPlayback: ObservableObject {
    enum Phase: Equatable {
        case idle
        case playing
        case finalWhite
        case completed
    }

    @Published private(set) var phase = Phase.idle
    @Published private(set) var elapsedTime: TimeInterval = 0

    let duration: TimeInterval
    let playbackSpeed: Double
    private let clock: IntroFrameClock
    private var startedAt: TimeInterval?
    private var completion: (() -> Void)?

    var presentsFinalWhiteFrame: Bool { phase == .finalWhite }

    init(duration: TimeInterval, playbackSpeed: Double = 1, clock: IntroFrameClock) {
        precondition(playbackSpeed.isFinite && playbackSpeed > 0)
        self.duration = max(0, duration)
        self.playbackSpeed = playbackSpeed
        self.clock = clock
    }

    func start(onFinished: @escaping () -> Void) {
        guard phase == .idle else { return }

        completion = onFinished
        startedAt = clock.now
        phase = .playing
        clock.start { [weak self] frameTime in
            self?.advance(to: frameTime)
        }
    }

    private func advance(to frameTime: TimeInterval) {
        guard phase == .playing || phase == .finalWhite,
              let startedAt else { return }

        let elapsed = max(0, frameTime - startedAt) * playbackSpeed
        guard elapsed >= duration else {
            elapsedTime = elapsed
            return
        }

        elapsedTime = duration
        if phase == .playing {
            phase = .finalWhite
            return
        }

        phase = .completed
        clock.stop()
        let finished = completion
        completion = nil
        finished?()
    }
}
