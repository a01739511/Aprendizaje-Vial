import SwiftUI
import UIKit

/// UIKit keeps the pinch centroid available on iOS 15 while SwiftUI owns map state.
struct IndividualMapGestureSurface: UIViewRepresentable {
    let state: IllustratedMapPresentationState
    let transform: IndividualMapViewportTransform
    var hitFixtureEnabled = false
    var lastHitWorldPoint: CGPoint?
    let onPan: (CGPoint) -> Void
    let onZoom: (CGFloat, CGPoint, CGPoint) -> Void
    let onTap: (CGPoint) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> MapInputView {
        let view = MapInputView()
        view.backgroundColor = .clear
        // This full-screen input layer sits above the map artwork. UIKit's
        // default isOpaque=true can otherwise let the hosting surface paint
        // over the SwiftUI content below it even with a clear background.
        view.isOpaque = false
        view.layer.isOpaque = false
        view.viewportAccessibility.accessibilityIdentifier = "individual.map.viewport"
        let pan = UIPanGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.pan(_:)))
        pan.maximumNumberOfTouches = 1
        view.addGestureRecognizer(pan)
        view.addGestureRecognizer(UIPinchGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.pinch(_:))))
        let tap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.tap(_:)))
        tap.require(toFail: pan)
        tap.delegate = context.coordinator
        view.addGestureRecognizer(tap)
        view.fixture.addTarget(context.coordinator, action: #selector(Coordinator.fixtureTap(_:)), for: .touchUpInside)
        return view
    }

    func updateUIView(_ view: MapInputView, context: Context) {
        context.coordinator.surface = self
        switch state {
        case .shell: view.viewportAccessibility.accessibilityLabel = "Abriendo mapa"
        case .contentLoading: view.viewportAccessibility.accessibilityLabel = "Cargando mapa"
        case .contentReady: view.viewportAccessibility.accessibilityLabel = "Mapa listo"
        case .contentReadyWithFallback: view.viewportAccessibility.accessibilityLabel = "Mapa listo con vista general"
        case .contentUnavailable: view.viewportAccessibility.accessibilityLabel = "Mapa no disponible"
        }
        view.viewportAccessibility.accessibilityValue = hitFixtureEnabled
            ? String(format: "%@;scale=%.4f;x=%.2f;y=%.2f", state.rawValue, transform.interactionScale, transform.translation.x, transform.translation.y)
            : state.rawValue
        view.fixture.isHidden = !hitFixtureEnabled
        view.fixture.center = transform.worldToScreen(CGPoint(x: 9_728, y: 6_144))
        view.fixture.accessibilityValue = lastHitWorldPoint.map { String(format: "%.0f,%.0f", $0.x, $0.y) } ?? "sin selección"
        view.accessibilityElements = hitFixtureEnabled ? [view.fixture, view.viewportAccessibility] : [view.viewportAccessibility]
    }

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        var surface: IndividualMapGestureSurface
        private var pinchFocus: CGPoint?

        init(_ surface: IndividualMapGestureSurface) { self.surface = surface }

        @objc func pan(_ recognizer: UIPanGestureRecognizer) {
            guard recognizer.state == .changed else { return }
            surface.onPan(recognizer.translation(in: recognizer.view))
            recognizer.setTranslation(.zero, in: recognizer.view)
        }

        @objc func pinch(_ recognizer: UIPinchGestureRecognizer) {
            let focus = recognizer.location(in: recognizer.view)
            if recognizer.state == .began { pinchFocus = focus }
            if recognizer.state == .changed {
                let previous = pinchFocus ?? focus
                surface.onZoom(recognizer.scale, previous, CGPoint(x: focus.x - previous.x, y: focus.y - previous.y))
                recognizer.scale = 1
                pinchFocus = focus
            }
            if recognizer.state == .ended || recognizer.state == .cancelled { pinchFocus = nil }
        }

        @objc func tap(_ recognizer: UITapGestureRecognizer) {
            if recognizer.state == .ended { surface.onTap(recognizer.location(in: recognizer.view)) }
        }

        @objc func fixtureTap(_ button: UIButton) { surface.onTap(button.center) }

        func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
            !(gestureRecognizer is UITapGestureRecognizer && touch.view is UIControl)
        }
    }

    final class MapInputView: UIView {
        lazy var viewportAccessibility = UIAccessibilityElement(accessibilityContainer: self)
        let fixture = UIButton(type: .custom)

        override init(frame: CGRect) {
            super.init(frame: frame)
            isAccessibilityElement = false
            fixture.frame = CGRect(x: 0, y: 0, width: 44, height: 44)
            fixture.backgroundColor = .systemPurple
            fixture.layer.cornerRadius = 22
            fixture.accessibilityIdentifier = "individual.map.gestureFixture"
            fixture.accessibilityLabel = "Marcador de prueba de gestos"
            addSubview(fixture)
        }

        required init?(coder: NSCoder) { fatalError("Map input views are created programmatically.") }

        override func layoutSubviews() {
            super.layoutSubviews()
            viewportAccessibility.accessibilityFrameInContainerSpace = bounds
        }
    }
}
