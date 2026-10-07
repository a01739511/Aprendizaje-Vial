import SwiftUI

enum IntroMorphLayerKind: Equatable {
    case finalArtwork
    case cleanRed
    case cleanRedCounter
    case cleanPurple
    case purpleMorphBar
}

struct IntroMorphLayer: Equatable {
    let kind: IntroMorphLayerKind
    let opacity: Double
}

struct IntroMorphFrame: Equatable {
    let layers: [IntroMorphLayer]
}

/// Produces the same overlapping artwork layers and reveal timing as Android's
/// production FundacionAdoIntroCanvas.drawAnimation implementation.
enum IntroMorphComposition {
    static func frame(atTimelineMilliseconds time: Float) -> IntroMorphFrame {
        let morph = remap(time, 644, 646)
        let exit = easeInOut(remap(time, 1_185, 1_740))
        let morphOpacity = Double(morph * (1 - exit))
        guard morphOpacity > 0 else { return IntroMorphFrame(layers: []) }

        let topStart: Float = 674
        let topEnd: Float = 930
        let bottomDuration: Float = 175
        let bottomStart = topStart + (topEnd - topStart) * inverseEaseInOut(0.75)
        let redDuration: Float = 158
        let redStart = bottomStart + bottomDuration * inverseEaseInOut(0.25)
        let redWipe = easeInOut(remap(time, redStart, redStart + redDuration))
        let counterReveal = easeInOut(remap(redWipe, 0.60, 0.80))

        return IntroMorphFrame(layers: [
            IntroMorphLayer(kind: .finalArtwork, opacity: morphOpacity),
            IntroMorphLayer(kind: .cleanRed, opacity: morphOpacity),
            IntroMorphLayer(kind: .cleanRedCounter, opacity: morphOpacity * Double(counterReveal)),
            IntroMorphLayer(kind: .cleanPurple, opacity: morphOpacity),
            IntroMorphLayer(kind: .purpleMorphBar, opacity: morphOpacity)
        ])
    }

    private static func remap(_ value: Float, _ start: Float, _ end: Float) -> Float {
        min(max((value - start) / (end - start), 0), 1)
    }

    private static func easeInOut(_ value: Float) -> Float {
        let t = min(max(value, 0), 1)
        if t < 0.5 { return 4 * t * t * t }
        return 1 - pow(-2 * t + 2, 3) / 2
    }

    private static func inverseEaseInOut(_ value: Float) -> Float {
        let p = min(max(value, 0), 1)
        if p < 0.5 { return pow(p / 4, 1.0 / 3.0) }
        return 1 - pow((1 - p) * 2, 1.0 / 3.0) / 2
    }
}

@MainActor
enum IntroMorphArtwork {
    static let cleanPurplePaths = [
        "M 295.146,60.194 L 460.194,138.835 L 452.451,155.085 L 295.146,80.133 Z",
        "M 460.194,138.835 L 295.146,202.913 L 295.146,183.604 L 453.679,122.055 Z",
        "M 460.194,138.835 L 452.451,155.085 L 453.679,122.055 Z",
        "M 295.146,183.495 L 460.194,267.961 L 451.994,283.985 L 295.146,203.715 Z",
        "M 460.194,267.961 L 295.146,344.660 L 295.146,324.811 L 452.608,251.637 Z",
        "M 460.194,267.961 L 451.994,283.985 L 452.608,251.637 Z"
    ].map(IntroSVGPathParser.parse)

    static let cleanPurpleClip = IntroSVGPathParser.parse(
        "M 295.146,60.194 L 460.194,138.835 L 295.146,202.913 Z " +
        "M 295.146,183.495 L 460.194,267.961 L 295.146,344.660 Z"
    )

