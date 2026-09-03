import SwiftUI

/// Native SwiftUI/Canvas port of Android's IndividualMapScreen city map.
///
/// The Android source uses a fixed 1440 × 960 city coordinate system and
/// composes the network from the same road geometry on every screen size.
/// Keeping that coordinate system here makes iPhone and iPad render the same
/// map instead of drawing a different approximation per device.
struct NativeCityMapCanvas: View {
    private let cityWidth: CGFloat = 1_440
    private let cityHeight: CGFloat = 960

    @State private var mapScale: CGFloat = 1
    @State private var mapOffset: CGSize = .zero
    @GestureState private var pinchScale: CGFloat = 1
    @GestureState private var dragOffset: CGSize = .zero

    var body: some View {
        GeometryReader { geometry in
            Canvas { context, size in
                let fitScale = min(size.width / cityWidth, size.height / cityHeight)
                let scale = fitScale * mapScale * pinchScale
                let originX = (size.width - cityWidth * fitScale) / 2 + mapOffset.width + dragOffset.width
                let originY = (size.height - cityHeight * fitScale) / 2 + mapOffset.height + dragOffset.height

                context.translateBy(x: originX, y: originY)
                context.scaleBy(x: scale, y: scale)
                drawMiniCity(in: &context)
            }
            .background(Color.white)
            .contentShape(Rectangle())
            .simultaneousGesture(
                MagnificationGesture()
                    .updating($pinchScale) { value, state, _ in state = value }
                    .onEnded { value in mapScale = clamped(mapScale * value) }
            )
            .simultaneousGesture(
                DragGesture(minimumDistance: 1)
                    .updating($dragOffset) { value, state, _ in state = value.translation }
                    .onEnded { value in
                        mapOffset = CGSize(
                            width: mapOffset.width + value.translation.width,
                            height: mapOffset.height + value.translation.height
                        )
                    }
            )
        }
    }

    private func clamped(_ value: CGFloat) -> CGFloat {
        min(max(value, 0.35), 12)
    }
}

private let roadSurface = Color(red: 87 / 255, green: 82 / 255, blue: 79 / 255)
private let roadMarking = Color(red: 248 / 255, green: 244 / 255, blue: 232 / 255)
private let roadYellow = Color(red: 245 / 255, green: 213 / 255, blue: 43 / 255)

private func stroke(
    _ path: Path,
    color: Color,
    width: CGFloat,
    lineCap: CGLineCap = .butt,
    lineJoin: CGLineJoin = .miter,
    dash: [CGFloat] = [],
    in context: inout GraphicsContext
) {
    context.stroke(
        path,
        with: .color(color),
        style: StrokeStyle(lineWidth: width, lineCap: lineCap, lineJoin: lineJoin, dash: dash)
    )
}

private func straightPath(from start: CGPoint, to end: CGPoint) -> Path {
    var path = Path()
    path.move(to: start)
    path.addLine(to: end)
    return path
}

private func drawStreetSurface(_ path: Path, width: CGFloat, in context: inout GraphicsContext) {
    stroke(path, color: roadSurface, width: width, lineCap: .round, lineJoin: .round, in: &context)
}

private func drawDashedSegment(_ start: CGPoint, _ end: CGPoint, in context: inout GraphicsContext) {
    stroke(straightPath(from: start, to: end), color: roadMarking, width: 5, dash: [28, 24], in: &context)
}

private func drawDashedHorizontal(_ y: CGFloat, _ start: CGFloat, _ end: CGFloat, in context: inout GraphicsContext) {
    drawDashedSegment(CGPoint(x: start, y: y), CGPoint(x: end, y: y), in: &context)
}

private func drawDashedVertical(_ x: CGFloat, _ start: CGFloat, _ end: CGFloat, in context: inout GraphicsContext) {
    drawDashedSegment(CGPoint(x: x, y: start), CGPoint(x: x, y: end), in: &context)
}

private func drawDashedPath(_ path: Path, in context: inout GraphicsContext) {
    stroke(path, color: roadMarking, width: 5, dash: [28, 24], in: &context)
}

