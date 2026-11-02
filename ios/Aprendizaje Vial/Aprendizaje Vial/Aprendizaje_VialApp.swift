//
//  Aprendizaje_VialApp.swift
//  Aprendizaje Vial
//
//  Created by Alumno on 03/09/26.
//

import SwiftUI
import UIKit
import ObjectiveC.runtime

private enum IOSLandscapeOrientationLock {
    private static var isLocked = false
    private static let lockSelector = NSSelectorFromString("prefersInterfaceOrientationLocked")
    private static let refreshSelector = NSSelectorFromString("setNeedsUpdateOfPrefersInterfaceOrientationLocked")
    private static let lockImplementation = imp_implementationWithBlock(
        { (_: AnyObject) -> Bool in isLocked } as @convention(block) (AnyObject) -> Bool
    )

    static func install(on viewController: UIViewController) {
        guard let baseMethod = class_getInstanceMethod(UIViewController.self, lockSelector) else {
            return
        }
        let controllerClass: AnyClass = type(of: viewController)
        _ = class_replaceMethod(
            controllerClass,
            lockSelector,
            lockImplementation,
            method_getTypeEncoding(baseMethod)
        )
    }

    static func enable(on viewController: UIViewController) {
        setLocked(true, on: viewController)
    }

    static func disable(on viewController: UIViewController) {
        setLocked(false, on: viewController)
    }

    private static func setLocked(_ locked: Bool, on viewController: UIViewController) {
        guard viewController.responds(to: lockSelector) else { return }
        isLocked = locked
        if viewController.responds(to: refreshSelector) {
            viewController.perform(refreshSelector)
        }
    }
}

final class AprendizajeVialApplicationDelegate: GDTApplicationDelegate {
    private var orientationObserver: NSObjectProtocol?

    private var skipsGodotLifecycleForTests: Bool {
        let arguments = ProcessInfo.processInfo.arguments
        return arguments.contains("--use-test-dependencies") || arguments.contains("--hold-intro-for-tests")
    }

