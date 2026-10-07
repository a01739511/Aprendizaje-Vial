import CoreGraphics

/// Selects only LODs that exist in the checked-in illustrated-map package.
struct IllustratedMapLODSelector {
    let minimumLOD: Int
    let maximumLOD: Int
    let tilePixelSize: Double
    let baseTileWorldSize: Double
    let hysteresis: Double
    private(set) var selectedLOD: Int?

    init(
        minimumLOD: Int = -4,
        maximumLOD: Int = 0,
        tilePixelSize: Double = 512,
        baseTileWorldSize: Double = 1_024,
        hysteresis: Double = 0.1
    ) {
        precondition(maximumLOD >= minimumLOD)
        precondition(tilePixelSize.isFinite && tilePixelSize > 0)
        precondition(baseTileWorldSize.isFinite && baseTileWorldSize > 0)
        precondition(hysteresis.isFinite && (0..<0.5).contains(hysteresis))
        self.minimumLOD = minimumLOD
        self.maximumLOD = maximumLOD
        self.tilePixelSize = tilePixelSize
        self.baseTileWorldSize = baseTileWorldSize
        self.hysteresis = hysteresis
        self.selectedLOD = nil
    }

    mutating func select(screenPixelsPerWorldUnit: Double) -> Int {
        precondition(screenPixelsPerWorldUnit.isFinite && screenPixelsPerWorldUnit > 0)
        let packagedBaseDensity = tilePixelSize / baseTileWorldSize
        let normalizedScale = screenPixelsPerWorldUnit / packagedBaseDensity
        let idealLOD = Int(ceil(log2(normalizedScale)))
            .clamped(to: minimumLOD...maximumLOD)
        guard let currentLOD = selectedLOD else {
            selectedLOD = idealLOD
            return idealLOD
        }
        guard currentLOD != idealLOD else { return currentLOD }

        let direction = idealLOD > currentLOD ? 1 : -1
        let nextLOD = currentLOD + direction
        guard (minimumLOD...maximumLOD).contains(nextLOD) else { return currentLOD }
        let boundaryScale = pow(2.0, Double(min(currentLOD, nextLOD)))
        let threshold = boundaryScale * (direction > 0 ? 1 + hysteresis : 1 - hysteresis)
        let crossed = direction > 0 ? normalizedScale >= threshold : normalizedScale <= threshold
        if crossed {
            selectedLOD = nextLOD
        }
        return selectedLOD ?? idealLOD
    }
}

private extension Int {
    func clamped(to range: ClosedRange<Int>) -> Int {
        Swift.min(range.upperBound, Swift.max(range.lowerBound, self))
    }
}
