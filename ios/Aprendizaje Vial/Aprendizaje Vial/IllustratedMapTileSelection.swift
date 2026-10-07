import CoreGraphics
import Foundation

nonisolated struct IllustratedMapTileKey: Hashable, Sendable {
    let path: String
    let lod: Int
    let column: Int
    let row: Int
}

enum IllustratedMapTileRequestPriority: Equatable {
    case visible
    case prefetch
}

struct IllustratedMapTileRequest: Equatable {
    let key: IllustratedMapTileKey
    let priority: IllustratedMapTileRequestPriority
}

struct IllustratedMapTileRequestPlan {
    let visibleKeys: [IllustratedMapTileKey]
    let prefetchKeys: [IllustratedMapTileKey]

    var orderedRequests: [IllustratedMapTileRequest] {
        let visibleSet = Set(visibleKeys)
        return visibleKeys.map { IllustratedMapTileRequest(key: $0, priority: .visible) }
            + prefetchKeys
                .filter { !visibleSet.contains($0) }
                .map { IllustratedMapTileRequest(key: $0, priority: .prefetch) }
    }
}

final class IllustratedMapTileSelectionSnapshot {
    let keys: [IllustratedMapTileKey]

    init(keys: [IllustratedMapTileKey]) {
        self.keys = keys
    }
}

struct IllustratedMapTileGrid: Equatable {
    let worldWidth: CGFloat
    let worldHeight: CGFloat
    let baseTileWorldSize: CGFloat
    let tilePixelSize: Int
    let paddingWorld: CGFloat
    let minimumLOD: Int
    let maximumLOD: Int
    let pathsByLOD: [Int: [String]]

    init(
        worldWidth: CGFloat,
        worldHeight: CGFloat,
        baseTileWorldSize: CGFloat,
        tilePixelSize: Int = 512,
        paddingWorld: CGFloat,
        minimumLOD: Int,
        maximumLOD: Int,
        pathsByLOD: [Int: [String]]
    ) {
        precondition(worldWidth > 0 && worldHeight > 0)
        precondition(baseTileWorldSize > 0 && paddingWorld >= 0)
        precondition(maximumLOD >= minimumLOD)
        self.worldWidth = worldWidth
        self.worldHeight = worldHeight
        self.baseTileWorldSize = baseTileWorldSize
        self.tilePixelSize = tilePixelSize
        self.paddingWorld = paddingWorld
        self.minimumLOD = minimumLOD
        self.maximumLOD = maximumLOD
        self.pathsByLOD = pathsByLOD
    }

    init(manifest: IllustratedMapIntegrityManifest) {
        self.init(
            worldWidth: CGFloat(manifest.worldWidth),
            worldHeight: CGFloat(manifest.worldHeight),
            baseTileWorldSize: CGFloat(manifest.baseTileWorldSize),
            tilePixelSize: manifest.tilePixelSize,
            paddingWorld: CGFloat(manifest.paddingWorld),
            minimumLOD: manifest.minimumLod,
            maximumLOD: manifest.maximumLod,
            pathsByLOD: Dictionary(uniqueKeysWithValues: manifest.lods.map { ($0.lod, $0.tilePaths) })
        )
    }

    func visibleTiles(in viewport: CGRect, lod: Int) -> [IllustratedMapTileKey] {
        guard (minimumLOD...maximumLOD).contains(lod),
              let paths = pathsByLOD[lod],
              !paths.isEmpty,
              viewport.width > 0,
              viewport.height > 0 else { return [] }

        let tileWorldSize = baseTileWorldSize * CGFloat(pow(2.0, Double(-lod)))
        let left = max(0, viewport.minX - paddingWorld)
        let top = max(0, viewport.minY - paddingWorld)
        let right = min(worldWidth, viewport.maxX + paddingWorld)
        let bottom = min(worldHeight, viewport.maxY + paddingWorld)
        guard right > left, bottom > top else { return [] }

        let columnCount = Int(ceil(worldWidth / tileWorldSize))
        let rowCount = Int(ceil(worldHeight / tileWorldSize))
        let firstColumn = max(0, Int(floor(left / tileWorldSize)))
        let lastColumn = min(columnCount - 1, Int(ceil(right / tileWorldSize)) - 1)
        let firstRow = max(0, Int(floor(top / tileWorldSize)))
        let lastRow = min(rowCount - 1, Int(ceil(bottom / tileWorldSize)) - 1)

        guard firstColumn <= lastColumn, firstRow <= lastRow else { return [] }
        return (firstRow...lastRow).flatMap { row in
            (firstColumn...lastColumn).compactMap { column in
                let index = row * columnCount + column
                guard paths.indices.contains(index) else { return nil }
                return IllustratedMapTileKey(
                    path: paths[index],
                    lod: lod,
                    column: column,
                    row: row
                )
            }
        }
    }

