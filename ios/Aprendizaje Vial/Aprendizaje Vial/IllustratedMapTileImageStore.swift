import CoreGraphics
import Foundation
import ImageIO

nonisolated struct IllustratedMapDecodedTile: @unchecked Sendable {
    let image: CGImage

    var decodedByteCost: Int {
        image.bytesPerRow * image.height
    }
}

nonisolated enum IllustratedMapTileDecodeError: Error {
    case unreadable(String)
    case invalidDimensions(String)
}

actor IllustratedMapTileImageStore {
    static let cacheByteBudget = 24 * 1_024 * 1_024

    private let cache = IllustratedMapByteCostCache<String, IllustratedMapDecodedTile>(
        byteBudget: cacheByteBudget
    )

    func cachedByteCost() async -> Int { await cache.currentCost }

    func image(
        for key: IllustratedMapTileKey,
        record: IllustratedMapAssetRecord,
        mapVersion: String,
        packageDirectory: URL
    ) async throws -> IllustratedMapDecodedTile {
        let cacheKey = "\(mapVersion)/\(key.path)"
        if let cached = await cache.value(for: cacheKey) {
            return cached
        }

        let url = packageDirectory.appendingPathComponent(key.path)
        let decodeTask = Task.detached(priority: .userInitiated) {
            try Task.checkCancellation()
            guard let source = CGImageSourceCreateWithURL(url as CFURL, nil),
                  let image = CGImageSourceCreateImageAtIndex(source, 0, [
                    kCGImageSourceShouldCache: true,
                    kCGImageSourceShouldCacheImmediately: true
                  ] as CFDictionary) else {
                throw IllustratedMapTileDecodeError.unreadable(key.path)
            }
            try Task.checkCancellation()
            if let width = record.pixelWidth, width != image.width {
                throw IllustratedMapTileDecodeError.invalidDimensions(key.path)
            }
            if let height = record.pixelHeight, height != image.height {
                throw IllustratedMapTileDecodeError.invalidDimensions(key.path)
            }
            return IllustratedMapDecodedTile(image: image)
        }

        let decoded = try await withTaskCancellationHandler {
            try await decodeTask.value
        } onCancel: {
            decodeTask.cancel()
        }
        try Task.checkCancellation()
        await cache.insert(decoded, for: cacheKey, cost: decoded.decodedByteCost)
        return decoded
    }
}