private func drawEdgeSegments(
    start: CGFloat,
    end: CGFloat,
    gaps: [(CGFloat, CGFloat)],
    drawSegment: (CGFloat, CGFloat) -> Void
) {
    var cursor = start
    for (gapCenter, gapHalfWidth) in gaps.sorted(by: { $0.0 < $1.0 }) {
        let gapStart = max(start, gapCenter - gapHalfWidth)
        let gapEnd = min(end, gapCenter + gapHalfWidth)
        if gapStart > cursor { drawSegment(cursor, gapStart) }
        cursor = max(cursor, gapEnd)
    }
    if cursor < end { drawSegment(cursor, end) }
}

private func drawDashedHorizontalExcluding(
    y: CGFloat,
    start: CGFloat,
    end: CGFloat,
    gaps: [(CGFloat, CGFloat)],
    in context: inout GraphicsContext
) {
    drawEdgeSegments(start: start, end: end, gaps: gaps) { a, b in
        drawDashedHorizontal(y, a, b, in: &context)
    }
}

private func drawDashedVerticalExcluding(
    x: CGFloat,
    start: CGFloat,
    end: CGFloat,
    gaps: [(CGFloat, CGFloat)],
    in context: inout GraphicsContext
) {
    drawEdgeSegments(start: start, end: end, gaps: gaps) { a, b in
        drawDashedVertical(x, a, b, in: &context)
    }
}

private func drawHorizontalEdges(
    y: CGFloat,
    start: CGFloat,
    end: CGFloat,
    halfWidth: CGFloat,
    gaps: [(CGFloat, CGFloat)],
    in context: inout GraphicsContext
) {
    drawEdgeSegments(start: start, end: end, gaps: gaps) { a, b in
        stroke(straightPath(from: CGPoint(x: a, y: y - halfWidth), to: CGPoint(x: b, y: y - halfWidth)), color: roadYellow, width: 5, in: &context)
        stroke(straightPath(from: CGPoint(x: a, y: y + halfWidth), to: CGPoint(x: b, y: y + halfWidth)), color: roadYellow, width: 5, in: &context)
    }
}

private func drawVerticalEdges(
    x: CGFloat,
    start: CGFloat,
    end: CGFloat,
    halfWidth: CGFloat,
    gaps: [(CGFloat, CGFloat)],
    in context: inout GraphicsContext
) {
    drawEdgeSegments(start: start, end: end, gaps: gaps) { a, b in
        stroke(straightPath(from: CGPoint(x: x - halfWidth, y: a), to: CGPoint(x: x - halfWidth, y: b)), color: roadYellow, width: 5, in: &context)
        stroke(straightPath(from: CGPoint(x: x + halfWidth, y: a), to: CGPoint(x: x + halfWidth, y: b)), color: roadYellow, width: 5, in: &context)
    }
}

private enum EndCapDirection {
    case left, right, up, down
}

private func drawArc(
    center: CGPoint,
    radius: CGFloat,
    start: CGFloat,
    end: CGFloat,
    clockwise: Bool,
    color: Color,
    width: CGFloat,
    dash: [CGFloat] = [],
    in context: inout GraphicsContext
) {
    var path = Path()
    path.addArc(
        center: center,
        radius: radius,
        startAngle: .degrees(Double(start)),
        endAngle: .degrees(Double(end)),
        clockwise: clockwise
    )
    stroke(path, color: color, width: width, dash: dash, in: &context)
}

private func drawRoadEndCap(_ center: CGPoint, roadWidth: CGFloat, direction: EndCapDirection, in context: inout GraphicsContext) {
    let radius = roadWidth / 2
    let start: CGFloat
    switch direction {
    case .left: start = 90
    case .right: start = 270
    case .up: start = 180
    case .down: start = 0
    }
    drawArc(center: center, radius: radius, start: start, end: start + 180, clockwise: true, color: roadYellow, width: 5, in: &context)
}

private func drawRoundaboutSurface(_ center: CGPoint, radius: CGFloat, roadWidth: CGFloat, in context: inout GraphicsContext) {
    context.fill(Path(ellipseIn: CGRect(x: center.x - radius - roadWidth / 2, y: center.y - radius - roadWidth / 2, width: (radius + roadWidth / 2) * 2, height: (radius + roadWidth / 2) * 2)), with: .color(roadSurface))
    context.fill(Path(ellipseIn: CGRect(x: center.x - radius + roadWidth / 2, y: center.y - radius + roadWidth / 2, width: (radius - roadWidth / 2) * 2, height: (radius - roadWidth / 2) * 2)), with: .color(.white))
}