    func tileWorldSize(for lod: Int) -> CGFloat {
        baseTileWorldSize * CGFloat(pow(2.0, Double(-lod)))
    }

    func worldBounds(for key: IllustratedMapTileKey, imageSize: CGSize) -> CGRect {
        let tileWorldSize = tileWorldSize(for: key.lod)
        let worldPerPixel = tileWorldSize / CGFloat(tilePixelSize)
        return CGRect(
            x: CGFloat(key.column) * tileWorldSize - paddingWorld,
            y: CGFloat(key.row) * tileWorldSize - paddingWorld,
            width: imageSize.width * worldPerPixel,
            height: imageSize.height * worldPerPixel
        )
    }
}

struct IllustratedMapTileSelectionController {
    private var state: SelectionState?

    mutating func select(
        viewport: CGRect,
        lod: Int,
        grid: IllustratedMapTileGrid
    ) -> IllustratedMapTileSelectionSnapshot {
        if let state,
           state.grid == grid,
           state.lod == lod,
           state.safeWindow.contains(viewport) {
            return state.snapshot
        }

        let snapshot = IllustratedMapTileSelectionSnapshot(keys: grid.visibleTiles(in: viewport, lod: lod))
        let padding = grid.tileWorldSize(for: lod)
        state = SelectionState(
            grid: grid,
            lod: lod,
            safeWindow: CGRect(
                x: viewport.minX - padding,
                y: viewport.minY - padding,
                width: viewport.width + padding * 2,
                height: viewport.height + padding * 2
            ),
            snapshot: snapshot
        )
        return snapshot
    }

    mutating func clear() {
        state = nil
    }

    private struct SelectionState {
        let grid: IllustratedMapTileGrid
        let lod: Int
        let safeWindow: CGRect
        let snapshot: IllustratedMapTileSelectionSnapshot
    }
}

@MainActor
final class IllustratedMapTileRequestCoordinator<Key: Hashable & Sendable, Value: Sendable> {
    typealias Loader = @Sendable (Key) async throws -> Value
    typealias Completion = @MainActor (Key, Value) -> Void
    typealias Settled = @MainActor (Key, Bool) -> Void
    typealias Failure = @MainActor (Key) -> Void

    private let loader: Loader
    private let onCompletion: Completion
    private let onSettled: Settled
    private let onFailure: Failure
    private var desiredKeys: Set<Key> = []
    private var tasks: [Key: ActiveRequest] = [:]
    private var pendingKeys: [Key] = []
    private let maximumInFlightLoads: Int

    init(maximumInFlightLoads: Int = 2, loader: @escaping Loader, onCompletion: @escaping Completion, onSettled: @escaping Settled = { _, _ in }, onFailure: @escaping Failure = { _ in }) {
        precondition(maximumInFlightLoads > 0)
        self.maximumInFlightLoads = maximumInFlightLoads
        self.loader = loader
        self.onCompletion = onCompletion
        self.onSettled = onSettled
        self.onFailure = onFailure
    }

    func update(keys: [Key]) {
        let desired = Set(keys)
        desiredKeys = desired
        for key in tasks.keys.filter({ !desired.contains($0) }) {
            tasks.removeValue(forKey: key)?.task.cancel()
        }
        var queued = Set<Key>()
        pendingKeys = keys.filter { tasks[$0] == nil && queued.insert($0).inserted }
        startPendingRequests()
    }

    private func startPendingRequests() {
        while tasks.count < maximumInFlightLoads, !pendingKeys.isEmpty {
            let key = pendingKeys.removeFirst()
            let id = UUID()
            let task = Task {
                do {
                    let value = try await loader(key)
                    guard !Task.isCancelled else {
                        finishCancelledRequest(key: key, id: id)
                        return
                    }
                    finishRequest(key: key, id: id, value: value)
                } catch {
                    if !Task.isCancelled, tasks[key]?.id == id, desiredKeys.contains(key) { onFailure(key) }
                    finishCancelledRequest(key: key, id: id)
                }
            }
            tasks[key] = ActiveRequest(id: id, task: task)
        }
    }

    func cancelAll() {
        desiredKeys.removeAll()
        tasks.values.forEach { $0.task.cancel() }
        tasks.removeAll()
        pendingKeys.removeAll()
    }

    private func finishRequest(key: Key, id: UUID, value: Value) {
        guard let active = tasks[key], active.id == id, desiredKeys.contains(key) else {
            onSettled(key, false)
            return
        }
        tasks.removeValue(forKey: key)
        onCompletion(key, value)
        onSettled(key, true)
        startPendingRequests()
    }

    private func finishCancelledRequest(key: Key, id: UUID) {
        if tasks[key]?.id == id {
            tasks.removeValue(forKey: key)
        }
        onSettled(key, false)
        startPendingRequests()
    }

    private struct ActiveRequest {
        let id: UUID
        let task: Task<Void, Never>
    }
}
