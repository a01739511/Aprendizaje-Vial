import Combine
import CoreGraphics
import Foundation

enum IllustratedMapPresentationState: String {
    case shell = "SHELL"
    case contentLoading = "CONTENT_LOADING"
    case contentReady = "CONTENT_READY"
    case contentReadyWithFallback = "CONTENT_READY_WITH_FALLBACK"
    case contentUnavailable = "CONTENT_UNAVAILABLE"
}

@MainActor
final class IllustratedMapRendererModel: ObservableObject {
    @Published private(set) var assets: IllustratedMapInitialAssets?
    @Published private(set) var tileImages: [IllustratedMapTileKey: IllustratedMapDecodedTile] = [:]
    @Published private(set) var presentationState: IllustratedMapPresentationState = .shell
    @Published private(set) var lastHitWorldPoint: CGPoint?

    private let imageStore = IllustratedMapTileImageStore()
    private var requestCoordinator: IllustratedMapTileRequestCoordinator<IllustratedMapTileKey, IllustratedMapDecodedTile>?
    private var grid: IllustratedMapTileGrid?
    private var lodSelector = IllustratedMapLODSelector()
    private var selectionController = IllustratedMapTileSelectionController()
    private var currentVisibleKeys: [IllustratedMapTileKey] = []
    private var candidateImages: [IllustratedMapTileKey: IllustratedMapDecodedTile] = [:]
    private var failedVisibleKeys: Set<IllustratedMapTileKey> = []
    private var loadAttempted = false
    private var revealLedger = IllustratedMapRevealLedger()
    private let initialAssetLoader: @Sendable () async throws -> IllustratedMapInitialAssets
    private let tileLoader: IllustratedMapTileRequestCoordinator<IllustratedMapTileKey, IllustratedMapDecodedTile>.Loader?

    init(
        initialAssetLoader: @escaping @Sendable () async throws -> IllustratedMapInitialAssets = {
            try await IllustratedMapBundle.loadMapShellAssetsOffMainThread()
        },
        tileLoader: IllustratedMapTileRequestCoordinator<IllustratedMapTileKey, IllustratedMapDecodedTile>.Loader? = nil
    ) {
        self.initialAssetLoader = initialAssetLoader
        self.tileLoader = tileLoader
    }

    func loadInitialAssetsIfNeeded() async {
        guard !loadAttempted else { return }
        loadAttempted = true
        presentationState = .contentLoading
        do {
            let loadedAssets = try await initialAssetLoader()
            let tileGrid = IllustratedMapTileGrid(manifest: loadedAssets.manifest)
            let records = Dictionary(
                uniqueKeysWithValues: loadedAssets.manifest.artifacts.compactMap { record in
                    record.role == "tile" ? (record.path, record) : nil
                }
            )
            assets = loadedAssets
            grid = tileGrid
            tileImages = Dictionary(uniqueKeysWithValues: loadedAssets.initialTiles.compactMap { tile in
                guard let record = records[tile.id], let key = Self.key(for: record) else { return nil }
                return (key, IllustratedMapDecodedTile(image: tile.image))
            })
            revealLedger.publish(Set(tileImages.keys.map(\.path)).union(["overview", "frame"]), at: ProcessInfo.processInfo.systemUptime)

            let imageStore = self.imageStore
            let packageDirectory = loadedAssets.packageDirectory
            let mapVersion = loadedAssets.manifest.mapVersion
            requestCoordinator = IllustratedMapTileRequestCoordinator(
                loader: tileLoader ?? { key in
                    guard let record = records[key.path] else {
                        throw IllustratedMapTileDecodeError.unreadable(key.path)
                    }
                    return try await imageStore.image(
                        for: key,
                        record: record,
                        mapVersion: mapVersion,
                        packageDirectory: packageDirectory
                    )
                },
                onCompletion: { [weak self] key, tile in self?.didLoad(tile, for: key) },
                onFailure: { [weak self] key in self?.didFail(key) }
            )
        } catch {
            loadAttempted = false
            presentationState = .contentUnavailable
            print("Illustrated map package unavailable: \(error.localizedDescription)")
        }
    }

