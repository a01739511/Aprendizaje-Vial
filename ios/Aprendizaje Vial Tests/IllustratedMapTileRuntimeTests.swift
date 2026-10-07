import Combine
import CoreGraphics
import Darwin
import XCTest
@testable import Aprendizaje_Vial

final class IllustratedMapTileRuntimeTests: XCTestCase {
    func testActiveMapRevealRetargetsProfilesFromVisibleAlphaUsingInjectedClock() {
        var time: TimeInterval = 0
        var reveal = IllustratedMapRevealPlayback(initialAlpha: 0, profile: .full, clock: { time })
        XCTAssertEqual(reveal.alpha, 0)
        time = 0.11
        XCTAssertEqual(reveal.alpha, 0.5, accuracy: 0.001)
        reveal.retarget(to: .reduced)
        XCTAssertEqual(reveal.alpha, 0.5, accuracy: 0.001)
        time = 0.165
        XCTAssertEqual(reveal.alpha, 0.75, accuracy: 0.001, "REDUCED advances half of the remaining alpha in 55 of its 110 ms.")
        reveal.retarget(to: .full)
        XCTAssertEqual(reveal.alpha, 0.75, accuracy: 0.001)
        time = 0.275
        XCTAssertEqual(reveal.alpha, 0.875, accuracy: 0.001, "FULL retargets from the visible alpha over a fresh 220 ms.")
        reveal.retarget(to: .off)
        XCTAssertEqual(reveal.alpha, 1)
        XCTAssertFalse(reveal.isAnimating)
        reveal.retarget(to: .full)
        XCTAssertEqual(reveal.alpha, 1, "A completed identity never replays after another profile change.")
    }
    @MainActor
    func testMixedViewportDecodeResultsSettleWithOverviewEvenWhenSuccessFinishesLast() async throws {
        let assets = try await IllustratedMapBundle.loadInitialAssetsOffMainThread()
        let transform = IndividualMapViewportTransform(viewportSize: CGSize(width: 640, height: 360), interactionScale: 8)
        let grid = IllustratedMapTileGrid(manifest: assets.manifest)
        let first = transform.screenToWorld(.zero)
        let last = transform.screenToWorld(CGPoint(x: 640, y: 360))
        let failureKey = try XCTUnwrap(grid.visibleTiles(in: CGRect(x: first.x, y: first.y, width: last.x - first.x, height: last.y - first.y), lod: -1).first)
        let fixtureTile = IllustratedMapDecodedTile(image: try XCTUnwrap(assets.initialTiles.first).image)
        let model = IllustratedMapRendererModel(initialAssetLoader: { assets }, tileLoader: { key in
            if key == failureKey { throw IllustratedMapTileDecodeError.unreadable(key.path) }
            try await Task.sleep(nanoseconds: 10_000_000)
            return fixtureTile
        })
        let fallback = expectation(description: "mixed results settle with overview")
        let observer = model.$presentationState.removeDuplicates().sink { state in
            if state == .contentReadyWithFallback { fallback.fulfill() }
        }
        await model.loadInitialAssetsIfNeeded()
        let retained = Set(model.tileImages.keys)
        model.updateViewport(transform)
        await fulfillment(of: [fallback], timeout: 2)
        XCTAssertEqual(model.presentationState, .contentReadyWithFallback)
        XCTAssertEqual(Set(model.tileImages.keys), retained)
        observer.cancel()
        model.cancelViewportLoads()
    }
    @MainActor
    func testMapProfileResponsiveViewportsAndBoundedTileCache() async throws {
        let before = try physicalFootprint()
        var sampledPeak = before
        var usage = rusage()
        let model = IllustratedMapRendererModel()
        let initialStarted = ProcessInfo.processInfo.systemUptime
        await model.loadInitialAssetsIfNeeded()
        let initialMilliseconds = (ProcessInfo.processInfo.systemUptime - initialStarted) * 1_000
        XCTAssertFalse(try XCTUnwrap(model.assets).loadedOnMainThread)
        sampledPeak = max(sampledPeak, try physicalFootprint())
        var largestCache = 0
        var longestUpdate = 0.0
        var longestReady = 0.0
        for size in [CGSize(width: 640, height: 360), CGSize(width: 800, height: 500), CGSize(width: 807, height: 393)] {
            for scale: CGFloat in [1, 2, 4, 8] {
                let started = ProcessInfo.processInfo.systemUptime
                model.updateViewport(IndividualMapViewportTransform(viewportSize: size, interactionScale: scale), displayScale: 3)
                longestUpdate = max(longestUpdate, (ProcessInfo.processInfo.systemUptime - started) * 1_000)
                let deadline = started + 5
                while model.presentationState == .contentLoading && ProcessInfo.processInfo.systemUptime < deadline {
                    sampledPeak = max(sampledPeak, try physicalFootprint())
                    try await Task.sleep(nanoseconds: 1_000_000)
                }
                XCTAssertEqual(model.presentationState, .contentReady)
                longestReady = max(longestReady, (ProcessInfo.processInfo.systemUptime - started) * 1_000)
                let cost = await model.cachedTileByteCost()
                largestCache = max(largestCache, cost)
                XCTAssertLessThanOrEqual(cost, model.tileCacheByteBudget)
            }
        }
        sampledPeak = max(sampledPeak, try physicalFootprint())
        XCTAssertGreaterThan(largestCache, 0, "The runtime must report the actual decoded tile cache cost.")
        XCTAssertEqual(getrusage(RUSAGE_SELF, &usage), 0)
        print("PS08_PROFILE initial_ms=\(initialMilliseconds) update_max_ms=\(longestUpdate) ready_max_ms=\(longestReady) footprint_before_bytes=\(before) footprint_sampled_peak_bytes=\(sampledPeak) process_maxrss_bytes=\(usage.ru_maxrss) cache_peak_bytes=\(largestCache) cache_budget_bytes=\(model.tileCacheByteBudget)")
        model.cancelViewportLoads()
    }

