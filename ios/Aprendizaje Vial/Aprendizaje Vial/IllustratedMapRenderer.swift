import CryptoKit
import ImageIO
import SwiftUI

nonisolated struct IllustratedMapAssetRecord: Decodable, Sendable {
    let path: String
    let role: String
    let bytes: Int
    let sha256: String
    let pixelWidth: Int?
    let pixelHeight: Int?
    let lod: Int?
    let column: Int?
    let row: Int?
}

nonisolated struct IllustratedMapLODIndex: Decodable, Sendable {
    let lod: Int
    let columns: Int
    let rows: Int
    let tilePixelSize: Int
    let paddingWorld: Int
    let haloPixels: Int
    let tileCount: Int
    let totalBytes: Int
    let indexSha256: String
    let tilePaths: [String]
}

nonisolated struct IllustratedMapIntegrityManifest: Decodable, Sendable {
    let schemaVersion: Int
    let generator: String
    let integrityManifestPath: String
    let mapVersion: String
    let worldWidth: Int
    let worldHeight: Int
    let baseTileWorldSize: Int
    let tilePixelSize: Int
    let paddingWorld: Int
    let containerPaddingWorld: Int
    let minimumLod: Int
    let maximumLod: Int
    let tileCount: Int
    let tilePayloadBytes: Int
    let overviewBytes: Int
    let illustratedImagePayloadBytes: Int
    let sourceManifest: IllustratedMapAssetRecord
    let overview: IllustratedMapAssetRecord
    let frame: IllustratedMapAssetRecord
    let lods: [IllustratedMapLODIndex]
    let artifacts: [IllustratedMapAssetRecord]
}

private nonisolated struct AndroidIllustratedOverview: Decodable, Sendable {
    let file: String
    let size: [Int]
    let totalBytes: Int
}

private nonisolated struct AndroidIllustratedLOD: Decodable, Sendable {
    let lod: Int
    let columns: Int
    let rows: Int
    let tilePixelSize: Int
    let paddingWorld: Int
    let haloPixels: Int
    let tileCount: Int
    let totalBytes: Int
    let indexSha256: String
}

private nonisolated struct AndroidIllustratedSourceManifest: Decodable, Sendable {
    let schemaVersion: Int
    let mapVersion: String
    let overview: AndroidIllustratedOverview
    let worldWidth: Int
    let worldHeight: Int
    let baseTileWorldSize: Int
    let tilePixelSize: Int
    let paddingWorld: Int
    let minimumLod: Int
    let maximumLod: Int
    let tileCount: Int
    let totalBytes: Int
    let lods: [AndroidIllustratedLOD]
}

nonisolated struct IllustratedMapInitialTile: @unchecked Sendable {
    let id: String
    let image: CGImage
    let worldBounds: CGRect
}

nonisolated struct IllustratedMapInitialAssets: @unchecked Sendable {
    let manifest: IllustratedMapIntegrityManifest
    let overview: CGImage
    let frame: CGImage
    let initialTiles: [IllustratedMapInitialTile]
    let packageDirectory: URL
    let loadedOnMainThread: Bool

    var decodedRasterBytes: Int {
        [overview, frame].reduce(0) { $0 + $1.bytesPerRow * $1.height }
            + initialTiles.reduce(0) { $0 + $1.image.bytesPerRow * $1.image.height }
    }
}

nonisolated enum IllustratedMapAssetError: Error, LocalizedError {
    case missing(String)
    case invalid(String)

    var errorDescription: String? {
        switch self {
        case .missing(let path): "Required illustrated map asset is missing: \(path)"
        case .invalid(let reason): "Illustrated map integrity check failed: \(reason)"
        }
    }
}