    func updateViewport(_ transform: IndividualMapViewportTransform, displayScale: CGFloat = 1) {
        guard let grid, assets != nil, let requestCoordinator else { return }
        let worldViewport = Self.worldViewport(for: transform)
        let lod = lodSelector.select(screenPixelsPerWorldUnit: Double(transform.contentScale * displayScale))
        let selection = selectionController.select(viewport: worldViewport, lod: lod, grid: grid)
        currentVisibleKeys = selection.keys
        candidateImages = Dictionary(uniqueKeysWithValues: selection.keys.compactMap { key in
            tileImages[key].map { (key, $0) }
        })
        failedVisibleKeys.removeAll()

        var prefetchKeys: [IllustratedMapTileKey] = []
        let prefetchLOD = lod + 1
        if prefetchLOD <= grid.maximumLOD {
            prefetchKeys = Array(grid.visibleTiles(in: worldViewport, lod: prefetchLOD).prefix(16))
        }
        let plan = IllustratedMapTileRequestPlan(
            visibleKeys: selection.keys,
            prefetchKeys: prefetchKeys
        )

        if selection.keys.isEmpty {
            tileImages = [:]
            presentationState = .contentReady
        } else if selection.keys.allSatisfy({ candidateImages[$0] != nil }) {
            publishCandidateIfComplete()
        } else {
            presentationState = .contentLoading
        }
        requestCoordinator.update(keys: plan.orderedRequests.map(\.key))
    }

    func recordHit(at screenPoint: CGPoint, using transform: IndividualMapViewportTransform) {
        lastHitWorldPoint = transform.screenToWorld(screenPoint)
    }

    var tileCacheByteBudget: Int {
        IllustratedMapTileImageStore.cacheByteBudget
    }

    func cachedTileByteCost() async -> Int { await imageStore.cachedByteCost() }

    func revealAlpha(for resource: String, profile: MotionProfile) -> Double {
        revealLedger.alpha(for: resource, at: ProcessInfo.processInfo.systemUptime, profile: profile)
    }

    func cancelViewportLoads() {
        requestCoordinator?.cancelAll()
    }

    private func didLoad(_ tile: IllustratedMapDecodedTile, for key: IllustratedMapTileKey) {
        guard currentVisibleKeys.contains(key) else { return }
        candidateImages[key] = tile
        publishCandidateIfComplete()
        publishFallbackIfSettled()
    }

    private func didFail(_ key: IllustratedMapTileKey) {
        guard currentVisibleKeys.contains(key) else { return }
        failedVisibleKeys.insert(key)
        publishFallbackIfSettled()
    }

    private func publishFallbackIfSettled() {
        guard !failedVisibleKeys.isEmpty else { return }
        let allSettled = currentVisibleKeys.allSatisfy {
            candidateImages[$0] != nil || failedVisibleKeys.contains($0)
        }
        if allSettled {
            // The full overview beneath the retained tile snapshot remains a complete fallback.
            presentationState = .contentReadyWithFallback
        }
    }

    private func publishCandidateIfComplete() {
        guard !currentVisibleKeys.isEmpty,
              currentVisibleKeys.allSatisfy({ candidateImages[$0] != nil }) else { return }
        tileImages = Dictionary(uniqueKeysWithValues: currentVisibleKeys.compactMap { key in
            candidateImages[key].map { (key, $0) }
        })
        revealLedger.publish(Set(tileImages.keys.map(\.path)), at: ProcessInfo.processInfo.systemUptime)
        presentationState = .contentReady
    }

    private static func key(for record: IllustratedMapAssetRecord) -> IllustratedMapTileKey? {
        guard let lod = record.lod, let column = record.column, let row = record.row else { return nil }
        return IllustratedMapTileKey(path: record.path, lod: lod, column: column, row: row)
    }

    private static func worldViewport(for transform: IndividualMapViewportTransform) -> CGRect {
        let first = transform.screenToWorld(.zero)
        let last = transform.screenToWorld(CGPoint(x: transform.viewportSize.width, y: transform.viewportSize.height))
        return CGRect(
            x: min(first.x, last.x),
            y: min(first.y, last.y),
            width: abs(last.x - first.x),
            height: abs(last.y - first.y)
        )
    }
}
