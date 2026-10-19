import SwiftUI

struct GodotEmbeddedViewController: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> GDTViewController {
        if let viewController = GDTAppDelegateService.viewController {
            return viewController
        }

        let viewController = GDTViewController()
        GDTAppDelegateService.viewController = viewController
        return viewController
    }

    func updateUIViewController(_ viewController: GDTViewController, context: Context) {}
}
