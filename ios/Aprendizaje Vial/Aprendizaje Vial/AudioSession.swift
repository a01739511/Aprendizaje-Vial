import AVFoundation
import Combine
import Foundation

enum AudioDestination: Equatable {
    case intro
    case home
    case multiplayerSetup
    case miniGames
    case store
    case individualMap
    case individualGameplay
    case cupGameplay

    var allowsMusic: Bool {
        switch self {
        case .home, .multiplayerSetup, .miniGames, .store, .individualMap:
            return true
        case .intro, .individualGameplay, .cupGameplay:
            return false
        }
    }
}

enum AudioSFX: CaseIterable {
    case navigate
    case back
    case confirm
    case start
    case toggle
    case cancel
    case result
}

struct MusicMuteTransitionPlan: Equatable {
    let startProgress: CGFloat
    let targetProgress: CGFloat
    let durationMilliseconds: Int
    let isImmediate: Bool
}

enum MusicMuteTransitionPolicy {
    static func plan(
        profile: MotionProfile,
        musicEnabled: Bool,
        currentProgress: CGFloat
    ) -> MusicMuteTransitionPlan {
        let target: CGFloat = musicEnabled ? 0 : 1
        guard profile != .off else {
            return MusicMuteTransitionPlan(
                startProgress: target,
                targetProgress: target,
                durationMilliseconds: 0,
                isImmediate: true
            )
        }

        let distance = abs(target - currentProgress)
        guard distance > 0 else {
            return MusicMuteTransitionPlan(
                startProgress: currentProgress,
                targetProgress: target,
                durationMilliseconds: 0,
                isImmediate: true
            )
        }

        let fullDuration = profile == .full ? 300 : 150
        return MusicMuteTransitionPlan(
            startProgress: currentProgress,
            targetProgress: target,
            durationMilliseconds: max(1, Int((CGFloat(fullDuration) * distance).rounded())),
            isImmediate: false
        )
    }
}

struct AudioTrack: Equatable {
    let id: String
    let resourceURL: URL?
}

struct AudioPlaylist {
    let tracks: [AudioTrack]
    let seed: Int64

    init(tracks: [AudioTrack], seed: Int64) {
        self.tracks = tracks
        self.seed = seed
    }

    func track() -> AudioTrack? { tracks.first }
}

struct AudioResourceCatalog {
    static let musicFilename = "stroll_through_the_grand_plaza"
    static let sfxFilename = "button_press"

    let bundle: Bundle
    private let resolvedMusicURL: URL?
    private let resolvedSFXURL: URL?
    private let usesResolvedURLs: Bool

    init(bundle: Bundle = .main) {
        self.bundle = bundle
        resolvedMusicURL = nil
        resolvedSFXURL = nil
        usesResolvedURLs = false
    }

    init(musicURL: URL?, sfxURL: URL?) {
        bundle = .main
        resolvedMusicURL = musicURL
        resolvedSFXURL = sfxURL
        usesResolvedURLs = true
    }

    var musicURL: URL? {
        usesResolvedURLs ? resolvedMusicURL : bundle.url(forResource: Self.musicFilename, withExtension: "mp3")
    }

    var sfxURL: URL? {
        usesResolvedURLs ? resolvedSFXURL : bundle.url(forResource: Self.sfxFilename, withExtension: "wav")
    }

    var playlist: AudioPlaylist {
        AudioPlaylist(
            tracks: [AudioTrack(id: Self.musicFilename, resourceURL: musicURL)],
            seed: 0
        )
    }
}

protocol SessionAudioOutput: AnyObject {
    func playMusic(_ track: AudioTrack, at positionMilliseconds: Int64) -> Bool
    func resumeMusic(_ track: AudioTrack, at positionMilliseconds: Int64) -> Bool
    func pauseMusic() -> Int64
    func setMusicVolume(_ normalizedVolume: Float)
    func playSFX(_ effect: AudioSFX)
    func setMusicCompletionHandler(_ handler: @escaping () -> Void)
    func releaseResources()
}

