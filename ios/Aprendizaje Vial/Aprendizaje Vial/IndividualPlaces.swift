import CoreGraphics
import Foundation

struct IndividualPlaceBounds: Equatable {
    let x: Int
    let y: Int
    let width: Int
    let height: Int

    var center: CGPoint {
        CGPoint(x: CGFloat(x) + CGFloat(width) / 2, y: CGFloat(y) + CGFloat(height) / 2)
    }

    var worldRect: CGRect {
        CGRect(x: x, y: y, width: width, height: height)
    }

    func contains(_ point: CGPoint) -> Bool {
        point.x >= CGFloat(x) && point.x < CGFloat(x + width) &&
            point.y >= CGFloat(y) && point.y < CGFloat(y + height)
    }
}

enum IndividualMapPlaceMarkerGeometry {
    static let worldRadius: CGFloat = 1_024 / 4 * 2.25
    static let innerRadiusRatio: CGFloat = 43.0 / 54.0
    static let numberSizeToDiameterRatio: CGFloat = 0.24

    static func contains(_ worldPoint: CGPoint, for place: IndividualPlaceDefinition) -> Bool {
        let center = place.bounds.center
        let deltaX = worldPoint.x - center.x
        let deltaY = worldPoint.y - center.y
        return deltaX * deltaX + deltaY * deltaY <= worldRadius * worldRadius
    }
}

struct IndividualPlaceLevelDefinition: Equatable {
    let level: Int
    let difficulty: String
}

struct IndividualPlaceDefinition: Identifiable, Equatable {
    let id: String
    let name: String
    let gameID: String
    let bounds: IndividualPlaceBounds
    let levels: [IndividualPlaceLevelDefinition]
}

enum IndividualPlaceManifest {
    static let places: [IndividualPlaceDefinition] = [
        IndividualPlaceDefinition(
            id: "G2",
            name: "ESCUELA",
            gameID: "cruza-calle",
            bounds: IndividualPlaceBounds(x: 9_388, y: 2_412, width: 512, height: 512),
            levels: levels()
        ),
        IndividualPlaceDefinition(
            id: "G9",
            name: "Laguna urbana",
            gameID: "puntos-calma",
            bounds: IndividualPlaceBounds(x: 2_413, y: 8_285, width: 512, height: 512),
            levels: levels()
        ),
        IndividualPlaceDefinition(
            id: "G11",
            name: "Lugar G11",
            gameID: "frena-tiempo",
            bounds: IndividualPlaceBounds(x: 14_304, y: 9_003, width: 512, height: 512),
            levels: levels()
        )
    ]

    static func place(id: String) -> IndividualPlaceDefinition? {
        places.first { $0.id == id }
    }

    private static func levels() -> [IndividualPlaceLevelDefinition] {
        (1...5).map { IndividualPlaceLevelDefinition(level: $0, difficulty: "nivel-\($0)") }
    }
}