    private func physicalFootprint() throws -> UInt64 {
        var info = task_vm_info_data_t()
        var count = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.stride / MemoryLayout<integer_t>.stride)
        let result = withUnsafeMutablePointer(to: &info) { pointer in
            pointer.withMemoryRebound(to: integer_t.self, capacity: Int(count)) {
                task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &count)
            }
        }
        XCTAssertEqual(result, KERN_SUCCESS)
        return info.phys_footprint
    }
    @MainActor
    func testReadyViewportUsesDevicePixelDensityAndPublishesOnlyCompleteTileSets() async throws {
        let model = IllustratedMapRendererModel()
        var states: [IllustratedMapPresentationState] = []
        let ready = expectation(description: "visible tiles are complete")
        let observer = model.$presentationState.removeDuplicates().sink { state in
            states.append(state)
            if state == .contentReady { ready.fulfill() }
        }
        await model.loadInitialAssetsIfNeeded()
        model.updateViewport(IndividualMapViewportTransform(viewportSize: CGSize(width: 640, height: 360)), displayScale: 3)
        await fulfillment(of: [ready], timeout: 3)

        XCTAssertEqual(states.first, .shell)
        XCTAssertTrue(states.contains(.contentLoading))
        XCTAssertEqual(model.presentationState, .contentReady)
        XCTAssertEqual(Set(model.tileImages.keys.map(\.lod)), [-2])
        XCTAssertFalse(try XCTUnwrap(model.assets).loadedOnMainThread)
        observer.cancel()
    }
    func testNewMapResourceRevealsUsingMotionProfileAndNeverReplaysAfterReentry() {
        var ledger = IllustratedMapRevealLedger()
        ledger.publish(["tile-a"], at: 10)
        XCTAssertEqual(ledger.alpha(for: "tile-a", at: 10, profile: .full), 0, accuracy: 0.001)
        XCTAssertEqual(ledger.alpha(for: "tile-a", at: 10.11, profile: .full), 0.5, accuracy: 0.001)
        XCTAssertEqual(ledger.alpha(for: "tile-a", at: 10.11, profile: .reduced), 1, accuracy: 0.001)
        XCTAssertEqual(ledger.alpha(for: "tile-a", at: 10, profile: .off), 1)
        ledger.publish([], at: 11)
        ledger.publish(["tile-a", "tile-b"], at: 12)
        XCTAssertEqual(ledger.alpha(for: "tile-a", at: 12, profile: .full), 1)
        XCTAssertEqual(ledger.alpha(for: "tile-b", at: 12, profile: .full), 0)
    }
    @MainActor
    func testMapPublishesShellLoadingAndOverviewFallbackWhenViewportTileFails() async throws {
        let model = IllustratedMapRendererModel(tileLoader: { key in
            throw IllustratedMapTileDecodeError.unreadable(key.path)
        })
        XCTAssertEqual(model.presentationState, .shell)
        var states: [IllustratedMapPresentationState] = []
        let loaded = expectation(description: "viewport settles with overview fallback")
        let observer = model.$presentationState.sink { state in
            states.append(state)
            if state == .contentReadyWithFallback { loaded.fulfill() }
        }
        await model.loadInitialAssetsIfNeeded()
        XCTAssertFalse(try XCTUnwrap(model.assets).loadedOnMainThread)
        let retainedPaths = Set(model.tileImages.keys.map(\.path))
        model.updateViewport(IndividualMapViewportTransform(
            viewportSize: CGSize(width: 640, height: 360), interactionScale: 8
        ))
        await fulfillment(of: [loaded], timeout: 3)

        XCTAssertEqual(states.first, .shell)
        XCTAssertTrue(states.contains(.contentLoading))
        XCTAssertEqual(model.presentationState, .contentReadyWithFallback)
        XCTAssertEqual(Set(model.tileImages.keys.map(\.path)), retainedPaths)
        observer.cancel()
    }
    func testDecodedTileCacheEvictsLeastRecentlyUsedEntriesByByteCost() async {
        let cache = IllustratedMapByteCostCache<String, String>(byteBudget: 100)
        await cache.insert("a", for: "a", cost: 60)
        await cache.insert("b", for: "b", cost: 35)
        _ = await cache.value(for: "a")
        await cache.insert("c", for: "c", cost: 40)

        let leastRecentlyUsed = await cache.value(for: "b")
        let first = await cache.value(for: "a")
        let newest = await cache.value(for: "c")
        let cost = await cache.currentCost

        XCTAssertNil(leastRecentlyUsed)
        XCTAssertEqual(first, "a")
        XCTAssertEqual(newest, "c")
        XCTAssertLessThanOrEqual(cost, 100)
    }
}