nonisolated enum IllustratedMapBundle {
    static let resourceDirectoryName = "IndividualMapAssets"
    static let integrityManifestName = "ios-illustrated-map-integrity.json"

    // This pins the generated inventory. Changing any copied asset or inventory
    // field requires regenerating the checksum with ios/tools/copy_illustrated_map_assets.py.
    private static let expectedIntegrityManifestSHA256 =
        "89dec1eb5bd55606a16cf5c9448e89771d30d007183f9cca320ac8b091ffa071"
    private static let expectedFrameSHA256 =
        "a788357855ecb868ed9d13eb30323c4903c9dd9c13272eebb2f9a3e6904daf29"
    private static let expectedPlacePopupArtwork: [(path: String, role: String, bytes: Int, width: Int, height: Int, sha256: String)] = [
        (
            "escuela_frontal.png",
            "place-front-artwork",
            1_843_695,
            1_254,
            1_254,
            "3a6ff342d2eb51c4c47012d6706f79dcc5b137c9bad8f3e23a62063c6d86b005"
        ),
        (
            "individual_place_front_pin.png",
            "place-front-pin",
            5_314,
            96,
            121,
            "7cebf0d8d232bfad6c43290bb8d5e72bfc346ad93f751764b54c551240193d25"
        ),
        (
            "escuela_manejo_pista.webp",
            "place-driving-track",
            286_080,
            1_254,
            1_254,
            "8dea4fe3af75ebdaea8caa7615930104a521093ff66cb494d3ecf5a823874f30"
        )
    ]
    private static let expectedLODCounts: [(lod: Int, columns: Int, rows: Int)] = [
        (-4, 2, 1),
        (-3, 3, 2),
        (-2, 5, 3),
        (-1, 10, 6),
        (0, 19, 12)
    ]

    static func loadInitialAssetsOffMainThread() async throws -> IllustratedMapInitialAssets {
        try await Task.detached(priority: .userInitiated) {
            try loadInitialAssets(bundle: .main)
        }.value
    }

    static func loadMapShellAssetsOffMainThread() async throws -> IllustratedMapInitialAssets {
        try await Task.detached(priority: .userInitiated) {
            try loadInitialAssets(bundle: .main, includeInitialTiles: false)
        }.value
    }

    static func loadInitialAssets(
        bundle: Bundle = .main,
        includeInitialTiles: Bool = true
    ) throws -> IllustratedMapInitialAssets {
        guard let bundleResources = bundle.resourceURL else {
            throw IllustratedMapAssetError.missing("app resources")
        }
        let packageDirectory = bundleResources.appendingPathComponent(
            resourceDirectoryName,
            isDirectory: true
        )
        let integrityURL = packageDirectory.appendingPathComponent(integrityManifestName)
        let integrityData = try read(integrityURL, relativePath: integrityManifestName)
        guard sha256(integrityData) == expectedIntegrityManifestSHA256 else {
            throw IllustratedMapAssetError.invalid("the versioned iOS inventory hash does not match the app")
        }

        let manifest = try JSONDecoder().decode(IllustratedMapIntegrityManifest.self, from: integrityData)
        try validate(manifest: manifest, packageDirectory: packageDirectory)

        let sourceManifestData = try verifiedAssetData(for: manifest.sourceManifest, in: packageDirectory)
        let androidManifest = try JSONDecoder().decode(AndroidIllustratedSourceManifest.self, from: sourceManifestData)
        try validate(source: androidManifest, inventory: manifest)

        let overview = try decodeImage(manifest.overview, packageDirectory: packageDirectory)
        let frame = try decodeImage(manifest.frame, packageDirectory: packageDirectory)
        let initialTiles = includeInitialTiles
            ? try loadInitialTiles(from: manifest, packageDirectory: packageDirectory)
            : []

        return IllustratedMapInitialAssets(
            manifest: manifest,
            overview: overview,
            frame: frame,
            initialTiles: initialTiles,
            packageDirectory: packageDirectory,
            loadedOnMainThread: Thread.isMainThread
        )
    }

    private static func loadInitialTiles(
        from manifest: IllustratedMapIntegrityManifest,
        packageDirectory: URL
    ) throws -> [IllustratedMapInitialTile] {
        guard let initialLOD = manifest.lods.first(where: { $0.lod == manifest.minimumLod }) else {
            throw IllustratedMapAssetError.invalid("the minimum LOD index is missing")
        }
        return initialLOD.tilePaths.compactMap { path in
            guard let record = manifest.artifacts.first(where: { $0.path == path }),
                  let column = record.column,
                  let row = record.row else { return nil }

            let image: CGImage
            do {
                image = try decodeImage(record, packageDirectory: packageDirectory)
            } catch {
                print("Illustrated map overview will cover unavailable tile \(path): \(error.localizedDescription)")
                return nil
            }
            let worldTileSize = CGFloat(manifest.baseTileWorldSize) * CGFloat(1 << -initialLOD.lod)
            let worldPerPixel = worldTileSize / CGFloat(manifest.tilePixelSize)
            let left = CGFloat(column) * worldTileSize - CGFloat(manifest.paddingWorld)
            let top = CGFloat(row) * worldTileSize - CGFloat(manifest.paddingWorld)
            return IllustratedMapInitialTile(
                id: path,
                image: image,
                worldBounds: CGRect(
                    x: left,
                    y: top,
                    width: CGFloat(image.width) * worldPerPixel,
                    height: CGFloat(image.height) * worldPerPixel
                )
            )
        }
    }

    static func assetURL(for record: IllustratedMapAssetRecord, in directory: URL) throws -> URL {
        try url(for: record.path, in: directory)
    }

    static func decodeForContractTest(_ record: IllustratedMapAssetRecord, in directory: URL) throws -> CGImage {
        try decodeImage(record, packageDirectory: directory)
    }

    private static func validate(
        manifest: IllustratedMapIntegrityManifest,
        packageDirectory: URL
    ) throws {
        guard manifest.schemaVersion == 1,
              manifest.generator == "ios/tools/copy_illustrated_map_assets.py",
              manifest.mapVersion == "individual-terra-illustrated-v5",
              manifest.worldWidth == 19_456,
              manifest.worldHeight == 12_288,
              manifest.baseTileWorldSize == 1_024,
              manifest.tilePixelSize == 512,
              manifest.paddingWorld == 64,
              manifest.containerPaddingWorld == 1_780,
              manifest.minimumLod == -4,
              manifest.maximumLod == 0,
              manifest.tileCount == 311 else {
            throw IllustratedMapAssetError.invalid("version, world geometry, or package counts differ from the contract")
        }

        guard manifest.integrityManifestPath == integrityManifestName,
              manifest.lods.count == expectedLODCounts.count else {
            throw IllustratedMapAssetError.invalid("inventory path or LOD count is invalid")
        }

        var expectedPaths: Set<String> = [
            manifest.sourceManifest.path,
            manifest.overview.path,
            manifest.frame.path
        ]
        expectedPaths.formUnion(expectedPlacePopupArtwork.map(\.path))
        for (index, expected) in expectedLODCounts.enumerated() {
            let lod = manifest.lods[index]
            guard lod.lod == expected.lod,
                  lod.columns == expected.columns,
                  lod.rows == expected.rows,
                  lod.tilePixelSize == manifest.tilePixelSize,
                  lod.paddingWorld == manifest.paddingWorld,
                  lod.tileCount == expected.columns * expected.rows,
                  lod.tilePaths.count == lod.tileCount,
                  lod.indexSha256.count == 64 else {
                throw IllustratedMapAssetError.invalid("LOD \(expected.lod) metadata or index hash is inconsistent")
            }

            let expectedTilePaths = (0..<expected.rows).flatMap { row in
                (0..<expected.columns).map { column in
                    tilePath(lod: expected.lod, column: column, row: row)
                }
            }
            guard lod.tilePaths == expectedTilePaths,
                  Set(lod.tilePaths).count == lod.tilePaths.count else {
                throw IllustratedMapAssetError.invalid("LOD \(expected.lod) tile paths are missing, duplicated, or out of order")
            }
            expectedPaths.formUnion(lod.tilePaths)
        }

        let artifactPaths = manifest.artifacts.map(\.path)
        guard Set(artifactPaths).count == artifactPaths.count,
              Set(artifactPaths) == expectedPaths,
              manifest.artifacts.count == 317 else {
            throw IllustratedMapAssetError.invalid("inventory does not enumerate the exact packaged artifacts")
        }

        let roleCounts = Dictionary(grouping: manifest.artifacts, by: \.role).mapValues(\.count)
        guard roleCounts == [
            "android-manifest": 1,
            "overview": 1,
            "tile": 311,
            "frame": 1,
            "place-front-artwork": 1,
            "place-front-pin": 1,
            "place-driving-track": 1
        ] else {
            throw IllustratedMapAssetError.invalid("inventory roles do not match the expected asset set")
        }

        for expected in expectedPlacePopupArtwork {
            guard let artwork = manifest.artifacts.first(where: { $0.path == expected.path }),
                  artwork.role == expected.role,
                  artwork.bytes == expected.bytes,
                  artwork.pixelWidth == expected.width,
                  artwork.pixelHeight == expected.height,
                  artwork.sha256 == expected.sha256 else {
                throw IllustratedMapAssetError.invalid(
                    "place popup artwork metadata differs from Android: \(expected.path)"
                )
            }
        }

        guard manifest.overview.role == "overview",
              manifest.overview.pixelWidth == 2_432,
              manifest.overview.pixelHeight == 1_536,
              manifest.frame.role == "frame",
              manifest.frame.pixelWidth == 3_024,
              manifest.frame.pixelHeight == 2_080,
              manifest.frame.sha256 == expectedFrameSHA256 else {
            throw IllustratedMapAssetError.invalid("overview or frame metadata differs from the source artwork")
        }

        for artifact in manifest.artifacts {
            guard artifact.bytes > 0,
                  artifact.sha256.count == 64,
                  artifact.sha256.allSatisfy({ $0.isHexDigit }),
                  (try? url(for: artifact.path, in: packageDirectory)) != nil else {
                throw IllustratedMapAssetError.invalid("invalid integrity entry for \(artifact.path)")
            }
        }
    }

    private static func validate(
        source: AndroidIllustratedSourceManifest,
        inventory: IllustratedMapIntegrityManifest
    ) throws {
        guard source.schemaVersion == inventory.schemaVersion,
              source.mapVersion == inventory.mapVersion,
              source.worldWidth == inventory.worldWidth,
              source.worldHeight == inventory.worldHeight,
              source.baseTileWorldSize == inventory.baseTileWorldSize,
              source.tilePixelSize == inventory.tilePixelSize,
              source.paddingWorld == inventory.paddingWorld,
              source.minimumLod == inventory.minimumLod,
              source.maximumLod == inventory.maximumLod,
              source.tileCount == inventory.tileCount,
              source.totalBytes == inventory.tilePayloadBytes,
              source.overview.file == inventory.overview.path,
              source.overview.size == [
                inventory.overview.pixelWidth ?? -1,
                inventory.overview.pixelHeight ?? -1
              ],
              source.overview.totalBytes == inventory.overview.bytes,
              source.lods.count == inventory.lods.count else {
            throw IllustratedMapAssetError.invalid("the copied Android manifest and iOS inventory disagree")
        }

        for (sourceLOD, indexedLOD) in zip(source.lods, inventory.lods) {
            guard sourceLOD.lod == indexedLOD.lod,
                  sourceLOD.columns == indexedLOD.columns,
                  sourceLOD.rows == indexedLOD.rows,
                  sourceLOD.tilePixelSize == indexedLOD.tilePixelSize,
                  sourceLOD.paddingWorld == indexedLOD.paddingWorld,
                  sourceLOD.haloPixels == indexedLOD.haloPixels,
                  sourceLOD.tileCount == indexedLOD.tileCount,
                  sourceLOD.totalBytes == indexedLOD.totalBytes,
                  sourceLOD.indexSha256 == indexedLOD.indexSha256 else {
                throw IllustratedMapAssetError.invalid("LOD \(sourceLOD.lod) index metadata differs from Android")
            }
        }
    }

    static func verifiedAssetData(
        for artifact: IllustratedMapAssetRecord,
        in packageDirectory: URL
    ) throws -> Data {
        let artifactURL = try url(for: artifact.path, in: packageDirectory)
        let data = try read(artifactURL, relativePath: artifact.path)
        guard data.count == artifact.bytes,
              sha256(data) == artifact.sha256 else {
            throw IllustratedMapAssetError.invalid("byte count or SHA-256 mismatch for \(artifact.path)")
        }
        return data
    }

    private static func decodeImage(
        _ artifact: IllustratedMapAssetRecord,
        packageDirectory: URL
    ) throws -> CGImage {
        let data = try verifiedAssetData(for: artifact, in: packageDirectory)
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              CGImageSourceGetCount(source) > 0,
              let image = CGImageSourceCreateImageAtIndex(
                source,
                0,
                [
                    kCGImageSourceShouldCache: true,
                    kCGImageSourceShouldCacheImmediately: true
                ] as CFDictionary
              ) else {
            throw IllustratedMapAssetError.invalid("Image I/O could not decode \(artifact.path)")
        }

        guard image.width == artifact.pixelWidth,
              image.height == artifact.pixelHeight else {
            throw IllustratedMapAssetError.invalid("decoded dimensions differ for \(artifact.path)")
        }
        return image
    }

    private static func tilePath(lod: Int, column: Int, row: Int) -> String {
        String(format: "lod-%d/tile-c%04d-r%04d.webp", lod, column, row)
    }

    private static func url(for relativePath: String, in directory: URL) throws -> URL {
        let components = relativePath.split(separator: "/")
        guard !relativePath.isEmpty,
              !relativePath.hasPrefix("/"),
              components.allSatisfy({ $0 != "." && $0 != ".." }) else {
            throw IllustratedMapAssetError.invalid("unsafe relative asset path: \(relativePath)")
        }
        return components.reduce(directory) { $0.appendingPathComponent(String($1)) }
    }

    private static func read(_ url: URL, relativePath: String) throws -> Data {
        do {
            return try Data(contentsOf: url, options: [.mappedIfSafe])
        } catch {
            throw IllustratedMapAssetError.missing(relativePath)
        }
    }

    private static func sha256(_ data: Data) -> String {
        SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
    }
}

