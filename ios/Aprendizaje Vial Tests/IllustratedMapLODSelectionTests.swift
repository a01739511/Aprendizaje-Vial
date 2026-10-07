import XCTest
@testable import Aprendizaje_Vial

final class IllustratedMapLODSelectionTests: XCTestCase {
    func testLodSelectionUsesPackagedPixelDensityAndManifestBounds() {
        var selector = IllustratedMapLODSelector()
        let cases: [(scale: Double, lod: Int)] = [
            (0.015, -4),
            (0.0625, -3),
            (0.125, -2),
            (0.25, -1),
            (0.5, 0),
            (2.0, 0)
        ]

        for item in cases {
            XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: item.scale), item.lod)
        }
    }

    func testLodHysteresisPreventsBoundaryFlappingAndMovesOnlyOneLevelAtATime() {
        var selector = IllustratedMapLODSelector()

        XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: 0.03), -4)
        XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: 0.032), -4)
        XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: 0.035), -3)
        XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: 0.5), -2)
        XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: 0.5), -1)
        XCTAssertEqual(selector.select(screenPixelsPerWorldUnit: 0.5), 0)
    }
}
