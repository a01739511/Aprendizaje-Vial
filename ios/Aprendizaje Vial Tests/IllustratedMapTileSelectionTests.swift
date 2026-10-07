import CoreGraphics
import XCTest
@testable import Aprendizaje_Vial

final class IllustratedMapTileSelectionTests: XCTestCase {
    func testTileSelectionIncludesPackagedPaddingAcrossWorldTileBoundary() {
        let grid = IllustratedMapTileGrid(
            worldWidth: 2_048,
            worldHeight: 1_024,
            baseTileWorldSize: 1_024,
            paddingWorld: 64,
            minimumLOD: 0,
            maximumLOD: 0,
            pathsByLOD: [0: ["tile-c0000-r0000.webp", "tile-c0001-r0000.webp"]]
        )

        let tiles = grid.visibleTiles(in: CGRect(x: 1_024, y: 0, width: 1, height: 1), lod: 0)

        XCTAssertEqual(tiles.map(\.column), [0, 1])
        XCTAssertEqual(tiles.map(\.row), [0, 0])
        XCTAssertEqual(tiles.map(\.path), ["tile-c0000-r0000.webp", "tile-c0001-r0000.webp"])
    }

    func testSelectionReusesTileSetInsideSafeWindowAndRecomputesAfterCrossing() {
        let grid = makeGrid(
            worldWidth: 4_096,
            worldHeight: 2_048,
            columns: 4,
            rows: 2
        )
        var controller = IllustratedMapTileSelectionController()

        let first = controller.select(
            viewport: CGRect(x: 100, y: 100, width: 800, height: 800),
            lod: 0,
            grid: grid
        )
        let insideWindow = controller.select(
            viewport: CGRect(x: 120, y: 110, width: 800, height: 800),
            lod: 0,
            grid: grid
        )
        let afterCrossing = controller.select(
            viewport: CGRect(x: 1_200, y: 100, width: 800, height: 800),
            lod: 0,
            grid: grid
        )

        XCTAssertTrue(first === insideWindow)
        XCTAssertFalse(first === afterCrossing)
    }

    func testVisibleTileRequestsAreOrderedBeforePrefetchRequests() {
        let visible = IllustratedMapTileKey(path: "visible.webp", lod: -2, column: 0, row: 0)
        let prefetch = IllustratedMapTileKey(path: "prefetch.webp", lod: -1, column: 1, row: 0)
        let plan = IllustratedMapTileRequestPlan(
            visibleKeys: [visible],
            prefetchKeys: [prefetch]
        )

        XCTAssertEqual(plan.orderedRequests.map(\.key), [visible, prefetch])
        XCTAssertEqual(plan.orderedRequests.map(\.priority), [.visible, .prefetch])
    }


    @MainActor
    func testCancelledRequestIsNotReportedAsATileFailure() async {
        let gate = IllustratedTileLoadGate()
        let failure = expectation(description: "actual decode failure")
        let cancelled = expectation(description: "obsolete request settles")
        var failedKeys: [String] = []
        let coordinator = IllustratedMapTileRequestCoordinator<String, String>(
            loader: { key in
                if key == "failed" { throw CocoaError(.fileReadUnknown) }
                return await gate.load(key)
            },
            onCompletion: { _, _ in },
            onSettled: { key, _ in if key == "old" { cancelled.fulfill() } },
            onFailure: { key in failedKeys.append(key); failure.fulfill() }
        )
        coordinator.update(keys: ["old"])
        await gate.waitUntilStarted("old")
        coordinator.update(keys: ["failed"])
        await fulfillment(of: [failure], timeout: 1)
        await gate.release("old")
        await fulfillment(of: [cancelled], timeout: 1)
        XCTAssertEqual(failedKeys, ["failed"])
        coordinator.cancelAll()
    }

    @MainActor
    func testTileLoadsRespectTheConcurrencyLimitAndQueuePrefetchBehindVisible() async {
        let gate = IllustratedTileLoadGate()
        let coordinator = IllustratedMapTileRequestCoordinator<String, String>(
            loader: { key in await gate.load(key) }, onCompletion: { _, _ in }
        )
        coordinator.update(keys: ["visible-1", "visible-2", "prefetch"])
        await gate.waitUntilStarted("visible-1")
        await gate.waitUntilStarted("visible-2")
        // The actor barrier observes starts after both visible tasks have entered the loader.
        for _ in 0..<20 { await Task.yield() }
        let beforeRelease = await gate.startedKeys
        XCTAssertEqual(beforeRelease, ["visible-1", "visible-2"])

        await gate.release("visible-1")
        await gate.waitUntilStarted("prefetch")
        await gate.release("visible-2")
        await gate.release("prefetch")
        coordinator.cancelAll()
    }

    @MainActor
    func testCancelledOutOfViewportLoadCannotPublishLateCompletion() async {
        let gate = IllustratedTileLoadGate()
        let oldSettled = expectation(description: "cancelled tile settles")
        let newSettled = expectation(description: "current tile settles")
        var completedKeys: [String] = []
        let coordinator = IllustratedMapTileRequestCoordinator<String, String>(
            loader: { key in await gate.load(key) },
            onCompletion: { key, _ in completedKeys.append(key) },
            onSettled: { key, _ in
                if key == "old" { oldSettled.fulfill() }
                if key == "new" { newSettled.fulfill() }
            }
        )

        coordinator.update(keys: ["old"])
        await gate.waitUntilStarted("old")
        coordinator.update(keys: ["new"])
        await gate.waitUntilStarted("new")
        await gate.release("old")
        await fulfillment(of: [oldSettled], timeout: 2)
        XCTAssertTrue(completedKeys.isEmpty)
        await gate.release("new")
        await fulfillment(of: [newSettled], timeout: 2)
        XCTAssertEqual(completedKeys, ["new"])
    }

    private func makeGrid(
        worldWidth: CGFloat,
        worldHeight: CGFloat,
        columns: Int,
        rows: Int
    ) -> IllustratedMapTileGrid {
        let paths = (0..<rows).flatMap { row in
            (0..<columns).map { column in "tile-c\(column)-r\(row).webp" }
        }
        return IllustratedMapTileGrid(
            worldWidth: worldWidth,
            worldHeight: worldHeight,
            baseTileWorldSize: 1_024,
            paddingWorld: 64,
            minimumLOD: 0,
            maximumLOD: 0,
            pathsByLOD: [0: paths]
        )
    }
}

private actor IllustratedTileLoadGate {
    private var continuations: [String: CheckedContinuation<String, Never>] = [:]
    private var started: Set<String> = []
    private var startWaiters: [String: [CheckedContinuation<Void, Never>]] = [:]

    var startedKeys: Set<String> { started }

    func load(_ key: String) async -> String {
        await withCheckedContinuation { continuation in
            continuations[key] = continuation
            started.insert(key)
            startWaiters.removeValue(forKey: key)?.forEach { $0.resume() }
        }
    }

    func waitUntilStarted(_ key: String) async {
        if started.contains(key) { return }
        await withCheckedContinuation { continuation in
            startWaiters[key, default: []].append(continuation)
        }
    }

    func release(_ key: String) {
        continuations.removeValue(forKey: key)?.resume(returning: key)
    }
}