struct IllustratedMapRenderer: View {
    static let compositionOrder: [IllustratedMapDrawLayer] = [
        .containerBackground,
        .overview,
        .initialTiles,
        .frameShadow,
        .frame
    ]

    var motionProfile: MotionProfile = .full
    var unlockedPlaceIDs: Set<String> = ["G2"]
    var onPlaceSelected: (String) -> Void = { _ in }
    @Environment(\.displayScale) private var displayScale
    @StateObject private var model = IllustratedMapRendererModel()
    @State private var viewport: IndividualMapViewportTransform?

    var body: some View {
        GeometryReader { geometry in
            let transform = viewport ?? IndividualMapViewportTransform(viewportSize: geometry.size)
            let mapImageReady = model.assets != nil
            ZStack {
                if let assets = model.assets {
                    artwork(assets, transform: transform)
                        .frame(width: geometry.size.width, height: geometry.size.height)
                        .allowsHitTesting(false)
                }
                IndividualMapGestureSurface(
                    state: model.presentationState,
                    transform: transform,
                    hitFixtureEnabled: hitFixtureEnabled,
                    lastHitWorldPoint: model.lastHitWorldPoint,
                    onPan: { delta in
                        viewport = (viewport ?? transform).panned(by: delta)
                    },
                    onZoom: { factor, focus, delta in
                        viewport = (viewport ?? transform).zoomed(by: factor, around: focus, pan: delta)
                    },
                    onTap: { point in
                        let currentTransform = viewport ?? transform
                        model.recordHit(at: point, using: currentTransform)
                        let worldPoint = currentTransform.screenToWorld(point)
                        if let place = IndividualPlaceManifest.places.first(where: {
                            IndividualMapPlaceMarkerGeometry.contains(worldPoint, for: $0)
                        }),
                           unlockedPlaceIDs.contains(place.id) {
                            onPlaceSelected(place.id)
                        }
                    }
                )
                ForEach(IndividualPlaceManifest.places.indices, id: \.self) { index in
                    let place = IndividualPlaceManifest.places[index]
                    let unlocked = unlockedPlaceIDs.contains(place.id)
                    let markerColor = unlocked
                        ? Color(red: 79 / 255, green: 181 / 255, blue: 165 / 255)
                        : Color(red: 125 / 255, green: 125 / 255, blue: 125 / 255)
                    let markerDiameter = IndividualMapPlaceMarkerGeometry.worldRadius * 2 * transform.contentScale
                    Button {
                        onPlaceSelected(place.id)
                    } label: {
                        Circle()
                            .fill(markerColor)
                            .frame(width: markerDiameter, height: markerDiameter)
                            .overlay {
                                Circle()
                                    .fill(Color.white)
                                    .frame(width: markerDiameter * IndividualMapPlaceMarkerGeometry.innerRadiusRatio,
                                           height: markerDiameter * IndividualMapPlaceMarkerGeometry.innerRadiusRatio)
                                    .overlay {
                                        Text("\(index + 1)")
                                            .font(.android(
                                                size: markerDiameter * IndividualMapPlaceMarkerGeometry.numberSizeToDiameterRatio,
                                                weight: .black
                                            ))
                                            .foregroundColor(markerColor)
                                    }
                            }
                    }
                    .buttonStyle(.plain)
                    .contentShape(Circle())
                    .disabled(!unlocked)
                    .accessibilityLabel(place.name)
                    .accessibilityValue(unlocked ? "Desbloqueado" : "Bloqueado")
                    .accessibilityIdentifier("individual.place.\(place.id)")
                    .position(transform.worldToScreen(place.bounds.center))
                    .opacity(mapImageReady ? 1 : 0)
                    .animation(mapMarkerRevealAnimation, value: mapImageReady)
                }
                if model.presentationState == .contentUnavailable {
                    VStack(spacing: 12) {
                        Text("No se pudo cargar el mapa.")
                            .font(.android(size: 18, weight: .bold))
                            .foregroundColor(.adoPurpleDeep)
                        Button("Reintentar") {
                            Task { await model.loadInitialAssetsIfNeeded() }
                        }
                        .font(.android(size: 16, weight: .bold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 22)
                        .padding(.vertical, 12)
                        .background(Color.adoPurpleDeep)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                        .accessibilityIdentifier("individual.map.retry")
                    }
                    .padding(24)
                    .background(.white.opacity(0.96))
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                    .accessibilityElement(children: .contain)
                    .accessibilityIdentifier("individual.map.loadError")
                    .zIndex(1)
                }
                if model.assets == nil, model.presentationState == .contentLoading {
                    HStack(spacing: 10) {
                        ProgressView()
                            .tint(.adoPurpleDeep)
                        Text("Cargando mapa…")
                            .font(.android(size: 16, weight: .bold))
                            .foregroundColor(.adoPurpleDeep)
                    }
                    .padding(.horizontal, 20)
                    .padding(.vertical, 14)
                    .background(.white.opacity(0.94))
                    .clipShape(Capsule())
                    .accessibilityElement(children: .combine)
                    .accessibilityIdentifier("individual.map.loading")
                    .zIndex(1)
                }
            }
            .clipped()
            .background(Color.white)
            .task {
                await model.loadInitialAssetsIfNeeded()
                model.updateViewport(viewport ?? transform, displayScale: displayScale)
            }
            .onChange(of: viewport) { value in
                if let value { model.updateViewport(value, displayScale: displayScale) }
            }
            .onChange(of: geometry.size) { size in
                viewport = (viewport ?? transform).resized(to: size)
            }
            .onDisappear { model.cancelViewportLoads() }
        }
    }

    private var mapMarkerRevealAnimation: Animation? {
        let duration = IllustratedMapRevealLedger.duration(for: motionProfile)
        return duration > 0 ? .linear(duration: duration) : nil
    }

    @ViewBuilder
    private func artwork(_ assets: IllustratedMapInitialAssets, transform: IndividualMapViewportTransform) -> some View {
        let container = transform.containerRect
        let mapRect = transform.mapRect
        let grid = IllustratedMapTileGrid(manifest: assets.manifest)
        let shadow = IllustratedMapFrameShadowProjection.metrics(
            sourceFrameSize: CGSize(width: assets.frame.width, height: assets.frame.height),
            destinationRect: container
        )
        ZStack {
            Path(container).fill(Color(red: 148 / 255, green: 192 / 255, blue: 55 / 255))
            resourceImage(assets.overview, key: "overview", rect: mapRect)
            ZStack {
                ForEach(model.tileImages.keys.sorted { $0.path < $1.path }, id: \.self) { key in
                    if let tile = model.tileImages[key] {
                        resourceImage(tile.image, key: key.path, rect: transform.screenRect(forWorldRect: grid.worldBounds(for: key, imageSize: CGSize(width: tile.image.width, height: tile.image.height))))
                    }
                }
            }
            .mask(Path(mapRect))
            resourceImage(assets.frame, key: "frame-shadow", rect: container)
                .shadow(color: .black.opacity(76 / 255), radius: shadow.blurRadius, x: 0, y: shadow.offsetY)
            resourceImage(assets.frame, key: "frame", rect: container)
        }
        .accessibilityHidden(true)
    }

    private func resourceImage(_ image: CGImage, key: String, rect: CGRect) -> some View {
        let resource = key == "frame-shadow" ? "frame" : key
        return IllustratedMapResourceImage(
            image: image,
            initialAlpha: model.revealAlpha(for: resource, profile: motionProfile),
            profile: motionProfile
        )
        .frame(width: rect.width, height: rect.height)
        .position(x: rect.midX, y: rect.midY)
    }

    private var hitFixtureEnabled: Bool {
        #if DEBUG
        return ProcessInfo.processInfo.arguments.contains("--map-gesture-fixture")
        #else
        return false
        #endif
    }
}

private struct IllustratedMapResourceImage: View {
    let image: CGImage
    let profile: MotionProfile
    @State private var playback: IllustratedMapRevealPlayback
    @State private var ticksEnabled: Bool

