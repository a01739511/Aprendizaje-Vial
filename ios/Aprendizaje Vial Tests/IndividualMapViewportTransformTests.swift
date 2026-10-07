import CoreGraphics
import XCTest
@testable import Aprendizaje_Vial

final class IndividualMapViewportTransformTests: XCTestCase {
    func testResponsiveResizeKeepsTheCurrentWorldCenterAndHitConversions() {
        let original = IndividualMapViewportTransform(viewportSize: CGSize(width: 640, height: 360), interactionScale: 3)
            .panned(by: CGPoint(x: 100, y: -50))
        let worldCenter = original.screenToWorld(CGPoint(x: 320, y: 180))
        for size in [CGSize(width: 640, height: 360), CGSize(width: 800, height: 500), CGSize(width: 807, height: 393)] {
            let resized = original.resized(to: size)
            let result = resized.screenToWorld(CGPoint(x: size.width / 2, y: size.height / 2))
            XCTAssertEqual(result.x, worldCenter.x, accuracy: 0.001)
            XCTAssertEqual(result.y, worldCenter.y, accuracy: 0.001)
            let marker = CGPoint(x: 9_728, y: 6_144)
            let hit = resized.screenToWorld(resized.worldToScreen(marker))
            XCTAssertEqual(hit.x, marker.x, accuracy: 0.001)
            XCTAssertEqual(hit.y, marker.y, accuracy: 0.001)
        }
    }
    func testPanAppliesScreenDeltaAndKeepsWorldScreenConversionsInvertible() {
        let initial = IndividualMapViewportTransform(
            viewportSize: CGSize(width: 640, height: 360),
            interactionScale: 2
        )
        let worldPoint = CGPoint(x: 5_120, y: 4_096)
        let initialScreenPoint = initial.worldToScreen(worldPoint)
        let delta = CGPoint(x: 38, y: -21)

        let panned = initial.panned(by: delta)
        let pannedScreenPoint = panned.worldToScreen(worldPoint)
        let roundTrip = panned.screenToWorld(pannedScreenPoint)

        XCTAssertEqual(pannedScreenPoint.x - initialScreenPoint.x, delta.x, accuracy: 0.001)
        XCTAssertEqual(pannedScreenPoint.y - initialScreenPoint.y, delta.y, accuracy: 0.001)
        XCTAssertEqual(roundTrip.x, worldPoint.x, accuracy: 0.001)
        XCTAssertEqual(roundTrip.y, worldPoint.y, accuracy: 0.001)
    }

    func testPanClampsTranslationSoTheMapContainerCoversTheViewport() {
        let initial = IndividualMapViewportTransform(
            viewportSize: CGSize(width: 640, height: 360),
            interactionScale: 2
        )

        let panned = initial.panned(by: CGPoint(x: 4_000, y: -4_000))

        XCTAssertLessThanOrEqual(panned.containerRect.minX, 0)
        XCTAssertGreaterThanOrEqual(panned.containerRect.maxX, 640)
        XCTAssertLessThanOrEqual(panned.containerRect.minY, 0)
        XCTAssertGreaterThanOrEqual(panned.containerRect.maxY, 360)
    }

    func testInitialScaleCoversResponsivePhoneAndTabletViewports() {
        let sizes = [
            CGSize(width: 640, height: 360),
            CGSize(width: 800, height: 500),
            CGSize(width: 807, height: 393)
        ]

        for size in sizes {
            let transform = IndividualMapViewportTransform(viewportSize: size)
            XCTAssertLessThanOrEqual(transform.containerRect.minX, 0.001, "width=\(size.width)")
            XCTAssertGreaterThanOrEqual(transform.containerRect.maxX, size.width - 0.001, "width=\(size.width)")
            XCTAssertLessThanOrEqual(transform.containerRect.minY, 0.001, "height=\(size.height)")
            XCTAssertGreaterThanOrEqual(transform.containerRect.maxY, size.height - 0.001, "height=\(size.height)")
            XCTAssertEqual(transform.interactionScale, transform.minimumInteractionScale, accuracy: 0.001)
        }
    }

    func testPinchKeepsTheWorldPointUnderItsFocusStationary() {
        let initial = IndividualMapViewportTransform(
            viewportSize: CGSize(width: 640, height: 360),
            interactionScale: 2
        )
        let focus = CGPoint(x: 240, y: 145)
        let worldFocus = initial.screenToWorld(focus)

        let zoomed = initial.zoomed(by: 1.5, around: focus)
        let screenFocusAfterZoom = zoomed.worldToScreen(worldFocus)

        XCTAssertEqual(zoomed.interactionScale, 3, accuracy: 0.001)
        XCTAssertEqual(screenFocusAfterZoom.x, focus.x, accuracy: 0.01)
        XCTAssertEqual(screenFocusAfterZoom.y, focus.y, accuracy: 0.01)
    }

    func testPinchScaleIsClampedToTheAndroidMinimumAndMaximum() {
        let initial = IndividualMapViewportTransform(viewportSize: CGSize(width: 640, height: 360))
        let center = CGPoint(x: 320, y: 180)

        let maximum = initial.zoomed(by: 1_000, around: center)
        let minimum = maximum.zoomed(by: 0.000_001, around: center)

        XCTAssertEqual(maximum.interactionScale, 8, accuracy: 0.001)
        XCTAssertEqual(minimum.interactionScale, initial.minimumInteractionScale, accuracy: 0.001)
    }
}