final class SilentSessionAudioOutput: SessionAudioOutput {
    func playMusic(_ track: AudioTrack, at positionMilliseconds: Int64) -> Bool { true }
    func resumeMusic(_ track: AudioTrack, at positionMilliseconds: Int64) -> Bool { true }
    func pauseMusic() -> Int64 { 0 }
    func setMusicVolume(_ normalizedVolume: Float) {}
    func playSFX(_ effect: AudioSFX) {}
    func setMusicCompletionHandler(_ handler: @escaping () -> Void) {}
    func releaseResources() {}
}

protocol AudioMuteTransitionDriver: AnyObject {
    func start(_ onTick: @escaping (Int) -> Void)
    func stop()
}

final class TimerAudioMuteTransitionDriver: AudioMuteTransitionDriver {
    private var timer: Timer?
    private var lastTick = Date()

    func start(_ onTick: @escaping (Int) -> Void) {
        stop()
        lastTick = Date()
        timer = Timer.scheduledTimer(withTimeInterval: 1.0 / 60.0, repeats: true) { [weak self] _ in
            guard let self else { return }
            let now = Date()
            let elapsed = max(1, Int((now.timeIntervalSince(self.lastTick) * 1_000).rounded()))
            self.lastTick = now
            onTick(elapsed)
        }
        if let timer { RunLoop.main.add(timer, forMode: .common) }
    }

    func stop() {
        timer?.invalidate()
        timer = nil
    }
}

final class AudioSessionController: ObservableObject {
    @Published private(set) var destination: AudioDestination = .intro
    @Published private(set) var musicEnabled = true
    @Published private(set) var isPlaying = false
    @Published private(set) var currentPositionMilliseconds: Int64 = 0
    @Published private(set) var muteProgress: CGFloat = 0
    @Published private(set) var muteTargetProgress: CGFloat = 0
    @Published private(set) var muteTransitionDurationMilliseconds = 0

    private let playlist: AudioPlaylist
    private let output: SessionAudioOutput
    private let transitionDriver: AudioMuteTransitionDriver
    private let platformTransitionDriver: AudioMuteTransitionDriver = TimerAudioMuteTransitionDriver()
    private var currentTrack: AudioTrack?
    private var startedAfterIntro = false
    private var lifecycleResumed = false
    private var interruptionActive = false
    private var interruptionResumeSuppressed = false
    private var trackPaused = false
    private var closed = false
    private var animationProfile: MotionProfile = .full
    private var muteTransitionStart: CGFloat = 0
    private var muteTransitionElapsedMilliseconds = 0
    private var platformTransitionProgress: CGFloat = 0
    private var platformTransitionStart: CGFloat = 0
    private var platformTransitionTarget: CGFloat = 0
    private var platformTransitionDurationMilliseconds = 0
    private var platformTransitionElapsedMilliseconds = 0

    init(
        playlist: AudioPlaylist,
        output: SessionAudioOutput,
        transitionDriver: AudioMuteTransitionDriver = TimerAudioMuteTransitionDriver()
    ) {
        self.playlist = playlist
        self.output = output
        self.transitionDriver = transitionDriver
        output.setMusicCompletionHandler { [weak self] in self?.musicDidFinish() }
    }

    deinit {
        transitionDriver.stop()
        platformTransitionDriver.stop()
        if !closed { output.releaseResources() }
    }

    static func live(bundle: Bundle = .main) -> AudioSessionController {
        let resources = AudioResourceCatalog(bundle: bundle)
        return AudioSessionController(
            playlist: resources.playlist,
            output: AVFoundationSessionAudioOutput(resources: resources)
        )
    }

    func startAfterIntro() {
        guard !closed else { return }
        startedAfterIntro = true
        if destination == .intro { destination = .home }
        reconcile()
    }