private func drawRoundaboutEdges(_ center: CGPoint, radius: CGFloat, roadWidth: CGFloat, in context: inout GraphicsContext) {
    let outerRadius = radius + roadWidth / 2
    let innerRadius = radius - roadWidth / 2
    let openingFreeArcs: [(CGFloat, CGFloat)] = [(15, 75), (105, 165), (195, 255), (285, 345)]
    for (start, end) in openingFreeArcs {
        drawArc(center: center, radius: outerRadius, start: start, end: end, clockwise: true, color: roadYellow, width: 5, in: &context)
        drawArc(center: center, radius: radius, start: start, end: end, clockwise: true, color: roadMarking, width: 5, dash: [23, 20], in: &context)
        drawArc(center: center, radius: innerRadius, start: start, end: end, clockwise: true, color: roadYellow, width: 5, in: &context)
    }
}

private func drawCrosswalkOnHorizontal(_ x: CGFloat, _ y: CGFloat, roadWidth: CGFloat, barCount: Int = 5, in context: inout GraphicsContext) {
    let barWidth: CGFloat = 7
    let gap: CGFloat = 5
    let totalWidth = CGFloat(barCount) * barWidth + CGFloat(barCount - 1) * gap
    for index in 0..<barCount {
        let rect = CGRect(
            x: x - totalWidth / 2 + CGFloat(index) * (barWidth + gap),
            y: y - roadWidth / 2 + 6,
            width: barWidth,
            height: roadWidth - 14
        )
        context.fill(Path(rect), with: .color(roadMarking))
    }
}

private func drawCrosswalkOnVertical(_ x: CGFloat, _ y: CGFloat, roadWidth: CGFloat, barCount: Int = 5, in context: inout GraphicsContext) {
    let barHeight: CGFloat = 7
    let gap: CGFloat = 5
    let totalHeight = CGFloat(barCount) * barHeight + CGFloat(barCount - 1) * gap
    for index in 0..<barCount {
        let rect = CGRect(
            x: x - roadWidth / 2 + 6,
            y: y - totalHeight / 2 + CGFloat(index) * (barHeight + gap),
            width: roadWidth - 14,
            height: barHeight
        )
        context.fill(Path(rect), with: .color(roadMarking))
    }
}

private func drawStopBar(_ x: CGFloat, _ y: CGFloat, horizontal: Bool, roadWidth: CGFloat = 58, in context: inout GraphicsContext) {
    let rect: CGRect
    if horizontal {
        rect = CGRect(x: x - roadWidth / 2, y: y - 4, width: roadWidth, height: 8)
    } else {
        rect = CGRect(x: x - 4, y: y - roadWidth / 2, width: 8, height: roadWidth)
    }
    context.fill(Path(rect), with: .color(roadMarking))
}

private enum ArrowDirection {
    case up, down, left, right, downLeft, downRight
}

private func arrowVector(_ direction: ArrowDirection) -> CGPoint {
    switch direction {
    case .up: return CGPoint(x: 0, y: -1)
    case .down: return CGPoint(x: 0, y: 1)
    case .left: return CGPoint(x: -1, y: 0)
    case .right: return CGPoint(x: 1, y: 0)
    case .downLeft: return CGPoint(x: -0.7, y: 0.7)
    case .downRight: return CGPoint(x: 0.7, y: 0.7)
    }
}

private func pointAdding(_ lhs: CGPoint, _ rhs: CGPoint) -> CGPoint {
    CGPoint(x: lhs.x + rhs.x, y: lhs.y + rhs.y)
}

private func pointMultiplying(_ point: CGPoint, by scalar: CGFloat) -> CGPoint {
    CGPoint(x: point.x * scalar, y: point.y * scalar)
}

private func drawDirectionalArrow(_ center: CGPoint, direction: ArrowDirection, in context: inout GraphicsContext) {
    let vector = arrowVector(direction)
    let perpendicular = CGPoint(x: -vector.y, y: vector.x)
    let tip = pointAdding(center, pointMultiplying(vector, by: 28))
    let tail = pointAdding(center, pointMultiplying(vector, by: -22))
    stroke(straightPath(from: tail, to: tip), color: roadMarking, width: 7, lineCap: .round, in: &context)
    stroke(straightPath(from: tip, to: pointAdding(pointAdding(tip, pointMultiplying(vector, by: -14)), pointMultiplying(perpendicular, by: 11))), color: roadMarking, width: 7, lineCap: .round, in: &context)
    stroke(straightPath(from: tip, to: pointAdding(pointAdding(tip, pointMultiplying(vector, by: -14)), pointMultiplying(perpendicular, by: -11))), color: roadMarking, width: 7, lineCap: .round, in: &context)
}

