import CoreGraphics

/// Center-relative interaction transform for the illustrated map viewport.
struct IndividualMapViewportTransform: Equatable {
    static let maximumInteractionScale: CGFloat = 8

    let viewportSize: CGSize
    let mapWorldSize: CGSize
    let containerPaddingWorld: CGFloat
    var interactionScale: CGFloat
    var translation: CGPoint

    init(
        viewportSize: CGSize,
        mapWorldSize: CGSize = CGSize(width: 19_456, height: 12_288),
        containerPaddingWorld: CGFloat = 1_780,
        interactionScale: CGFloat = 1,
        translation: CGPoint = .zero
    ) {
        let fittedRect = IndividualMapWorldTransform(
            viewportSize: viewportSize,
            mapWorldSize: mapWorldSize,
            containerPaddingWorld: containerPaddingWorld
        ).containerRect
        let minimumScale = min(
            Self.maximumInteractionScale,
            max(viewportSize.width / fittedRect.width, viewportSize.height / fittedRect.height)
        )
        let boundedScale = min(Self.maximumInteractionScale, max(minimumScale, interactionScale))
        self.viewportSize = viewportSize
        self.mapWorldSize = mapWorldSize
        self.containerPaddingWorld = containerPaddingWorld
        self.interactionScale = boundedScale
        self.translation = Self.constrainedTranslation(
            translation,
            scale: boundedScale,
            viewportSize: viewportSize,
            fitRect: fittedRect
        )
    }

    var fitTransform: IndividualMapWorldTransform {
        IndividualMapWorldTransform(
            viewportSize: viewportSize,
            mapWorldSize: mapWorldSize,
            containerPaddingWorld: containerPaddingWorld
        )
    }

    func worldToScreen(_ point: CGPoint) -> CGPoint {
        applyViewportTransform(to: fitTransform.worldToScreen(point))
    }

    func screenToWorld(_ point: CGPoint) -> CGPoint {
        let center = viewportCenter
        let untransformedPoint = CGPoint(
            x: center.x + (point.x - center.x - translation.x) / interactionScale,
            y: center.y + (point.y - center.y - translation.y) / interactionScale
        )
        return fitTransform.screenToWorld(untransformedPoint)
    }

    func panned(by delta: CGPoint) -> Self {
        Self(
            viewportSize: viewportSize,
            mapWorldSize: mapWorldSize,
            containerPaddingWorld: containerPaddingWorld,
            interactionScale: interactionScale,
            translation: boundedTranslation(
                for: interactionScale,
                proposed: CGPoint(x: translation.x + delta.x, y: translation.y + delta.y)
            )
        )
    }

    func zoomed(by factor: CGFloat, around focus: CGPoint, pan: CGPoint = .zero) -> Self {
        precondition(factor.isFinite && factor > 0)
        let newScale = min(
            Self.maximumInteractionScale,
            max(minimumInteractionScale, interactionScale * factor)
        )
        let baseFocus = fitTransform.worldToScreen(screenToWorld(focus))
        let center = viewportCenter
        let newTranslation = CGPoint(
            x: focus.x - center.x - (baseFocus.x - center.x) * newScale + pan.x,
            y: focus.y - center.y - (baseFocus.y - center.y) * newScale + pan.y
        )
        return Self(
            viewportSize: viewportSize,
            mapWorldSize: mapWorldSize,
            containerPaddingWorld: containerPaddingWorld,
            interactionScale: newScale,
            translation: boundedTranslation(for: newScale, proposed: newTranslation)
        )
    }

    var minimumInteractionScale: CGFloat {
        let fitted = fitTransform.containerRect
        return min(
            Self.maximumInteractionScale,
            max(viewportSize.width / fitted.width, viewportSize.height / fitted.height)
        )
    }

    var contentScale: CGFloat { fitTransform.scale * interactionScale }

    func resized(to size: CGSize) -> Self {
        let worldCenter = screenToWorld(viewportCenter)
        let resized = Self(viewportSize: size, mapWorldSize: mapWorldSize, containerPaddingWorld: containerPaddingWorld, interactionScale: interactionScale)
        let projectedCenter = resized.worldToScreen(worldCenter)
        return resized.panned(by: CGPoint(x: size.width / 2 - projectedCenter.x, y: size.height / 2 - projectedCenter.y))
    }

    var containerRect: CGRect {
        transformedRect(fitTransform.containerRect)
    }

    var mapRect: CGRect {
        transformedRect(fitTransform.mapRect)
    }

    func screenRect(forWorldRect rect: CGRect) -> CGRect {
        transformedRect(fitTransform.screenRect(forWorldRect: rect))
    }

    private var viewportCenter: CGPoint {
        CGPoint(x: viewportSize.width / 2, y: viewportSize.height / 2)
    }

    private func applyViewportTransform(to point: CGPoint) -> CGPoint {
        let center = viewportCenter
        return CGPoint(
            x: center.x + translation.x + (point.x - center.x) * interactionScale,
            y: center.y + translation.y + (point.y - center.y) * interactionScale
        )
    }

    private func transformedRect(_ rect: CGRect) -> CGRect {
        let origin = applyViewportTransform(to: rect.origin)
        return CGRect(
            x: origin.x,
            y: origin.y,
            width: rect.width * interactionScale,
            height: rect.height * interactionScale
        )
    }

    private func boundedTranslation(for scale: CGFloat, proposed: CGPoint) -> CGPoint {
        Self.constrainedTranslation(
            proposed,
            scale: scale,
            viewportSize: viewportSize,
            fitRect: fitTransform.containerRect
        )
    }

    private static func constrainedTranslation(
        _ proposed: CGPoint,
        scale: CGFloat,
        viewportSize: CGSize,
        fitRect: CGRect
    ) -> CGPoint {
        let center = CGPoint(x: viewportSize.width / 2, y: viewportSize.height / 2)
        let left = center.x + (fitRect.minX - center.x) * scale
        let right = center.x + (fitRect.maxX - center.x) * scale
        let top = center.y + (fitRect.minY - center.y) * scale
        let bottom = center.y + (fitRect.maxY - center.y) * scale
        return CGPoint(
            x: clamp(proposed.x, lower: viewportSize.width - right, upper: -left),
            y: clamp(proposed.y, lower: viewportSize.height - bottom, upper: -top)
        )
    }

    private static func clamp(_ value: CGFloat, lower: CGFloat, upper: CGFloat) -> CGFloat {
        guard lower <= upper else { return (lower + upper) / 2 }
        return min(upper, max(lower, value))
    }
}
