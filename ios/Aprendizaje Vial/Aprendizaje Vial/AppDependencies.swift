import Foundation
import UIKit

struct AppDependencies {
    let introCompletionDelay: TimeInterval
    let holdsIntroForUITests: Bool
    let usesPlaceholderGameplayHost: Bool
    let signalHomeActionSFX: () -> Void
    let makeAudioSession: @MainActor () -> AudioSessionController
    let launchExternalURL: (URL, @escaping (Bool) -> Void) -> Void
    let nextMiniGameSeed: () -> UInt64

    static let live = AppDependencies(
        introCompletionDelay: MotionAnimationPolicy.introDuration,
        holdsIntroForUITests: false,
        usesPlaceholderGameplayHost: false,
        signalHomeActionSFX: {},
        makeAudioSession: { .live() },
        launchExternalURL: { url, completion in
            UIApplication.shared.open(url, options: [:], completionHandler: completion)
        },
        nextMiniGameSeed: { UInt64.random(in: UInt64.min...UInt64.max) }
    )
    static let test = AppDependencies(
        introCompletionDelay: 0,
        holdsIntroForUITests: false,
        usesPlaceholderGameplayHost: true,
        signalHomeActionSFX: {},
        makeAudioSession: { @MainActor in Self.silentAudioSession() },
        launchExternalURL: { _, completion in completion(false) },
        nextMiniGameSeed: { 42 }
    )
    static let heldIntro = AppDependencies(
        introCompletionDelay: MotionAnimationPolicy.introDuration,
        holdsIntroForUITests: true,
        usesPlaceholderGameplayHost: true,
        signalHomeActionSFX: {},
        makeAudioSession: { @MainActor in Self.silentAudioSession() },
        launchExternalURL: { _, completion in completion(false) },
        nextMiniGameSeed: { 42 }
    )

    private static func silentAudioSession() -> AudioSessionController {
        let resources = AudioResourceCatalog(bundle: .main)
        return AudioSessionController(
            playlist: resources.playlist,
            output: SilentSessionAudioOutput()
        )
    }
}

enum FundacionAdoInfoLinkContract {
    static let canonicalURL = URL(string: "https://www.fundacionado.org/")!
    static let browserUnavailableMessage =
        "No hay un navegador disponible para abrir el sitio de Fundación ADO."

    static func open(
        using launcher: (URL, @escaping (Bool) -> Void) -> Void,
        onResult: @escaping (String?) -> Void
    ) {
        launcher(canonicalURL) { opened in
            onResult(opened ? nil : browserUnavailableMessage)
        }
    }
}
