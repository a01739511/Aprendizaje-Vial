import ObjectiveC.runtime
import SwiftUI

// Godot copies these methods from the exact GDTViewController class to SwiftUI's root controller.
// Keep that iOS window autorotating within landscape without changing Godot's shared project setting.
private enum IOSLandscapeOrientationPolicy {
    private static let autorotationImplementation = imp_implementationWithBlock(
        { (_: AnyObject) -> Bool in true } as @convention(block) (AnyObject) -> Bool
    )
    private static let landscapeOrientationsImplementation = imp_implementationWithBlock(
        { (_: AnyObject) -> UIInterfaceOrientationMask in .landscape }
            as @convention(block) (AnyObject) -> UIInterfaceOrientationMask
    )

    private static let installationSucceeded: Bool = {
        let controllerClass: AnyClass = GDTViewController.self
        return replace(
            autorotationImplementation,
            selector: #selector(getter: UIViewController.shouldAutorotate),
            on: controllerClass
        ) && replace(
            landscapeOrientationsImplementation,
            selector: #selector(getter: UIViewController.supportedInterfaceOrientations),
            on: controllerClass
        )
    }()

    static func prepareForGodotEmbedding() {
        precondition(
            installationSucceeded,
            "Could not install the iOS landscape orientation policy on GDTViewController."
        )
    }

    private static func replace(_ implementation: IMP, selector: Selector, on targetClass: AnyClass) -> Bool {
        guard let baseMethod = class_getInstanceMethod(UIViewController.self, selector) else { return false }
        _ = class_replaceMethod(targetClass, selector, implementation, method_getTypeEncoding(baseMethod))
        guard let installedMethod = class_getInstanceMethod(targetClass, selector) else { return false }
        return method_getImplementation(installedMethod) == implementation
    }
}

struct GodotEmbeddedViewController: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> GDTViewController {
        IOSLandscapeOrientationPolicy.prepareForGodotEmbedding()
        if let viewController = GDTAppDelegateService.viewController {
            return viewController
        }

        let viewController = GDTViewController()
        GDTAppDelegateService.viewController = viewController
        return viewController
    }

    func updateUIViewController(_ viewController: GDTViewController, context: Context) {}
}
