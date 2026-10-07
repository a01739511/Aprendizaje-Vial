import CoreGraphics

/// Maps city-world coordinates into the centered map rectangle in screen points.
public struct IndividualMapWorldTransform {
    public let viewportSize: CGSize
    public let mapWorldSize: CGSize
    public let containerPaddingWorld: CGFloat
    public let scale: CGFloat
    public let containerRect: CGRect
    public let mapRect: CGRect

    public init(
        viewportSize: CGSize,
        mapWorldSize: CGSize = CGSize(width: 19_456, height: 12_288),
        containerPaddingWorld: CGFloat = 1_780
    ) {
        precondition(viewportSize.width > 0 && viewportSize.height > 0)
        precondition(mapWorldSize.width > 0 && mapWorldSize.height > 0)
        precondition(containerPaddingWorld >= 0)

        let paddedWorldSize = CGSize(
            width: mapWorldSize.width + containerPaddingWorld * 2,
            height: mapWorldSize.height + containerPaddingWorld * 2
        )
        let fittedScale = min(
            viewportSize.width / paddedWorldSize.width,
            viewportSize.height / paddedWorldSize.height
        )
        let containerSize = CGSize(
            width: paddedWorldSize.width * fittedScale,
            height: paddedWorldSize.height * fittedScale
        )
        let origin = CGPoint(
            x: (viewportSize.width - containerSize.width) / 2,
            y: (viewportSize.height - containerSize.height) / 2
        )

        self.viewportSize = viewportSize
        self.mapWorldSize = mapWorldSize
        self.containerPaddingWorld = containerPaddingWorld
        self.scale = fittedScale
        self.containerRect = CGRect(origin: origin, size: containerSize)
        self.mapRect = CGRect(
            x: origin.x + containerPaddingWorld * fittedScale,
            y: origin.y + containerPaddingWorld * fittedScale,
            width: mapWorldSize.width * fittedScale,
            height: mapWorldSize.height * fittedScale
        )
    }

    public func worldToScreen(_ point: CGPoint) -> CGPoint {
        CGPoint(
            x: mapRect.minX + point.x * scale,
            y: mapRect.minY + point.y * scale
        )
    }

    public func screenToWorld(_ point: CGPoint) -> CGPoint {
        CGPoint(
            x: (point.x - mapRect.minX) / scale,
            y: (point.y - mapRect.minY) / scale
        )
    }

    public func screenRect(forWorldRect rect: CGRect) -> CGRect {
        CGRect(
            x: mapRect.minX + rect.minX * scale,
            y: mapRect.minY + rect.minY * scale,
            width: rect.width * scale,
            height: rect.height * scale
        )
    }
}