    override func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        observeLandscapeDeviceOrientation()
        if skipsGodotLifecycleForTests {
            return true
        }
        return super.application(application, didFinishLaunchingWithOptions: launchOptions)
    }

    override func sceneDidDisconnect(_ scene: UIScene) {
        guard !skipsGodotLifecycleForTests else { return }
        super.sceneDidDisconnect(scene)
    }

    override func sceneWillResignActive(_ scene: UIScene) {
        guard !skipsGodotLifecycleForTests else { return }
        super.sceneWillResignActive(scene)
    }

    override func sceneDidBecomeActive(_ scene: UIScene) {
        if let windowScene = scene as? UIWindowScene {
            requestLandscapeOrientation(for: windowScene)
        }
        guard !skipsGodotLifecycleForTests else { return }
        super.sceneDidBecomeActive(scene)
    }

    override func sceneDidEnterBackground(_ scene: UIScene) {
        guard !skipsGodotLifecycleForTests else { return }
        super.sceneDidEnterBackground(scene)
    }

    override func sceneWillEnterForeground(_ scene: UIScene) {
        guard !skipsGodotLifecycleForTests else { return }
        super.sceneWillEnterForeground(scene)
    }

    override func applicationWillResignActive(_ application: UIApplication) {
        guard !skipsGodotLifecycleForTests else { return }
        super.applicationWillResignActive(application)
    }

    override func applicationDidBecomeActive(_ application: UIApplication) {
        guard !skipsGodotLifecycleForTests else { return }
        super.applicationDidBecomeActive(application)
    }

    override func applicationDidEnterBackground(_ application: UIApplication) {
        guard !skipsGodotLifecycleForTests else { return }
        super.applicationDidEnterBackground(application)
    }

    override func applicationWillEnterForeground(_ application: UIApplication) {
        guard !skipsGodotLifecycleForTests else { return }
        super.applicationWillEnterForeground(application)
    }

    override func application(
        _ application: UIApplication,
        supportedInterfaceOrientationsFor window: UIWindow?
    ) -> UIInterfaceOrientationMask {
        .landscape
    }

    @objc(windowScene:supportedInterfaceOrientationsForWindowScene:)
    func windowScene(
        _ windowScene: UIWindowScene,
        supportedInterfaceOrientationsFor scene: UIWindowScene
    ) -> UIInterfaceOrientationMask {
        .landscape
    }

    override func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        let configuration = UISceneConfiguration(
            name: "Default Configuration",
            sessionRole: connectingSceneSession.role
        )
        configuration.delegateClass = AprendizajeVialApplicationDelegate.self
        return configuration
    }

    private func observeLandscapeDeviceOrientation() {
        guard orientationObserver == nil else { return }
        UIDevice.current.beginGeneratingDeviceOrientationNotifications()
        orientationObserver = NotificationCenter.default.addObserver(
            forName: UIDevice.orientationDidChangeNotification,
            object: UIDevice.current,
            queue: .main
        ) { [weak self] _ in
            self?.applyCurrentLandscapeDeviceOrientation()
        }
    }

    private func requestLandscapeOrientation(for scene: UIWindowScene) {
        guard let rootViewController = scene.windows.first(where: \.isKeyWindow)?.rootViewController else {
            return
        }
        IOSLandscapeOrientationLock.install(on: rootViewController)
        if isLandscapeDeviceOrientation(UIDevice.current.orientation) {
            IOSLandscapeOrientationLock.disable(on: rootViewController)
        }
        if scene.interfaceOrientation.isLandscape {
            if isPortraitDeviceOrientation(UIDevice.current.orientation) {
                IOSLandscapeOrientationLock.enable(on: rootViewController)
            }
            return
        }
        if #available(iOS 16.0, *) {
            rootViewController.setNeedsUpdateOfSupportedInterfaceOrientations()
            scene.requestGeometryUpdate(.iOS(interfaceOrientations: .landscape)) { error in
                print("[iOS] Could not request landscape orientation: \(error.localizedDescription)")
            }
            waitForLandscapeOrientation(scene, rootViewController: rootViewController, attempt: 0)
        }
    }

    private func waitForLandscapeOrientation(
        _ scene: UIWindowScene,
        rootViewController: UIViewController,
        attempt: Int
    ) {
        if scene.interfaceOrientation.isLandscape {
            if isPortraitDeviceOrientation(UIDevice.current.orientation) {
                IOSLandscapeOrientationLock.enable(on: rootViewController)
            }
            return
        }
        guard attempt < 80 else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.05) { [weak self, weak scene, weak rootViewController] in
            guard let self, let scene, let rootViewController else { return }
            self.waitForLandscapeOrientation(scene, rootViewController: rootViewController, attempt: attempt + 1)
        }
    }

    private func applyCurrentLandscapeDeviceOrientation() {
        let interfaceOrientation: UIInterfaceOrientation
        let supportedOrientations: UIInterfaceOrientationMask
        switch UIDevice.current.orientation {
        case .landscapeLeft:
            interfaceOrientation = .landscapeRight
            supportedOrientations = .landscapeRight
        case .landscapeRight:
            interfaceOrientation = .landscapeLeft
            supportedOrientations = .landscapeLeft
        case .portrait, .portraitUpsideDown:
            guard let scene = UIApplication.shared.connectedScenes
                .compactMap({ $0 as? UIWindowScene })
                .first(where: { $0.activationState == .foregroundActive }),
                  scene.interfaceOrientation.isLandscape,
                  let rootViewController = scene.windows.first(where: \.isKeyWindow)?.rootViewController else {
                return
            }
            IOSLandscapeOrientationLock.install(on: rootViewController)
            IOSLandscapeOrientationLock.enable(on: rootViewController)
            return
        default:
            return
        }

        guard let scene = UIApplication.shared.connectedScenes
            .compactMap({ $0 as? UIWindowScene })
            .first(where: { $0.activationState == .foregroundActive }),
              let rootViewController = scene.windows.first(where: \.isKeyWindow)?.rootViewController else {
            return
        }
        IOSLandscapeOrientationLock.install(on: rootViewController)
        IOSLandscapeOrientationLock.disable(on: rootViewController)
        guard scene.interfaceOrientation != interfaceOrientation else { return }

        if #available(iOS 16.0, *) {
            rootViewController.setNeedsUpdateOfSupportedInterfaceOrientations()
            scene.requestGeometryUpdate(.iOS(interfaceOrientations: supportedOrientations)) { _ in }
        }
    }

    private func isLandscapeDeviceOrientation(_ orientation: UIDeviceOrientation) -> Bool {
        orientation == .landscapeLeft || orientation == .landscapeRight
    }

    private func isPortraitDeviceOrientation(_ orientation: UIDeviceOrientation) -> Bool {
        orientation == .portrait || orientation == .portraitUpsideDown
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