    init(image: CGImage, initialAlpha: Double, profile: MotionProfile) {
        self.image = image
        self.profile = profile
        _playback = State(initialValue: IllustratedMapRevealPlayback(
            initialAlpha: initialAlpha,
            profile: profile
        ))
        _ticksEnabled = State(initialValue: initialAlpha < 1 && profile != .off)
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 60, paused: !ticksEnabled)) { _ in
            let visibleAlpha = playback.alpha
            Image(decorative: image, scale: 1)
                .resizable()
                .opacity(visibleAlpha)
                .transaction { $0.animation = nil }
                .onChange(of: visibleAlpha) { alpha in
                    if alpha >= 1 { ticksEnabled = false }
                }
        }
        .onChange(of: profile) { value in
            playback.retarget(to: value)
            ticksEnabled = playback.isAnimating
        }
    }
}

enum IllustratedMapDrawLayer: Equatable {
    case containerBackground
    case overview
    case initialTiles
    case frameShadow
    case frame
}

struct IllustratedMapFrameShadowMetrics: Equatable {
    let blurRadius: CGFloat
    let offsetY: CGFloat
}

enum IllustratedMapFrameShadowProjection {
    static func metrics(sourceFrameSize: CGSize, destinationRect: CGRect) -> IllustratedMapFrameShadowMetrics {
        precondition(sourceFrameSize.width > 0 && sourceFrameSize.height > 0)
        let scaleX = destinationRect.width / sourceFrameSize.width
        let scaleY = destinationRect.height / sourceFrameSize.height
        return IllustratedMapFrameShadowMetrics(
            blurRadius: 18 * scaleX,
            offsetY: 7 * scaleY
        )
    }
}