private func drawYieldTriangles(_ center: CGPoint, pointing: ArrowDirection, in context: inout GraphicsContext) {
    let direction = arrowVector(pointing)
    let perpendicular = CGPoint(x: -direction.y, y: direction.x)
    let tip = pointAdding(center, pointMultiplying(direction, by: 22))
    let base = pointAdding(center, pointMultiplying(direction, by: -18))
    var triangle = Path()
    triangle.move(to: tip)
    triangle.addLine(to: pointAdding(base, pointMultiplying(perpendicular, by: 20)))
    triangle.addLine(to: pointAdding(base, pointMultiplying(perpendicular, by: -20)))
    triangle.closeSubpath()
    stroke(triangle, color: roadMarking, width: 5, lineJoin: .round, in: &context)
}

private func drawMiniCity(in context: inout GraphicsContext) {
    let g: CGFloat = 60
    let roadWidth = g * 0.72
    let halfRoad = roadWidth / 2
    let left: CGFloat = -40
    let right: CGFloat = 1_440 + 40
    let top: CGFloat = -40
    let bottom: CGFloat = 960 + 40
    let roundaboutCenter = CGPoint(x: 12 * g, y: 8 * g)
    let roundaboutRadius: CGFloat = 56
    let roundaboutOuter = roundaboutRadius + halfRoad

    drawStreetSurface(straightPath(from: CGPoint(x: left, y: 3 * g), to: CGPoint(x: right, y: 3 * g)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: left, y: 13 * g), to: CGPoint(x: right, y: 13 * g)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: 3 * g, y: top), to: CGPoint(x: 3 * g, y: bottom)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: 7 * g, y: top), to: CGPoint(x: 7 * g, y: bottom)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: 17 * g, y: top), to: CGPoint(x: 17 * g, y: bottom)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: 21 * g, y: top), to: CGPoint(x: 21 * g, y: bottom)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: left, y: 8 * g), to: CGPoint(x: roundaboutCenter.x - roundaboutOuter, y: 8 * g)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: roundaboutCenter.x + roundaboutOuter, y: 8 * g), to: CGPoint(x: right, y: 8 * g)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: 12 * g, y: top), to: CGPoint(x: 12 * g, y: roundaboutCenter.y - roundaboutOuter)), width: roadWidth, in: &context)
    drawStreetSurface(straightPath(from: CGPoint(x: 12 * g, y: roundaboutCenter.y + roundaboutOuter), to: CGPoint(x: 12 * g, y: bottom)), width: roadWidth, in: &context)

    var northWest = Path()
    northWest.move(to: CGPoint(x: 7 * g, y: 5 * g))
    northWest.addLine(to: CGPoint(x: 5.5 * g, y: 5 * g))
    northWest.addArc(center: CGPoint(x: 5.5 * g, y: 4.5 * g), radius: 0.5 * g, startAngle: .degrees(90), endAngle: .degrees(180), clockwise: true)
    northWest.addLine(to: CGPoint(x: 5 * g, y: 4.15 * g))

    var northEast = Path()
    northEast.move(to: CGPoint(x: 17 * g, y: 5 * g))
    northEast.addLine(to: CGPoint(x: 18.5 * g, y: 5 * g))
    northEast.addArc(center: CGPoint(x: 18.5 * g, y: 4.5 * g), radius: 0.5 * g, startAngle: .degrees(90), endAngle: .degrees(0), clockwise: false)
    northEast.addLine(to: CGPoint(x: 19 * g, y: 4.15 * g))

    var southWest = Path()
    southWest.move(to: CGPoint(x: 7 * g, y: 11 * g))
    southWest.addLine(to: CGPoint(x: 5.5 * g, y: 11 * g))
    southWest.addArc(center: CGPoint(x: 5.5 * g, y: 11.5 * g), radius: 0.5 * g, startAngle: .degrees(270), endAngle: .degrees(180), clockwise: false)
    southWest.addLine(to: CGPoint(x: 5 * g, y: 11.85 * g))

    var southEast = Path()
    southEast.move(to: CGPoint(x: 17 * g, y: 11 * g))
    southEast.addLine(to: CGPoint(x: 18.5 * g, y: 11 * g))
    southEast.addArc(center: CGPoint(x: 18.5 * g, y: 11.5 * g), radius: 0.5 * g, startAngle: .degrees(270), endAngle: .degrees(360), clockwise: true)
    southEast.addLine(to: CGPoint(x: 19 * g, y: 11.85 * g))

    for path in [northWest, northEast, southWest, southEast] {
        drawStreetSurface(path, width: roadWidth, in: &context)
        stroke(path, color: roadYellow, width: roadWidth + 10, lineCap: .butt, lineJoin: .round, in: &context)
        stroke(path, color: roadSurface, width: roadWidth, lineCap: .round, lineJoin: .round, in: &context)
        drawDashedPath(path, in: &context)
    }
    drawRoadEndCap(CGPoint(x: 5 * g, y: 4.15 * g), roadWidth: roadWidth + 10, direction: .up, in: &context)
    drawRoadEndCap(CGPoint(x: 19 * g, y: 4.15 * g), roadWidth: roadWidth + 10, direction: .up, in: &context)
    drawRoadEndCap(CGPoint(x: 5 * g, y: 11.85 * g), roadWidth: roadWidth + 10, direction: .down, in: &context)
    drawRoadEndCap(CGPoint(x: 19 * g, y: 11.85 * g), roadWidth: roadWidth + 10, direction: .down, in: &context)

    drawRoundaboutSurface(roundaboutCenter, radius: roundaboutRadius, roadWidth: roadWidth, in: &context)

    let collectorGaps: [(CGFloat, CGFloat)] = [(3 * g, halfRoad), (7 * g, halfRoad), (12 * g, halfRoad), (17 * g, halfRoad), (21 * g, halfRoad)]
    let centralGaps: [(CGFloat, CGFloat)] = [(3 * g, halfRoad), (7 * g, halfRoad), (17 * g, halfRoad), (21 * g, halfRoad)]

    drawDashedHorizontalExcluding(y: 3 * g, start: left, end: right, gaps: collectorGaps, in: &context)
    drawDashedHorizontalExcluding(y: 13 * g, start: left, end: right, gaps: collectorGaps, in: &context)
    drawDashedHorizontalExcluding(y: 8 * g, start: left, end: roundaboutCenter.x - roundaboutOuter, gaps: centralGaps, in: &context)
    drawDashedHorizontalExcluding(y: 8 * g, start: roundaboutCenter.x + roundaboutOuter, end: right, gaps: centralGaps, in: &context)
    drawDashedVerticalExcluding(x: 3 * g, start: top, end: bottom, gaps: [(3 * g, halfRoad), (8 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawDashedVerticalExcluding(x: 7 * g, start: top, end: bottom, gaps: [(3 * g, halfRoad), (5 * g, halfRoad), (8 * g, halfRoad), (11 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawDashedVerticalExcluding(x: 17 * g, start: top, end: bottom, gaps: [(3 * g, halfRoad), (5 * g, halfRoad), (8 * g, halfRoad), (11 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawDashedVerticalExcluding(x: 21 * g, start: top, end: bottom, gaps: [(3 * g, halfRoad), (8 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawDashedVerticalExcluding(x: 12 * g, start: top, end: roundaboutCenter.y - roundaboutOuter, gaps: [(3 * g, halfRoad)], in: &context)
    drawDashedVerticalExcluding(x: 12 * g, start: roundaboutCenter.y + roundaboutOuter, end: bottom, gaps: [(13 * g, halfRoad)], in: &context)

    drawHorizontalEdges(y: 3 * g, start: left, end: right, halfWidth: halfRoad, gaps: collectorGaps, in: &context)
    drawHorizontalEdges(y: 13 * g, start: left, end: right, halfWidth: halfRoad, gaps: collectorGaps, in: &context)
    drawHorizontalEdges(y: 8 * g, start: left, end: roundaboutCenter.x - roundaboutOuter, halfWidth: halfRoad, gaps: [(3 * g, halfRoad), (7 * g, halfRoad)], in: &context)
    drawHorizontalEdges(y: 8 * g, start: roundaboutCenter.x + roundaboutOuter, end: right, halfWidth: halfRoad, gaps: [(17 * g, halfRoad), (21 * g, halfRoad)], in: &context)
    drawVerticalEdges(x: 3 * g, start: top, end: bottom, halfWidth: halfRoad, gaps: [(3 * g, halfRoad), (8 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawVerticalEdges(x: 7 * g, start: top, end: bottom, halfWidth: halfRoad, gaps: [(3 * g, halfRoad), (5 * g, halfRoad), (8 * g, halfRoad), (11 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawVerticalEdges(x: 17 * g, start: top, end: bottom, halfWidth: halfRoad, gaps: [(3 * g, halfRoad), (5 * g, halfRoad), (8 * g, halfRoad), (11 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawVerticalEdges(x: 21 * g, start: top, end: bottom, halfWidth: halfRoad, gaps: [(3 * g, halfRoad), (8 * g, halfRoad), (13 * g, halfRoad)], in: &context)
    drawVerticalEdges(x: 12 * g, start: top, end: roundaboutCenter.y - roundaboutOuter, halfWidth: halfRoad, gaps: [(3 * g, halfRoad)], in: &context)
    drawVerticalEdges(x: 12 * g, start: roundaboutCenter.y + roundaboutOuter, end: bottom, halfWidth: halfRoad, gaps: [(13 * g, halfRoad)], in: &context)

    drawRoundaboutEdges(roundaboutCenter, radius: roundaboutRadius, roadWidth: roadWidth, in: &context)

    for (startX, endX, y) in [(7 * g, 7 * g - 32, 5 * g), (17 * g, 17 * g + 32, 5 * g), (7 * g, 7 * g - 32, 11 * g), (17 * g, 17 * g + 32, 11 * g)] {
        drawStreetSurface(straightPath(from: CGPoint(x: startX, y: y), to: CGPoint(x: endX, y: y)), width: roadWidth + 10, in: &context)
    }

    drawCrosswalkOnHorizontal(12 * g - 92, 3 * g, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnHorizontal(12 * g + 92, 3 * g, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnVertical(12 * g, 3 * g - 54, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnVertical(12 * g, 3 * g + 54, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnHorizontal(7 * g, 8 * g, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnHorizontal(17 * g, 8 * g, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnHorizontal(roundaboutCenter.x - roundaboutOuter - 72, roundaboutCenter.y, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnHorizontal(roundaboutCenter.x + roundaboutOuter + 72, roundaboutCenter.y, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnVertical(roundaboutCenter.x, roundaboutCenter.y - roundaboutOuter - 72, roadWidth: roadWidth, barCount: 4, in: &context)
    drawCrosswalkOnVertical(roundaboutCenter.x, roundaboutCenter.y + roundaboutOuter + 72, roadWidth: roadWidth, barCount: 4, in: &context)

    drawStopBar(7 * g - 42, 5 * g, horizontal: false, roadWidth: roadWidth, in: &context)
    drawStopBar(17 * g + 42, 5 * g, horizontal: false, roadWidth: roadWidth, in: &context)
    drawStopBar(7 * g - 42, 11 * g, horizontal: false, roadWidth: roadWidth, in: &context)
    drawStopBar(17 * g + 42, 11 * g, horizontal: false, roadWidth: roadWidth, in: &context)
    drawYieldTriangles(CGPoint(x: roundaboutCenter.x - roundaboutOuter - 24, y: roundaboutCenter.y), pointing: .right, in: &context)
    drawYieldTriangles(CGPoint(x: roundaboutCenter.x + roundaboutOuter + 24, y: roundaboutCenter.y), pointing: .left, in: &context)
    drawYieldTriangles(CGPoint(x: roundaboutCenter.x, y: roundaboutCenter.y - roundaboutOuter - 24), pointing: .down, in: &context)
    drawYieldTriangles(CGPoint(x: roundaboutCenter.x, y: roundaboutCenter.y + roundaboutOuter + 24), pointing: .up, in: &context)
    drawDirectionalArrow(CGPoint(x: 230, y: 3 * g), direction: .right, in: &context)
    drawDirectionalArrow(CGPoint(x: 12 * g, y: 14.2 * g), direction: .up, in: &context)
    drawDirectionalArrow(CGPoint(x: 21 * g - 70, y: 13 * g), direction: .left, in: &context)
}