    func setDestination(_ destination: AudioDestination) {
        guard !closed else { return }
        guard self.destination != destination else {
            reconcile()
            return
        }
        let wasInGameplay = self.destination == .individualGameplay || self.destination == .cupGameplay
        let isInGameplay = destination == .individualGameplay || destination == .cupGameplay
        if wasInGameplay && !isInGameplay {
            pauseCurrentTrack()
            currentPositionMilliseconds = 0
            trackPaused = false
        }
        self.destination = destination
        reconcile()
    }

    func onLifecycleResumed() {
        guard !closed else { return }
        lifecycleResumed = true
        reconcile()
    }

    func onLifecyclePaused() {
        guard !closed else { return }
        lifecycleResumed = false
        pauseCurrentTrack()
    }

    func onAudioInterruptionBegan() {
        guard !closed else { return }
        interruptionActive = true
        interruptionResumeSuppressed = false
        pauseCurrentTrack()
    }

    func onAudioInterruptionEnded(shouldResume: Bool) {
        guard !closed else { return }
        interruptionActive = false
        interruptionResumeSuppressed = !shouldResume
        reconcile()
    }

    func setMusicEnabled(_ enabled: Bool) {
        setMusicEnabled(enabled, animationProfile: animationProfile)
    }

    func setMusicEnabled(_ enabled: Bool, animationProfile: MotionProfile) {
        guard !closed else { return }
        self.animationProfile = animationProfile
        guard musicEnabled != enabled else { return }
        musicEnabled = enabled
        retargetMuteTransition()
        if enabled, interruptionResumeSuppressed {
            interruptionResumeSuppressed = false
            reconcile()
        }
    }

    func setAnimationProfile(_ profile: MotionProfile) {
        guard !closed, animationProfile != profile else { return }
        animationProfile = profile
        retargetMuteTransition()
    }

    func setPlatformTransitionProgress(_ target: CGFloat, durationMilliseconds: Int = 0) {
        guard !closed else { return }
        let resolvedTarget = min(max(target, 0), 1)
        platformTransitionDriver.stop()
        platformTransitionStart = platformTransitionProgress
        platformTransitionTarget = resolvedTarget
        platformTransitionDurationMilliseconds = max(0, durationMilliseconds)
        platformTransitionElapsedMilliseconds = 0
        if platformTransitionDurationMilliseconds == 0 || platformTransitionStart == resolvedTarget {
            platformTransitionProgress = resolvedTarget
            applyMusicVolume()
            return
        }
        platformTransitionDriver.start { [weak self] elapsed in
            self?.advancePlatformTransition(byMilliseconds: elapsed)
        }
    }

    func advanceMuteTransition(byMilliseconds elapsedMilliseconds: Int) {
        guard !closed, elapsedMilliseconds >= 0,
              muteTransitionDurationMilliseconds > 0,
              muteProgress != muteTargetProgress else { return }

        muteTransitionElapsedMilliseconds = min(
            muteTransitionDurationMilliseconds,
            muteTransitionElapsedMilliseconds + elapsedMilliseconds
        )
        let fraction = CGFloat(muteTransitionElapsedMilliseconds) /
            CGFloat(muteTransitionDurationMilliseconds)
        muteProgress = muteTransitionStart +
            (muteTargetProgress - muteTransitionStart) * fraction
        applyMusicVolume()

        if muteTransitionElapsedMilliseconds == muteTransitionDurationMilliseconds {
            muteProgress = muteTargetProgress
            transitionDriver.stop()
        }
    }

    private func advancePlatformTransition(byMilliseconds elapsedMilliseconds: Int) {
        guard !closed, elapsedMilliseconds >= 0,
              platformTransitionDurationMilliseconds > 0,
              platformTransitionProgress != platformTransitionTarget else { return }

        platformTransitionElapsedMilliseconds = min(
            platformTransitionDurationMilliseconds,
            platformTransitionElapsedMilliseconds + elapsedMilliseconds
        )
        let fraction = CGFloat(platformTransitionElapsedMilliseconds) /
            CGFloat(platformTransitionDurationMilliseconds)
        platformTransitionProgress = platformTransitionStart +
            (platformTransitionTarget - platformTransitionStart) * fraction
        applyMusicVolume()

        if platformTransitionElapsedMilliseconds == platformTransitionDurationMilliseconds {
            platformTransitionProgress = platformTransitionTarget
            platformTransitionDriver.stop()
        }
    }