    static let cleanRed = IntroSVGPathParser.parse(
        "M 646.32,461.64 c 0.78,-1.73 -0.85,-2.41 -1.95,-3.3 c -5.3,-0.83 -5.67,0.11 -9.88,1.66 c -1.67,-0.08 -3.3,-0.37 -4.89,-0.85 c -0.44,0.16 -0.7,0.47 -0.77,0.93 c -2,-1.96 -2.87,-5.49 -4.26,-7.92 c 5.42,0.09 10.8,-0.13 16.16,-0.66 c -2.4,-0.32 -4.81,-0.59 -7.25,-0.8 c -1.97,-0.09 -3.95,-0.11 -5.93,-0.08 c -1.38,-0.2 -2.38,0.32 -2.98,1.54 c -0.96,-1.1 -1.74,-0.93 -2.32,0.48 c -1.36,2.34 -6.54,15.19 -7.99,16.08 c -3.94,0.29 -7.89,0.36 -11.84,0.22 c -0.9,0 -1.29,-0.44 -1.17,-1.33 c 9.67,-21.46 19.55,-42.82 29.66,-64.1 c 0.79,-2.87 2.86,-1.04 3.43,0.76 c 9.73,20.92 19.5,41.82 29.29,62.7 c 0.53,1.16 0.19,1.81 -1.03,1.94 c -3.04,0.09 -6.08,0.16 -9.13,0.23 c -4.65,0.5 -4.55,-4.91 -7.15,-7.5 Z"
    )

    static let cleanRedCounter = IntroSVGPathParser.parse(
        "M 624.26,448.94 c 2.05,-5.22 4.32,-10.35 6.82,-15.4 c 0.32,-1.09 1,-1.44 2.03,-1.04 c 2.54,5.13 5.03,10.29 7.49,15.49 c 0.53,1.18 0.16,1.8 -1.11,1.84 c -4.32,-0.03 -8.65,-0.01 -12.98,0.04 c -0.91,0.03 -1.67,-0.28 -2.25,-0.93 Z"
    )
}

@MainActor
private enum IntroSVGPathParser {
    static func parse(_ source: String) -> Path {
        let regex = try! NSRegularExpression(
            pattern: "[A-Za-z]|[-+]?(?:\\d*\\.\\d+|\\d+\\.?\\d*)(?:[eE][-+]?\\d+)?"
        )
        let fullRange = NSRange(source.startIndex..., in: source)
        let tokens = regex.matches(in: source, range: fullRange).compactMap { match in
            Range(match.range, in: source).map { String(source[$0]) }
        }

        let path = CGMutablePath()
        var index = 0
        var command: Character?
        var current = CGPoint.zero
        var subpathStart = CGPoint.zero

        func isCommand(_ token: String) -> Bool {
            token.count == 1 && token.first?.isLetter == true
        }

        func number() -> CGFloat? {
            guard index < tokens.count, !isCommand(tokens[index]),
                  let value = Double(tokens[index]) else { return nil }
            index += 1
            return CGFloat(value)
        }

        while index < tokens.count {
            if isCommand(tokens[index]) {
                command = tokens[index].first
                index += 1
            }

            guard let activeCommand = command else { break }
            switch activeCommand {
            case "M", "m":
                let relative = activeCommand == "m"
                var firstPoint = true
                while let x = number(), let y = number() {
                    let point = relative ? CGPoint(x: current.x + x, y: current.y + y) : CGPoint(x: x, y: y)
                    if firstPoint {
                        path.move(to: point)
                        subpathStart = point
                        firstPoint = false
                    } else {
                        path.addLine(to: point)
                    }
                    current = point
                }
                command = relative ? "l" : "L"
            case "L", "l":
                let relative = activeCommand == "l"
                while let x = number(), let y = number() {
                    current = relative ? CGPoint(x: current.x + x, y: current.y + y) : CGPoint(x: x, y: y)
                    path.addLine(to: current)
                }
            case "C", "c":
                let relative = activeCommand == "c"
                while let x1 = number(), let y1 = number(), let x2 = number(), let y2 = number(),
                      let x = number(), let y = number() {
                    let control1 = relative ? CGPoint(x: current.x + x1, y: current.y + y1) : CGPoint(x: x1, y: y1)
                    let control2 = relative ? CGPoint(x: current.x + x2, y: current.y + y2) : CGPoint(x: x2, y: y2)
                    current = relative ? CGPoint(x: current.x + x, y: current.y + y) : CGPoint(x: x, y: y)
                    path.addCurve(to: current, control1: control1, control2: control2)
                }
            case "Z", "z":
                path.closeSubpath()
                current = subpathStart
                command = nil
            default:
                preconditionFailure("Unsupported SVG path command: \(activeCommand)")
            }
        }

        return Path(path)
    }
}
