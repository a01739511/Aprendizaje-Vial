//
//  Aprendizaje_VialApp.swift
//  Aprendizaje Vial
//
//  Created by Alumno on 03/09/26.
//

import SwiftUI

final class AprendizajeVialApplicationDelegate: GDTApplicationDelegate {
    override func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        let arguments = ProcessInfo.processInfo.arguments
        if arguments.contains("--use-test-dependencies") || arguments.contains("--hold-intro-for-tests") {
            return true
        }
        return super.application(application, didFinishLaunchingWithOptions: launchOptions)
    }
}

@main
struct Aprendizaje_VialApp: App {
    private let dependencies: AppDependencies
    @UIApplicationDelegateAdaptor(AprendizajeVialApplicationDelegate.self) private var godotApplicationDelegate
    @StateObject private var composition: AppComposition

    init() {
        AndroidTypography.registerBundledFont()

        let resolvedDependencies: AppDependencies
        #if DEBUG
        let arguments = ProcessInfo.processInfo.arguments
        if arguments.contains("--hold-intro-for-tests") {
            resolvedDependencies = .heldIntro
        } else if arguments.contains("--use-test-dependencies") {
            resolvedDependencies = .test
        } else {
            resolvedDependencies = .live
        }
        #else
        resolvedDependencies = .live
        #endif

        dependencies = resolvedDependencies
        let cupGameplayHost: CupGameplayHosting
        #if DEBUG
        if arguments.contains("--use-test-dependencies") || arguments.contains("--hold-intro-for-tests") {
            cupGameplayHost = PlaceholderCupGameplayHostCoordinator(
                autoCompletesFirstRoundForTesting: arguments.contains("--use-test-dependencies") &&
                    arguments.contains("--cup-host-auto-complete-first-round")
            )
        } else {
            cupGameplayHost = GodotCupGameplayHostCoordinator()
        }
        #else
        cupGameplayHost = GodotCupGameplayHostCoordinator()
        #endif

        let gameplayHost: GameplayHosting
        #if DEBUG
        if arguments.contains("--use-test-dependencies") || arguments.contains("--hold-intro-for-tests") {
            gameplayHost = PlaceholderGameplayHostCoordinator()
        } else {
            gameplayHost = GodotIndividualGameplayHostCoordinator()
        }
        #else
        gameplayHost = GodotIndividualGameplayHostCoordinator()
        #endif

        let composition = AppComposition(
            audioSession: resolvedDependencies.makeAudioSession(),
            gameplayHost: gameplayHost,
            cupGameplayHost: cupGameplayHost
        )
        #if DEBUG
        if arguments.contains("--use-test-dependencies"),
           arguments.contains("--individual-secondary-place-popup-accessibility-fixture") {
            composition.prepareSecondaryPlaceAccessibilityFixture()
        }
        #endif
        _composition = StateObject(wrappedValue: composition)
    }

    var body: some Scene {
        WindowGroup {
            ContentView(dependencies: dependencies, composition: composition)
        }
    }
}