    func toggleMusic(animationProfile: MotionProfile) -> Bool {
        setMusicEnabled(!musicEnabled, animationProfile: animationProfile)
        return musicEnabled
    }

    private func retargetMuteTransition() {
        let plan = MusicMuteTransitionPolicy.plan(
            profile: animationProfile,
            musicEnabled: musicEnabled,
            currentProgress: muteProgress
        )
        transitionDriver.stop()
        muteTransitionStart = plan.startProgress
        muteTargetProgress = plan.targetProgress
        muteTransitionDurationMilliseconds = plan.durationMilliseconds
        muteTransitionElapsedMilliseconds = 0
        muteProgress = plan.startProgress
        if plan.isImmediate { muteProgress = plan.targetProgress }
        applyMusicVolume()

        guard !plan.isImmediate, plan.durationMilliseconds > 0 else { return }
        transitionDriver.start { [weak self] elapsed in
            self?.advanceMuteTransition(byMilliseconds: elapsed)
        }
    }

    private func applyMusicVolume() {
        let progress = Double(min(max(muteProgress, 0), 1))
        let muteVolume = Float((1 + cos(.pi * progress)) / 2)
        let transitionVolume = Float(1 - min(max(platformTransitionProgress, 0), 1))
        output.setMusicVolume(muteVolume * transitionVolume)
    }

    func playSFX(_ effect: AudioSFX) {
        guard !closed, startedAfterIntro, lifecycleResumed, !interruptionActive, musicEnabled else { return }
        output.playSFX(effect)
    }

    func close() {
        guard !closed else { return }
        transitionDriver.stop()
        platformTransitionDriver.stop()
        pauseCurrentTrack()
        closed = true
        output.releaseResources()
    }

    private var shouldPlay: Bool {
        startedAfterIntro && lifecycleResumed && !interruptionActive &&
            !interruptionResumeSuppressed && destination.allowsMusic
    }

    private func reconcile() {
        guard shouldPlay else {
            pauseCurrentTrack()
            return
        }

        guard !isPlaying else { return }
        guard let track = currentTrack ?? playlist.track() else { return }
        currentTrack = track
        applyMusicVolume()
        let started = trackPaused
            ? output.resumeMusic(track, at: currentPositionMilliseconds)
            : output.playMusic(track, at: currentPositionMilliseconds)
        isPlaying = started
        if started { trackPaused = false }
    }

    private func pauseCurrentTrack() {
        guard isPlaying else { return }
        currentPositionMilliseconds = max(0, output.pauseMusic())
        isPlaying = false
        trackPaused = true
    }

    private func musicDidFinish() {
        guard !closed, shouldPlay else { return }
        isPlaying = false
        currentPositionMilliseconds = 0
        trackPaused = false
        reconcile()
    }
}

final class AVFoundationSessionAudioOutput: NSObject, SessionAudioOutput, AVAudioPlayerDelegate {
    static let musicGain: Float = 0.6
    private static let soundEffectGain: Float = 0.82
    private static let maximumSimultaneousSoundEffects = 32

    private let resources: AudioResourceCatalog
    private let soundEffectData: Data?
    private var musicPlayer: AVAudioPlayer?
    private var musicTrackID: String?
    private var sfxPlayers: [AVAudioPlayer] = []
    private var completionHandler: () -> Void = {}
    private var normalizedMusicVolume: Float = 1
    private var audioSessionActivated = false

    init(resources: AudioResourceCatalog) {
        self.resources = resources
        soundEffectData = resources.sfxURL.flatMap { try? Data(contentsOf: $0) }
        super.init()
        if let player = makeSoundEffectPlayer() {
            sfxPlayers.append(player)
            player.prepareToPlay()
        }
    }

    func playMusic(_ track: AudioTrack, at positionMilliseconds: Int64) -> Bool {
        releaseMusicPlayer()
        guard let url = track.resourceURL else { return false }
        guard activateAudioSessionIfPossible() else { return false }

        do {
            let player = try AVAudioPlayer(contentsOf: url)
            player.delegate = self
            player.volume = normalizedMusicVolume * Self.musicGain
            player.prepareToPlay()
            if positionMilliseconds > 0 {
                player.currentTime = min(
                    TimeInterval(positionMilliseconds) / 1_000,
                    player.duration
                )
            }
            guard player.play() else { return false }
            musicPlayer = player
            musicTrackID = track.id
            return true
        } catch {
            return false
        }
    }

    func resumeMusic(_ track: AudioTrack, at positionMilliseconds: Int64) -> Bool {
        guard let player = musicPlayer, musicTrackID == track.id else {
            return playMusic(track, at: positionMilliseconds)
        }
        guard activateAudioSessionIfPossible() else { return false }
        if positionMilliseconds > 0 {
            player.currentTime = min(
                TimeInterval(positionMilliseconds) / 1_000,
                player.duration
            )
        }
        player.volume = normalizedMusicVolume * Self.musicGain
        if player.play() { return true }
        return playMusic(track, at: positionMilliseconds)
    }

    func pauseMusic() -> Int64 {
        guard let player = musicPlayer else { return 0 }
        let position = Int64(max(0, player.currentTime * 1_000))
        player.pause()
        return position
    }

    func setMusicVolume(_ normalizedVolume: Float) {
        normalizedMusicVolume = min(max(normalizedVolume, 0), 1)
        musicPlayer?.volume = normalizedMusicVolume * Self.musicGain
    }

    func playSFX(_ effect: AudioSFX) {
        guard soundEffectData != nil else { return }
        guard activateAudioSessionIfPossible() else { return }
        guard let player = sfxPlayers.first(where: { !$0.isPlaying }) ?? makeSoundEffectPlayerIfBelowLimit() else { return }
        player.currentTime = 0
        player.volume = Self.soundEffectGain
        player.prepareToPlay()
        _ = player.play()
    }

    func setMusicCompletionHandler(_ handler: @escaping () -> Void) {
        completionHandler = handler
    }

    func releaseResources() {
        releaseMusicPlayer()
        sfxPlayers.forEach { $0.stop() }
        sfxPlayers.removeAll()
        if audioSessionActivated {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            audioSessionActivated = false
        }
    }

    func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        if player === musicPlayer {
            musicPlayer = nil
            musicTrackID = nil
            completionHandler()
        }
    }

    private func makeSoundEffectPlayerIfBelowLimit() -> AVAudioPlayer? {
        guard sfxPlayers.count < Self.maximumSimultaneousSoundEffects,
              let player = makeSoundEffectPlayer() else { return nil }
        sfxPlayers.append(player)
        return player
    }

    private func makeSoundEffectPlayer() -> AVAudioPlayer? {
        guard let soundEffectData,
              let player = try? AVAudioPlayer(data: soundEffectData) else { return nil }
        player.delegate = self
        player.volume = Self.soundEffectGain
        return player
    }

    private func activateAudioSessionIfPossible() -> Bool {
        let session = AVAudioSession.sharedInstance()
        do {
            if !audioSessionActivated {
                try session.setCategory(.playback, mode: .default, options: [.mixWithOthers])
            }
            try session.setActive(true)
            audioSessionActivated = true
            return true
        } catch {
            // Missing permissions or audio hardware degrade to silent output.
            return false
        }
    }

    private func releaseMusicPlayer() {
        musicPlayer?.stop()
        musicPlayer = nil
        musicTrackID = nil
    }
}
