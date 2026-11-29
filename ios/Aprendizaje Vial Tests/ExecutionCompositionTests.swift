import AVFoundation
import CryptoKit
import XCTest
@testable import Aprendizaje_Vial

@MainActor
final class ExecutionCompositionTests: XCTestCase {
    private var savedMusicPreference: Any?

    override func setUp() {
        super.setUp()
        savedMusicPreference = UserDefaults.standard.object(forKey: "audio.music.enabled")
        UserDefaults.standard.removeObject(forKey: "audio.music.enabled")
    }

    override func tearDown() {
        if let savedMusicPreference {
            UserDefaults.standard.set(savedMusicPreference, forKey: "audio.music.enabled")
        } else {
            UserDefaults.standard.removeObject(forKey: "audio.music.enabled")
        }
        super.tearDown()
    }
    private func makeExpectedSettings(
        musicEnabled: Bool = true,
        playerCount: Int = 2,
        teamMode: TeamMode = .noTeams,
        roundCount: Int = 2
    ) -> RunSettings {
        var settings = RunSettings(musicEnabled: musicEnabled)
        settings.playerCount = playerCount
        settings.teamMode = teamMode
        settings.roundCount = roundCount
        return settings
    }

    func testMiniGameCatalogMatchesAndroidEntriesAndRejectsDuplicateIDs() {
        let expected = [
            MiniGameDefinition(id: "memorama", title: "Memorama", accentARGB: 0xFF7A45A7, artworkKey: "minigame_memorama"),
            MiniGameDefinition(id: "carrera-reacciones", title: "Carrera de Reacciones", accentARGB: 0xFF1B2DBA, artworkKey: "minigame_carrera_reacciones")
        ]

        XCTAssertEqual(MiniGameCatalog.android.games, expected)
        XCTAssertEqual(Set(MiniGameCatalog.android.games.map(\.id)).count, 2)
        XCTAssertNil(MiniGameCatalog(games: [expected[0], expected[0]]))
    }

    func testMiniGameSelectionNormalizesAndTogglesInStableAndroidOrder() {
        let available = Set(["memorama", "cruza-calle", "puntos-calma", "frena-tiempo"])
        let normalized = MiniGameSelectionState.normalized(
            selectedIDs: ["unknown", "memorama", "memorama", "cruza-calle", "puntos-calma"],
            availableIDs: available,
            requiredCount: 2
        )

        XCTAssertEqual(normalized.selectedIDs, ["memorama", "cruza-calle"])
        XCTAssertTrue(normalized.canPlay)
        XCTAssertEqual(
            normalized.toggling("memorama", availableIDs: available).selectedIDs,
            ["cruza-calle"],
            "Toggling a selected game revokes it without disturbing the remaining order."
        )
        XCTAssertEqual(
            normalized.toggling("puntos-calma", availableIDs: available).selectedIDs,
            ["cruza-calle", "puntos-calma"],
            "At the limit, Android evicts the oldest selection before appending the new game."
        )
        XCTAssertEqual(
            normalized.toggling("unknown", availableIDs: available),
            normalized,
            "Unknown IDs must be ignored."
        )
        XCTAssertFalse(
            MiniGameSelectionState.normalized(
                selectedIDs: ["memorama"],
                availableIDs: available,
                requiredCount: 3
            ).canPlay
        )
    }

    func testMiniGameRandomSelectionIsExactUniqueAndReproducibleForAndroidRoundCounts() {
        let available = MiniGameCatalog.android.games.map(\.id)

        for roundCount in [1, 2] {
            let first = MiniGameRoundSelector.selectGameIDs(
                availableGameIDs: available,
                totalRounds: roundCount,
                seed: 42
            )
            let repeated = MiniGameRoundSelector.selectGameIDs(
                availableGameIDs: available,
                totalRounds: roundCount,
                seed: 42
            )
            XCTAssertEqual(first, repeated)
            XCTAssertEqual(first?.count, roundCount)
            XCTAssertEqual(Set(first ?? []).count, roundCount)
            XCTAssertTrue(first?.allSatisfy(available.contains) ?? false)
        }

        XCTAssertNil(MiniGameRoundSelector.selectGameIDs(availableGameIDs: available, totalRounds: 3, seed: 42))
        XCTAssertNil(MiniGameRoundSelector.selectGameIDs(availableGameIDs: [], totalRounds: 1, seed: 42))
        XCTAssertNil(MiniGameRoundSelector.selectGameIDs(availableGameIDs: [""], totalRounds: 1, seed: 42))
        XCTAssertNil(MiniGameRoundSelector.selectGameIDs(availableGameIDs: ["a", "a", "b"], totalRounds: 3, seed: 42))
        XCTAssertNil(MiniGameRoundSelector.selectGameIDs(availableGameIDs: ["a", "b", "c"], totalRounds: 5, seed: 42))
    }

    func testMiniGameHandoffPersistsValidatedOrderBeforeCallingThePlaySeam() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.roundCount = 2
        XCTAssertTrue(composition.navigate(to: .miniGames))

        var callbacks: [[String]] = []
        XCTAssertFalse(
            composition.confirmMiniGameSelection(
                ["unknown", "memorama", "memorama"],
                onReady: { callbacks.append($0) }
            )
        )
        XCTAssertTrue(callbacks.isEmpty)

        let expected = ["memorama", "carrera-reacciones"]
        var storeObservedInsideCallback: [String] = []
        XCTAssertTrue(
            composition.confirmMiniGameSelection(
                ["unknown", "memorama", "carrera-reacciones"],
                onReady: { ids in
                    storeObservedInsideCallback = composition.selectionStore.selectedIDs
                    callbacks.append(ids)
                }
            )
        )
        XCTAssertEqual(composition.selectionStore.selectedIDs, expected)
        XCTAssertEqual(storeObservedInsideCallback, expected)
        XCTAssertEqual(callbacks, [expected])
        XCTAssertEqual(composition.route, .miniGames, "R12 exposes the seam; R13 owns cup navigation.")
    }

    func testMiniGameArtworkCopiesMatchAndroidBytes() throws {
        let expectedAssets = [
            ("minigame_memorama", 1_688_783, "d963232367471661a1fb56d6520596b28c453d60e0d6a5dbf6fa030af037f166"),
            ("minigame_cruza_calle", 1_710_788, "3a46c255b1f99168c8150a77d39da330ceacd3ca830900a0f05870c32e1d1141"),
            ("minigame_puntos_calma", 1_765_669, "bd9ef01266e00b22b2e27e969bb11493fb92c5a7fdd18951aabf9b5a2a7d3e48"),
            ("minigame_frena_tiempo", 1_936_008, "f4b64fec3b6eaa0b40f5413034f03c4d69b2f01177cd9507162c7674eb55d7ce")
        ]

        for (name, byteCount, hash) in expectedAssets {
            let url = try XCTUnwrap(
                Bundle.main.url(forResource: name, withExtension: "png", subdirectory: "MiniGameAssets"),
                "The exact Android \(name) artwork must be packaged for the iOS selector."
            )
            let data = try Data(contentsOf: url)
            XCTAssertEqual(data.count, byteCount, name)
            XCTAssertEqual(Self.sha256(data), hash, name)
            let image = try XCTUnwrap(UIImage(data: data)?.cgImage, name)
            XCTAssertEqual(image.width, 1_254, name)
            XCTAssertEqual(image.height, 1_254, name)
        }
    }

    func testManifestAndIndependentPlaceProgression() {
        let places = IndividualPlaceManifest.places
        XCTAssertEqual(places.map(\.id), ["G2", "G9"])
        XCTAssertEqual(places.map(\.name), ["ESCUELA", "Escuela de manejo"])
        XCTAssertEqual(places.map(\.gameID), ["cruza-calle", "puntos-calma"])
        XCTAssertEqual(places.map(\.bounds), [
            IndividualPlaceBounds(x: 2_413, y: 8_285, width: 512, height: 512),
            IndividualPlaceBounds(x: 9_388, y: 2_412, width: 512, height: 512)
        ])
        for place in places {
            XCTAssertEqual(place.levels.map(\.level), [1, 2, 3, 4, 5])
            XCTAssertEqual(place.levels.map(\.difficulty), [
                "nivel-1", "nivel-2", "nivel-3", "nivel-4", "nivel-5"
            ])
            XCTAssertEqual(Set(place.levels.map(\.difficulty)).count, 5)
        }

        var progression = IndividualPlaceProgression()
        XCTAssertEqual(progression.selectableLevels(for: "G2"), [1])
        XCTAssertEqual(progression.selectableLevels(for: "G9"), [1])
        XCTAssertFalse(progression.isPlaceUnlocked("G11"))
        XCTAssertNil(progression.popupState(for: "L01"))
        for level in 1...5 {
            guard let launch = progression.selectLevel(placeID: "G2", level: level) else {
                XCTFail("Every G2 level must become selectable only after its predecessor completes.")
                return
            }
            XCTAssertTrue(progression.acceptResult(IndividualGameResult(context: launch, status: .completed)))
        }
        XCTAssertEqual(progression.selectableLevels(for: "G9"), [1])
        XCTAssertEqual(progression.selectableLevels(for: "G2"), [1, 2, 3, 4, 5])
        for level in 1...5 {
            guard let launch = progression.selectLevel(placeID: "G9", level: level) else {
                XCTFail("Every G9 level must become selectable only after its predecessor completes.")
                return
            }
            XCTAssertTrue(progression.acceptResult(IndividualGameResult(context: launch, status: .completed)))
        }
        XCTAssertEqual(progression.selectableLevels(for: "G9"), [1, 2, 3, 4, 5])
    }

    func testTerminalResultValidationUsesOnlyTheCurrentIndividualLaunch() {
        var progression = IndividualPlaceProgression()
        XCTAssertNil(progression.selectLevel(placeID: "G2", level: 2), "Skipped levels cannot launch.")
        XCTAssertTrue(progression.isPlaceUnlocked("G9"), "Every manifest place is available from the start.")
        XCTAssertNil(progression.selectLevel(placeID: "L01", level: 1), "Unknown map slots cannot launch.")

        guard let firstLaunch = progression.selectLevel(placeID: "G2", level: 1) else {
            XCTFail("The unlocked G2 level should provide a launch context.")
            return
        }
        XCTAssertEqual(firstLaunch.contractVersion, 1)
        XCTAssertEqual(firstLaunch.flow, .individual)
        XCTAssertEqual(firstLaunch.placeID, "G2")
        XCTAssertEqual(firstLaunch.gameID, "cruza-calle")
        XCTAssertEqual(firstLaunch.level, 1)
        XCTAssertEqual(firstLaunch.difficulty, "nivel-1")

        let validResult = IndividualGameResult(context: firstLaunch, status: .completed)
        XCTAssertTrue(progression.acceptResult(validResult))
        XCTAssertEqual(progression.maxLevelCompleted(for: "G2"), 1)
        XCTAssertFalse(progression.acceptResult(validResult), "A terminal result must be consumed once.")

        guard let currentLaunch = progression.selectLevel(placeID: "G2", level: 2) else {
            XCTFail("The next unlocked level should be launchable after level one completes.")
            return
        }
        let staleResult = IndividualGameResult(context: firstLaunch, status: .completed)
        XCTAssertFalse(progression.acceptResult(staleResult), "A result from the previous session cannot complete this launch.")
        XCTAssertEqual(progression.maxLevelCompleted(for: "G2"), 1)

        let foreignContexts = [
            IndividualGameLaunchContext(contractVersion: 2, sessionID: currentLaunch.sessionID, gameID: currentLaunch.gameID, flow: .individual, placeID: currentLaunch.placeID, level: currentLaunch.level, difficulty: currentLaunch.difficulty),
            IndividualGameLaunchContext(contractVersion: 1, sessionID: currentLaunch.sessionID, gameID: currentLaunch.gameID, flow: .multiplayer, placeID: currentLaunch.placeID, level: currentLaunch.level, difficulty: currentLaunch.difficulty),
            IndividualGameLaunchContext(contractVersion: 1, sessionID: "foreign-session", gameID: currentLaunch.gameID, flow: .individual, placeID: currentLaunch.placeID, level: currentLaunch.level, difficulty: currentLaunch.difficulty),
            IndividualGameLaunchContext(contractVersion: 1, sessionID: currentLaunch.sessionID, gameID: "otra-prueba", flow: .individual, placeID: currentLaunch.placeID, level: currentLaunch.level, difficulty: currentLaunch.difficulty),
            IndividualGameLaunchContext(contractVersion: 1, sessionID: currentLaunch.sessionID, gameID: currentLaunch.gameID, flow: .individual, placeID: "G9", level: currentLaunch.level, difficulty: currentLaunch.difficulty),
            IndividualGameLaunchContext(contractVersion: 1, sessionID: currentLaunch.sessionID, gameID: currentLaunch.gameID, flow: .individual, placeID: currentLaunch.placeID, level: 3, difficulty: "nivel-3"),
            IndividualGameLaunchContext(contractVersion: 1, sessionID: currentLaunch.sessionID, gameID: currentLaunch.gameID, flow: .individual, placeID: currentLaunch.placeID, level: currentLaunch.level, difficulty: "nivel-3")
        ]
        for context in foreignContexts {
            XCTAssertFalse(progression.acceptResult(IndividualGameResult(context: context, status: .completed)))
        }
        XCTAssertFalse(progression.acceptResult(IndividualGameResult(context: currentLaunch, status: .cancelled)))
        XCTAssertFalse(progression.acceptResult(IndividualGameResult(context: currentLaunch, status: .error)))
        XCTAssertFalse(progression.acceptResult(IndividualGameResult(context: currentLaunch, status: .completed, errorMessage: "failed")))
        XCTAssertEqual(progression.maxLevelCompleted(for: "G2"), 1)

        guard let retryLaunch = progression.selectLevel(placeID: "G2", level: 2) else {
            XCTFail("An invalid terminal result must leave the next level retryable.")
            return
        }
        XCTAssertTrue(progression.acceptResult(IndividualGameResult(context: retryLaunch, status: .completed)))
        XCTAssertEqual(progression.maxLevelCompleted(for: "G2"), 2)
    }

    func testInvalidTerminalResultsAgainstCurrentLaunchDoNotAdvanceProgress() {
        let invalidResults: [(String, (IndividualGameLaunchContext) -> IndividualGameResult)] = [
            ("ERROR", { IndividualGameResult(context: $0, status: .error) }),
            ("COMPLETED with errorMessage", {
                IndividualGameResult(context: $0, status: .completed, errorMessage: "failed")
            })
        ]

        for (description, makeResult) in invalidResults {
            var progression = IndividualPlaceProgression()
            guard let launch = progression.selectLevel(placeID: "G2", level: 1) else {
                XCTFail("G2 level one should provide a current individual launch for \(description).")
                continue
            }
            XCTAssertEqual(launch.contractVersion, 1)
            XCTAssertEqual(launch.flow, .individual)
            XCTAssertEqual(progression.activeLaunch, launch, "The invalid result should be presented while its launch remains current.")
            let invalidResult = makeResult(launch)

            XCTAssertFalse(
                progression.acceptResult(invalidResult),
                "The current launch must reject \(description) results."
            )
            XCTAssertEqual(progression.maxLevelCompleted(for: "G2"), 0)
            XCTAssertEqual(progression.maxLevelCompleted(for: "G2"), 0)
        }
    }

    func testIndividualProgressSurvivesMapNavigationButStartsEmptyInANewComposition() {
        let activeComposition = AppComposition()
        guard let context = activeComposition.selectIndividualLevel(placeID: "G2", level: 1) else {
            XCTFail("An unlocked level should produce an in-memory launch context.")
            return
        }
        XCTAssertTrue(activeComposition.acceptIndividualResult(
            IndividualGameResult(context: context, status: .completed)
        ))
        XCTAssertEqual(activeComposition.individualProgression.maxLevelCompleted(for: "G2"), 1)
        XCTAssertEqual(activeComposition.individualProgression.selectableLevels(for: "G2"), [1, 2])
        XCTAssertEqual(activeComposition.individualProgression.maxLevelCompleted(for: "G9"), 0)

        XCTAssertTrue(activeComposition.navigate(to: .individual))
        XCTAssertEqual(activeComposition.handleBack(), .navigated(.home))
        XCTAssertTrue(activeComposition.navigate(to: .individual))
        XCTAssertEqual(activeComposition.individualProgression.maxLevelCompleted(for: "G2"), 1)

        let freshComposition = AppComposition()
        XCTAssertEqual(freshComposition.individualProgression.maxLevelCompleted(for: "G2"), 0)
        XCTAssertEqual(freshComposition.individualProgression.maxLevelCompleted(for: "G2"), 0)
        XCTAssertEqual(freshComposition.individualProgression.maxLevelCompleted(for: "G9"), 0)
    }

    func testIllustratedMapBundleIsPackagedForRuntimeLoading() {
        let manifestURL = Bundle.main.url(
            forResource: "ios-illustrated-map-integrity",
            withExtension: "json",
            subdirectory: "IndividualMapAssets"
        )

        XCTAssertNotNil(
            manifestURL,
            "The illustrated map integrity manifest must ship with the app so runtime loading can verify its assets."
        )
    }

    func testIllustratedMapManifestAndLODIndexesMatchContract() throws {
        let (manifest, packageDirectory) = try packagedIllustratedMapManifest()
        XCTAssertEqual(manifest.schemaVersion, 1)
        XCTAssertEqual(manifest.mapVersion, "individual-terra-illustrated-v5")
        XCTAssertEqual(manifest.worldWidth, 19_456)
        XCTAssertEqual(manifest.worldHeight, 12_288)
        XCTAssertEqual(manifest.baseTileWorldSize, 1_024)
        XCTAssertEqual(manifest.tilePixelSize, 512)
        XCTAssertEqual(manifest.paddingWorld, 64)
        XCTAssertEqual(manifest.containerPaddingWorld, 1_780)
        XCTAssertEqual(manifest.minimumLod, -4)
        XCTAssertEqual(manifest.maximumLod, 0)
        XCTAssertEqual(manifest.tileCount, 311)
        XCTAssertEqual(manifest.tilePayloadBytes, 37_860_056)
        XCTAssertEqual(manifest.overviewBytes, 2_176_960)
        XCTAssertEqual(manifest.illustratedImagePayloadBytes, 40_037_016)
        XCTAssertEqual(manifest.artifacts.count, 317)
        XCTAssertEqual(Set(manifest.artifacts.map(\.path)).count, 317)
        XCTAssertEqual(
            Dictionary(grouping: manifest.artifacts, by: \.role).mapValues(\.count),
            ["android-manifest": 1, "overview": 1, "tile": 311, "frame": 1, "place-front-artwork": 1, "place-front-pin": 1, "place-driving-track": 1]
        )

        let expectedLods: [(lod: Int, columns: Int, rows: Int, halo: Int, count: Int)] = [
            (-4, 2, 1, 2, 2),
            (-3, 3, 2, 4, 6),
            (-2, 5, 3, 8, 15),
            (-1, 10, 6, 16, 60),
            (0, 19, 12, 32, 228)
        ]
        let expectedHalos = Dictionary(uniqueKeysWithValues: expectedLods.map { ($0.lod, $0.halo) })
        XCTAssertEqual(manifest.lods.count, expectedLods.count)

        for (lod, expected) in zip(manifest.lods, expectedLods) {
            XCTAssertEqual(lod.lod, expected.lod)
            XCTAssertEqual(lod.columns, expected.columns)
            XCTAssertEqual(lod.rows, expected.rows)
            XCTAssertEqual(lod.tileCount, expected.count)
            XCTAssertEqual(lod.tileCount, lod.columns * lod.rows)
            XCTAssertEqual(lod.tilePaths.count, expected.count)
            XCTAssertEqual(Set(lod.tilePaths).count, expected.count)
            XCTAssertEqual(lod.indexSha256.count, 64)
        }

        let androidManifestData = try? Data(contentsOf: packageDirectory.appendingPathComponent(manifest.sourceManifest.path))
        let androidManifest = androidManifestData.flatMap {
            try? JSONSerialization.jsonObject(with: $0) as? [String: Any]
        }
        let androidLODs = androidManifest?["lods"] as? [[String: Any]] ?? []
        XCTAssertEqual(androidLODs.count, manifest.lods.count)
        for (sourceLOD, indexedLOD) in zip(androidLODs, manifest.lods) {
            XCTAssertEqual(sourceLOD["lod"] as? Int, indexedLOD.lod)
            XCTAssertEqual(sourceLOD["indexSha256"] as? String, indexedLOD.indexSha256)
            XCTAssertEqual(sourceLOD["tileCount"] as? Int, indexedLOD.tileCount)
        }
        XCTAssertEqual(packageDirectory.lastPathComponent, "IndividualMapAssets")
    }

    func testIllustratedMapArtifactsMatchHashesDimensionsAndDecode() throws {
        let (manifest, packageDirectory) = try packagedIllustratedMapManifest()
        let expectedPopupArtwork: [(path: String, role: String, bytes: Int, width: Int, height: Int, sha256: String)] = [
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
        for expected in expectedPopupArtwork {
            let artifact = try XCTUnwrap(
                manifest.artifacts.first(where: { $0.path == expected.path }),
                "Android popup artwork must be present in the integrity inventory: \(expected.path)"
            )
            XCTAssertEqual(artifact.role, expected.role, expected.path)
            XCTAssertEqual(artifact.bytes, expected.bytes, expected.path)
            XCTAssertEqual(artifact.pixelWidth, expected.width, expected.path)
            XCTAssertEqual(artifact.pixelHeight, expected.height, expected.path)
            XCTAssertEqual(artifact.sha256, expected.sha256, expected.path)
        }
        let expectedPaths = Set(manifest.artifacts.map(\.path) + [manifest.integrityManifestPath])
        guard let enumerator = FileManager.default.enumerator(at: packageDirectory, includingPropertiesForKeys: [.isDirectoryKey]) else {
            XCTFail("The app bundle must contain a traversable illustrated map package.")
            return
        }
        var actualPaths = Set<String>()
        for case let url as URL in enumerator {
            if (try? url.resourceValues(forKeys: [.isDirectoryKey]).isDirectory) == true { continue }
            actualPaths.insert(String(url.path.dropFirst(packageDirectory.path.count + 1)))
        }
        XCTAssertEqual(actualPaths, expectedPaths, "The runtime package must contain no missing or extra files.")

        let expectedHalos = [-4: 2, -3: 4, -2: 8, -1: 16, 0: 32]
        for artifact in manifest.artifacts where artifact.role == "tile" {
            let expectedPixelSize = 512 + 2 * (expectedHalos[artifact.lod ?? 99] ?? -512)
            XCTAssertEqual(artifact.pixelWidth, expectedPixelSize, artifact.path)
            XCTAssertEqual(artifact.pixelHeight, expectedPixelSize, artifact.path)
        }

        for artifact in manifest.artifacts {
            do {
                let url = try IllustratedMapBundle.assetURL(for: artifact, in: packageDirectory)
                let data = try Data(contentsOf: url)
                XCTAssertEqual(data.count, artifact.bytes, artifact.path)
                XCTAssertEqual(
                    SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined(),
                    artifact.sha256,
                    artifact.path
                )
            } catch {
                XCTFail("The bytes listed in the inventory must be available for \(artifact.path): \(error)")
            }
        }

        for artifact in manifest.artifacts where artifact.role != "android-manifest" {
            do {
                let image = try IllustratedMapBundle.decodeForContractTest(artifact, in: packageDirectory)
                XCTAssertEqual(image.width, artifact.pixelWidth, artifact.path)
                XCTAssertEqual(image.height, artifact.pixelHeight, artifact.path)
            } catch {
                XCTFail("Image I/O must decode \(artifact.path): \(error)")
            }
        }
        XCTAssertEqual(
            manifest.frame.sha256,
            "a788357855ecb868ed9d13eb30323c4903c9dd9c13272eebb2f9a3e6904daf29"
        )
    }

    func testIllustratedMapGeometryRoundTripsWorldAndScreenCoordinates() throws {
        let (manifest, _) = try packagedIllustratedMapManifest()
        let mapWorldBounds = CGRect(
            x: 0,
            y: 0,
            width: CGFloat(manifest.worldWidth),
            height: CGFloat(manifest.worldHeight)
        )
        let g2WorldBounds = CGRect(x: 2_413, y: 8_285, width: 512, height: 512)
        XCTAssertTrue(mapWorldBounds.contains(g2WorldBounds))

        let transform = IndividualMapWorldTransform(
            viewportSize: CGSize(width: 852, height: 393),
            mapWorldSize: CGSize(width: CGFloat(manifest.worldWidth), height: CGFloat(manifest.worldHeight)),
            containerPaddingWorld: CGFloat(manifest.containerPaddingWorld)
        )
        let viewportBounds = CGRect(origin: .zero, size: transform.viewportSize)
        XCTAssertTrue(viewportBounds.contains(transform.containerRect))
        XCTAssertTrue(transform.containerRect.contains(transform.mapRect))
        let g2ScreenBounds = transform.screenRect(forWorldRect: g2WorldBounds)
        XCTAssertTrue(transform.mapRect.contains(g2ScreenBounds))

        let worldPoint = CGPoint(x: g2WorldBounds.midX, y: g2WorldBounds.midY)
        let roundTrip = transform.screenToWorld(transform.worldToScreen(worldPoint))
        XCTAssertEqual(roundTrip.x, worldPoint.x, accuracy: 0.000_001)
        XCTAssertEqual(roundTrip.y, worldPoint.y, accuracy: 0.000_001)
    }

    func testIllustratedMapRendererUsesAndroidLayerOrder() {
        XCTAssertEqual(
            IllustratedMapRenderer.compositionOrder,
            [.containerBackground, .overview, .initialTiles, .frameShadow, .frame]
        )
    }

    func testIllustratedMapFrameShadowUsesSourceImageProjection() throws {
        let (manifest, _) = try packagedIllustratedMapManifest()
        let sourceFrameSize = CGSize(
            width: CGFloat(try XCTUnwrap(manifest.frame.pixelWidth)),
            height: CGFloat(try XCTUnwrap(manifest.frame.pixelHeight))
        )
        let transform = IndividualMapWorldTransform(viewportSize: CGSize(width: 852, height: 393))

        let renderedShadow = IllustratedMapFrameShadowProjection.metrics(
            sourceFrameSize: sourceFrameSize,
            destinationRect: transform.containerRect
        )
        let scaleX = transform.containerRect.width / sourceFrameSize.width
        let scaleY = transform.containerRect.height / sourceFrameSize.height
        let expectedBlurRadius = 18 * scaleX
        let expectedOffsetY = 7 * scaleY

        XCTAssertEqual(renderedShadow.blurRadius, expectedBlurRadius, accuracy: 0.001)
        XCTAssertEqual(renderedShadow.offsetY, expectedOffsetY, accuracy: 0.0001)
    }

    func testIllustratedMapInitialAssetsLoadOffMainThread() async throws {
        let assets = try await IllustratedMapBundle.loadInitialAssetsOffMainThread()

        XCTAssertFalse(assets.loadedOnMainThread)
        XCTAssertEqual(assets.manifest.mapVersion, "individual-terra-illustrated-v5")
        XCTAssertEqual(assets.initialTiles.count, 2)
        XCTAssertTrue(assets.initialTiles.allSatisfy { $0.id.hasPrefix("lod--4/") })
        XCTAssertGreaterThan(assets.decodedRasterBytes, 0)
        print("PS07 initial decoded raster estimate: \(assets.decodedRasterBytes) bytes (overview + 2 LOD -4 tiles + frame)")
    }

    private func packagedIllustratedMapManifest() throws -> (IllustratedMapIntegrityManifest, URL) {
        let bundleResources = try XCTUnwrap(Bundle.main.resourceURL)
        let packageDirectory = bundleResources.appendingPathComponent(
            IllustratedMapBundle.resourceDirectoryName,
            isDirectory: true
        )
        let manifestURL = packageDirectory.appendingPathComponent(IllustratedMapBundle.integrityManifestName)
        let data = try Data(contentsOf: manifestURL)
        return (try JSONDecoder().decode(IllustratedMapIntegrityManifest.self, from: data), packageDirectory)
    }

    func testInfoLinkFailureRequestsCanonicalURLAndReturnsAndroidFallback() {
        var requestedURL: URL?
        var visibleMessage: String?

        FundacionAdoInfoLinkContract.open(
            using: { url, completion in
                requestedURL = url
                completion(false)
            },
            onResult: { visibleMessage = $0 }
        )

        XCTAssertEqual(requestedURL?.absoluteString, "https://www.fundacionado.org/")
        XCTAssertEqual(
            visibleMessage,
            "No hay un navegador disponible para abrir el sitio de Fundación ADO."
        )
    }

    func testInfoLinkSuccessRequestsCanonicalURLWithoutFallback() {
        var requestedURL: URL?
        var visibleMessage: String? = "stale message"

        FundacionAdoInfoLinkContract.open(
            using: { url, completion in
                requestedURL = url
                completion(true)
            },
            onResult: { visibleMessage = $0 }
        )

        XCTAssertEqual(requestedURL?.absoluteString, "https://www.fundacionado.org/")
        XCTAssertNil(visibleMessage)
    }

    func testInfoLinkActionSignalsOneSFXAndRequestsOneCanonicalURL() {
        var sfxCount = 0
        var launchCount = 0
        var requestedURL: URL?
        var resultMessage: String?
        let dependencies = AppDependencies(
            introCompletionDelay: 0,
            holdsIntroForUITests: false,
            usesPlaceholderGameplayHost: true,
            signalHomeActionSFX: { sfxCount += 1 },
            makeAudioSession: AppDependencies.test.makeAudioSession,
            launchExternalURL: { url, completion in
                launchCount += 1
                requestedURL = url
                completion(true)
            },
            nextMiniGameSeed: { 42 }
        )

        FundacionAdoInfoLinkAction(dependencies: dependencies).perform {
            resultMessage = $0
        }

        XCTAssertEqual(sfxCount, 1)
        XCTAssertEqual(launchCount, 1)
        XCTAssertEqual(requestedURL?.absoluteString, "https://www.fundacionado.org/")
        XCTAssertNil(resultMessage)
    }

    func testInfoPopupUsesAndroidWidthOrHeightCutoffAndProportions() {
        let compactByHeight = InfoPopupLayoutPolicy.metrics(
            for: CGSize(width: 900, height: 759)
        )
        let compactByWidth = InfoPopupLayoutPolicy.metrics(
            for: CGSize(width: 759, height: 900)
        )
        let regularAtCutoff = InfoPopupLayoutPolicy.metrics(
            for: CGSize(width: 760, height: 760)
        )

        XCTAssertTrue(compactByHeight.isCompact)
        XCTAssertEqual(compactByHeight.widthFraction, 0.86, accuracy: 0.0001)
        XCTAssertEqual(compactByHeight.heightFraction, 0.94, accuracy: 0.0001)
        XCTAssertTrue(compactByWidth.isCompact)
        XCTAssertEqual(compactByWidth.widthFraction, 0.86, accuracy: 0.0001)
        XCTAssertEqual(compactByWidth.heightFraction, 0.94, accuracy: 0.0001)
        XCTAssertFalse(regularAtCutoff.isCompact)
        XCTAssertEqual(regularAtCutoff.widthFraction, 0.82, accuracy: 0.0001)
        XCTAssertEqual(regularAtCutoff.heightFraction, 0.90, accuracy: 0.0001)
    }

    func testInfoPopupTransitionProfilesMatchAndroidTimingAndOvershoot() {
        let fullOpen = InfoPopupTransitionPolicy.plan(profile: .full, direction: .open)
        XCTAssertEqual(fullOpen.durationMilliseconds, 150)
        XCTAssertEqual(fullOpen.start.alpha, 0, accuracy: 0.0001)
        XCTAssertEqual(fullOpen.start.scale, 0.88, accuracy: 0.0001)
        XCTAssertEqual(fullOpen.end.alpha, 1, accuracy: 0.0001)
        XCTAssertEqual(fullOpen.end.scale, 1, accuracy: 0.0001)
        XCTAssertEqual(fullOpen.overshootScale, 1.035, accuracy: 0.0001)
        XCTAssertEqual(fullOpen.overshootFraction, 0.62, accuracy: 0.0001)
        XCTAssertEqual(
            fullOpen.overshootTimingCurve,
            InfoPopupTimingCurve(x1: 0.4, y1: 0, x2: 0.2, y2: 1)
        )
        XCTAssertEqual(
            fullOpen.settleTimingCurve,
            InfoPopupTimingCurve(x1: 0, y1: 0, x2: 0.2, y2: 1)
        )

        let reducedOpen = InfoPopupTransitionPolicy.plan(profile: .reduced, direction: .open)
        XCTAssertEqual(reducedOpen.durationMilliseconds, 75)
        XCTAssertEqual(reducedOpen.start.scale, 0.94, accuracy: 0.0001)
        XCTAssertEqual(reducedOpen.overshootScale, 1.01, accuracy: 0.0001)
        XCTAssertEqual(reducedOpen.overshootFraction, 0.62, accuracy: 0.0001)
        XCTAssertEqual(reducedOpen.overshootTimingCurve, fullOpen.overshootTimingCurve)
        XCTAssertEqual(reducedOpen.settleTimingCurve, fullOpen.settleTimingCurve)

        let fullClose = InfoPopupTransitionPolicy.plan(profile: .full, direction: .close)
        XCTAssertEqual(fullClose.durationMilliseconds, 150)
        XCTAssertEqual(fullClose.start.alpha, 1, accuracy: 0.0001)
        XCTAssertEqual(fullClose.start.scale, 1, accuracy: 0.0001)
        XCTAssertEqual(fullClose.end.alpha, 0, accuracy: 0.0001)
        XCTAssertEqual(fullClose.end.scale, 0.88, accuracy: 0.0001)

        let offOpen = InfoPopupTransitionPolicy.plan(profile: .off, direction: .open)
        let offClose = InfoPopupTransitionPolicy.plan(profile: .off, direction: .close)
        XCTAssertTrue(offOpen.isImmediate)
        XCTAssertEqual(offOpen.durationMilliseconds, 0)
        XCTAssertEqual(offOpen.start, offOpen.end)
        XCTAssertTrue(offClose.isImmediate)
        XCTAssertEqual(offClose.durationMilliseconds, 0)
        XCTAssertEqual(offClose.start, offClose.end)
    }

    func testProductionCompositionExposesOnlyCheckpointDestinations() {
        let composition = AppComposition()

        XCTAssertEqual(composition.route, .home)
        XCTAssertEqual(
            Set(AppRoute.allCases),
            Set([.home, .store, .individual, .individualGameplay, .multiplayerSetup, .miniGames, .cupGameplay]),
            "Production destinations must match the Android checkpoint; intro and unsupported screens are not destinations."
        )
    }

    func testCupStartBuildsAndroidV1ContextWithOrderedPlayersRoundsAndStableSeed() throws {
        let configuration = try XCTUnwrap(
            MultiplayerSetupConfiguration(playerCount: 4, mode: .teams, totalRounds: 2)
        )
        let selectedIDs = ["memorama", "carrera-reacciones"]
        let cup = try XCTUnwrap(
            CupFlowController.start(
                sessionID: "cup-fixed",
                configuration: configuration,
                roundGameIDs: selectedIDs
            )
        )
        let context = try XCTUnwrap(cup.currentLaunchContext)

        XCTAssertEqual(cup.roundGameIDs, selectedIDs)
        XCTAssertEqual(cup.currentRound, 1)
        XCTAssertEqual(cup.currentGameID, "memorama")
        XCTAssertEqual(context.contractVersion, 1)
        XCTAssertEqual(context.sessionID, "cup-fixed")
        XCTAssertEqual(context.gameID, "memorama")
        XCTAssertEqual(context.flow, .multiplayer)
        XCTAssertEqual(context.mode, .teams)
        XCTAssertEqual(context.level, 1)
        XCTAssertEqual(context.difficulty, "default")
        XCTAssertEqual(context.activePlayers, configuration.players)
        XCTAssertEqual(context.activePlayers.map(\.id), ["P1", "P2", "P3", "P4"])
        XCTAssertEqual(context.corners, [.bottomRight, .topLeft, .topRight, .bottomLeft])
        XCTAssertEqual(context.teams, ["P1": "right", "P2": "left", "P3": "right", "P4": "left"])
        XCTAssertEqual(context.currentRound, 1)
        XCTAssertEqual(context.totalRounds, 2)
        XCTAssertEqual(context.seed, 1_202_935_589, "Kotlin's signed UTF-16 String.hashCode is widened to Long.")
        XCTAssertNil(context.placeID, "Cup launches have no individual place identity.")
    }

    func testCupLaunchAndResultContractsRejectInvalidRoundAndTerminalPayloads() throws {
        let threeRoundConfiguration = try XCTUnwrap(
            MultiplayerSetupConfiguration(playerCount: 2, mode: .noTeams, totalRounds: 3)
        )
        XCTAssertNil(CupFlowController.start(
            sessionID: "cup-short",
            configuration: threeRoundConfiguration,
            roundGameIDs: ["memorama", "cruza-calle"]
        ))
        XCTAssertNil(CupFlowController.start(
            sessionID: "cup-duplicate",
            configuration: threeRoundConfiguration,
            roundGameIDs: ["memorama", "memorama", "frena-tiempo"]
        ))
        XCTAssertNil(CupFlowController.start(
            sessionID: "cup-invalid-id",
            configuration: threeRoundConfiguration,
            roundGameIDs: ["Memorama", "cruza-calle", "frena-tiempo"]
        ))
        XCTAssertNil(CupGameResult(
            sessionID: "cup-1",
            gameID: "memorama",
            status: .cancelled,
            points: ["P1": 10]
        ))
        XCTAssertNil(CupGameResult.error(sessionID: "cup-1", gameID: "memorama", message: "  "))
        XCTAssertNil(CupGameResult.completed(sessionID: "cup-1", gameID: "memorama", points: [" ": 1]))

        let availableIDs = ["memorama", "carrera-reacciones", "fixture-game-3", "fixture-game-4", "fixture-game-5"]
        for roundCount in [1, 3, 5] {
            let configuration = try XCTUnwrap(
                MultiplayerSetupConfiguration(playerCount: 2, mode: .noTeams, totalRounds: roundCount)
            )
            let orderedIDs = Array(availableIDs.prefix(roundCount))
            let cup = try XCTUnwrap(CupFlowController.start(
                sessionID: "cup-round-count-\(roundCount)",
                configuration: configuration,
                roundGameIDs: orderedIDs
            ))
            XCTAssertEqual(cup.roundGameIDs, orderedIDs)
            XCTAssertEqual(cup.totalRounds, roundCount)
            XCTAssertEqual(cup.currentRound, 1)
        }
    }

    func testPlaceholderCupHostAcceptsOneMatchingTerminalResultAndIgnoresReleasedCallbacks() throws {
        let configuration = try XCTUnwrap(
            MultiplayerSetupConfiguration(playerCount: 2, mode: .noTeams, totalRounds: 1)
        )
        let cup = try XCTUnwrap(CupFlowController.start(
            sessionID: "cup-host-gate",
            configuration: configuration,
            roundGameIDs: ["memorama"]
        ))
        let context = try XCTUnwrap(cup.currentLaunchContext)
        let host = PlaceholderCupGameplayHostCoordinator()
        var delivered: [CupGameResult] = []
        host.start(context: context) { delivered.append($0) }

        XCTAssertFalse(host.receive(try XCTUnwrap(CupGameResult.completed(
            sessionID: "cup-foreign",
            gameID: context.gameID
        ))))
        let result = try XCTUnwrap(CupGameResult.completed(
            sessionID: context.sessionID,
            gameID: context.gameID
        ))
        XCTAssertTrue(host.receive(result))
        XCTAssertFalse(host.receive(result), "The host delivers no more than one terminal result per launch.")
        XCTAssertEqual(delivered, [result])

        host.releaseActiveSession()
        XCTAssertFalse(host.receive(result), "Releasing a gameplay session makes later callbacks inert.")
        XCTAssertNil(host.activeContext)
        XCTAssertEqual(delivered, [result])
    }

    func testSynchronousInitialHostCompletionAdvancesAfterCupRouteActivation() throws {
        let host = SynchronousCompletionCupGameplayHost()
        let composition = AppComposition(
            cupGameplayHost: host,
            makeCupSessionID: { "cup-sync-initial" }
        )
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.roundCount = 2
        XCTAssertTrue(composition.navigate(to: .miniGames))

        let selectedIDs = ["memorama", "carrera-reacciones"]
        XCTAssertTrue(composition.startMultiplayerCup(roundGameIDs: selectedIDs))

        XCTAssertEqual(composition.route, .cupGameplay)
        XCTAssertEqual(host.contexts.map(\.gameID), ["memorama", "carrera-reacciones"])
        XCTAssertEqual(host.contexts.map(\.currentRound), [1, 2])
        XCTAssertEqual(composition.cupGameplayContext, host.contexts.last)
        XCTAssertEqual(composition.cupController?.currentGameID, "carrera-reacciones")
    }

    func testCompletedCupResultsAdvanceInOrderAndTheLastRoundReturnsHome() throws {
        let host = RecordingCupGameplayHost()
        let composition = AppComposition(
            cupGameplayHost: host,
            makeCupSessionID: { "cup-round-trip" }
        )
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.playerCount = 3
        composition.settings.teamMode = .teams
        composition.settings.roundCount = 2
        XCTAssertTrue(composition.navigate(to: .miniGames))
        let selectedIDs = ["memorama", "carrera-reacciones"]
        XCTAssertTrue(composition.startMultiplayerCup(roundGameIDs: selectedIDs))
        let firstContext = try XCTUnwrap(host.contexts.first)
        XCTAssertEqual(firstContext.sessionID, "cup-round-trip")
        XCTAssertEqual(firstContext.seed, CupSessionSeed.androidCompatible(for: firstContext.sessionID))

        host.emit(try XCTUnwrap(CupGameResult.completed(
            sessionID: firstContext.sessionID,
            gameID: firstContext.gameID,
            points: ["left": 10]
        )), launchIndex: 0)
        XCTAssertEqual(composition.route, .cupGameplay)
        XCTAssertEqual(host.contexts.count, 2)
        XCTAssertEqual(host.contexts[1].gameID, "carrera-reacciones")
        XCTAssertEqual(host.contexts[1].currentRound, 2)
        XCTAssertEqual(host.contexts[1].totalRounds, 2)

        host.emit(try XCTUnwrap(CupGameResult.completed(
            sessionID: firstContext.sessionID,
            gameID: firstContext.gameID
        )), launchIndex: 0)
        XCTAssertEqual(host.contexts.count, 2, "A duplicate result from the previous round is inert.")

        let secondContext = host.contexts[1]
        host.emit(try XCTUnwrap(CupGameResult.completed(
            sessionID: secondContext.sessionID,
            gameID: secondContext.gameID,
            points: ["right": 3]
        )), launchIndex: 1)
        XCTAssertEqual(host.contexts.count, 2)
        let finalContext = host.contexts[1]
        host.emit(try XCTUnwrap(CupGameResult.completed(
            sessionID: finalContext.sessionID,
            gameID: finalContext.gameID,
            points: ["right": 4]
        )), launchIndex: 1)
        XCTAssertEqual(composition.route, .home)
        XCTAssertNil(composition.cupController)
        XCTAssertNil(composition.cupGameplayContext)
        XCTAssertNil(host.activeContext)
        XCTAssertEqual(composition.selectionStore.selectedIDs, [])
    }

    func testForeignFutureStaleErrorAndBadScoringResultsDoNotAdvanceCup() throws {
        let configuration = try XCTUnwrap(
            MultiplayerSetupConfiguration(playerCount: 2, mode: .noTeams, totalRounds: 3)
        )
        var cup = try XCTUnwrap(CupFlowController.start(
            sessionID: "cup-result-checks",
            configuration: configuration,
            roundGameIDs: ["memorama", "cruza-calle", "puntos-calma"]
        ))

        XCTAssertFalse(cup.acceptResult(try XCTUnwrap(CupGameResult.completed(
            sessionID: "cup-other",
            gameID: "memorama"
        ))))
        XCTAssertFalse(cup.acceptResult(try XCTUnwrap(CupGameResult.completed(
            sessionID: "cup-result-checks",
            gameID: "cruza-calle"
        ))))
        XCTAssertFalse(cup.acceptResult(try XCTUnwrap(CupGameResult.error(
            sessionID: "cup-result-checks",
            gameID: "memorama",
            message: "host error"
        ))))
        XCTAssertFalse(cup.acceptResult(try XCTUnwrap(CupGameResult.completed(
            sessionID: "cup-result-checks",
            gameID: "memorama",
            points: ["unknown-player": 3]
        ))))
        XCTAssertEqual(cup.currentGameID, "memorama")

        let firstResult = try XCTUnwrap(CupGameResult.completed(
            sessionID: "cup-result-checks",
            gameID: "memorama",
            points: ["P1": 8]
        ))
        XCTAssertTrue(cup.acceptResult(firstResult))
        XCTAssertFalse(cup.acceptResult(firstResult), "Only one result advances a round.")
        let staleCancellation = try XCTUnwrap(CupGameResult.cancelled(
            sessionID: "cup-result-checks",
            gameID: "memorama"
        ))
        XCTAssertFalse(cup.acceptResult(staleCancellation), "A cancellation from the previous round is stale.")
        let invalidTeamScore = try XCTUnwrap(CupGameResult.completed(
            sessionID: "cup-result-checks",
            gameID: "cruza-calle",
            points: ["left": 2]
        ))
        XCTAssertFalse(cup.acceptResult(invalidTeamScore), "A team score is not a valid target in NO_TEAMS mode.")
        XCTAssertEqual(cup.currentGameID, "cruza-calle")
        XCTAssertEqual(cup.currentRound, 2)
    }

    func testActiveCupFinishReturnsHomeAndResetsSetupDraft() throws {
        let output = RecordingSessionAudioOutput()
        let audio = AudioSessionController(
            playlist: AudioPlaylist(
                tracks: [AudioTrack(id: "music", resourceURL: URL(fileURLWithPath: "/unused/music.mp3"))],
                seed: 0
            ),
            output: output
        )
        let host = RecordingCupGameplayHost()
        var sessionIndex = 0
        let composition = AppComposition(
            audioSession: audio,
            cupGameplayHost: host,
            makeCupSessionID: {
                sessionIndex += 1
                return "cup-cancel-exit-\(sessionIndex)"
            }
        )
        composition.setAppActive(true)
        composition.finishIntro()
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.roundCount = 1
        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertTrue(composition.startMultiplayerCup(roundGameIDs: ["memorama"]))
        let launchContext = try XCTUnwrap(host.activeContext)
        XCTAssertEqual(audio.destination, .cupGameplay)
        XCTAssertFalse(audio.destination.allowsMusic)
        XCTAssertEqual(output.pauseCount, 1)

        XCTAssertTrue(composition.finishCupGameplayPlaceholder())
        XCTAssertEqual(composition.route, .home)
        XCTAssertNil(composition.cupController)
        XCTAssertNil(host.activeContext)
        XCTAssertEqual(composition.selectionStore.selectedIDs, [])
        XCTAssertEqual(audio.destination, .home)
        XCTAssertEqual(output.musicStartOffsets, [0, 0])
        XCTAssertTrue(output.resumeOffsets.isEmpty)
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.roundCount = 1
        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertTrue(composition.startMultiplayerCup(roundGameIDs: ["memorama"]))
        let secondLaunch = try XCTUnwrap(host.activeContext)
        host.emit(try XCTUnwrap(CupGameResult.completed(
            sessionID: launchContext.sessionID,
            gameID: launchContext.gameID
        )), launchIndex: 0)
        XCTAssertEqual(composition.route, .cupGameplay, "Late callbacks from the previous session are ignored.")
        XCTAssertEqual(composition.cupGameplayContext, secondLaunch)

        let cancelled = try XCTUnwrap(CupGameResult.cancelled(
            sessionID: secondLaunch.sessionID,
            gameID: secondLaunch.gameID
        ))
        host.emit(cancelled, launchIndex: 1)
        XCTAssertEqual(composition.route, .home)
        XCTAssertNil(composition.cupController)
        XCTAssertNil(host.activeContext)
        XCTAssertEqual(composition.settings, RunSettings())
        XCTAssertEqual(composition.selectionStore.selectedIDs, [])
        XCTAssertEqual(audio.destination, .home)
    }

    func testEscapeBackDuringCupCancelsSessionAndReturnsHome() throws {
        let host = RecordingCupGameplayHost()
        let composition = AppComposition(
            cupGameplayHost: host,
            makeCupSessionID: { "cup-escape" }
        )
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.roundCount = 1
        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertTrue(composition.startMultiplayerCup(roundGameIDs: ["memorama"]))
        let launchContext = try XCTUnwrap(host.activeContext)

        XCTAssertEqual(composition.handleBack(), .navigated(.home))
        XCTAssertEqual(composition.route, .home)
        XCTAssertNil(composition.cupController)
        XCTAssertNil(host.activeContext)
        host.emit(try XCTUnwrap(CupGameResult.completed(
            sessionID: launchContext.sessionID,
            gameID: launchContext.gameID
        )), launchIndex: 0)
        XCTAssertEqual(composition.route, .home)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 0)
    }

    func testGeneratedCupSessionIDsMatchAndroidLowercaseUUIDShape() throws {
        let host = RecordingCupGameplayHost()
        let composition = AppComposition(cupGameplayHost: host)
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.roundCount = 1
        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertTrue(composition.startMultiplayerCup(roundGameIDs: ["memorama"]))
        let context = try XCTUnwrap(host.activeContext)

        XCTAssertNotNil(context.sessionID.range(
            of: "^cup-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
            options: .regularExpression
        ))
        XCTAssertEqual(context.seed, CupSessionSeed.androidCompatible(for: context.sessionID))
    }

    func testNavigationRejectsJumpsOutsideCheckpointFlow() {
        let composition = AppComposition()

        XCTAssertTrue(composition.navigate(to: .home))
        XCTAssertTrue(composition.navigate(to: .individual))
        XCTAssertFalse(composition.navigate(to: .miniGames))
        XCTAssertEqual(composition.route, .individual)
    }

    func testShellSizeClassUsesAndroidWindowBreakpoints() {
        XCTAssertEqual(
            AppWindowLayoutPolicy.sizeClass(for: CGSize(width: 807, height: 393)),
            .compact,
            "Android's compact profile applies below 460 points tall."
        )
        XCTAssertEqual(
            AppWindowLayoutPolicy.sizeClass(for: CGSize(width: 800, height: 500)),
            .regular,
            "Android's regular profile applies at 460 points tall and 760 points wide."
        )
        XCTAssertEqual(
            AppWindowLayoutPolicy.sizeClass(for: CGSize(width: 760, height: 460)),
            .regular,
            "The exact breakpoint belongs to the regular profile."
        )
        XCTAssertEqual(
            AppWindowLayoutPolicy.sizeClass(for: CGSize(width: 759, height: 600)),
            .compact,
            "A window narrower than 760 points uses the compact profile."
        )
    }

    func testSetupControlsFitAndroidCompactAndRegularWindowFixtures() {
        let compact = AppWindowLayoutPolicy.multiplayerSetup(
            for: CGSize(width: 807, height: 393)
        )
        let regular = AppWindowLayoutPolicy.multiplayerSetup(
            for: CGSize(width: 800, height: 500)
        )

        XCTAssertEqual(compact.sizeClass, .compact)
        XCTAssertLessThanOrEqual(compact.cardBottom, compact.actionButtonTop)
        XCTAssertLessThanOrEqual(compact.actionButtonBottom, 393)

        XCTAssertEqual(regular.sizeClass, .regular)
        XCTAssertLessThanOrEqual(regular.rowWidth, 800)
        XCTAssertLessThanOrEqual(regular.cardBottom, regular.actionButtonTop)
        XCTAssertGreaterThanOrEqual(regular.actionButtonTop, regular.cardBottom)
        XCTAssertLessThanOrEqual(regular.actionButtonBottom, 500 - 22)
    }

    func testAvailableDestinationsUseTheAndroidContentFadePolicy() {
        for route in AppRoute.allCases {
            let policy = AppDestinationTransitionPolicy.entering(route)
            XCTAssertEqual(policy, .contentFade)
            XCTAssertEqual(policy.duration, 0.22, accuracy: 0.001)
            XCTAssertFalse(policy.fadesOut)
        }
    }

    func testIndividualPlacePopupArtworkPreservesAndroidAssets() throws {
        let expectedVectorRatios: [(String, CGFloat)] = [
            ("IndividualPlacePlay", 776.383 / 776.356),
            ("IndividualPlaceLock", 762.362 / 904.468),
            ("IndividualPlaceNavPattern", 2087.045 / 181.396)
        ]
        for (name, expectedRatio) in expectedVectorRatios {
            let image = try XCTUnwrap(UIImage(named: name), "The popup should package Android vector artwork \(name).")
            XCTAssertEqual(image.size.width / image.size.height, expectedRatio, accuracy: 0.02, name)
        }

        let expectedRasterAssets: [(String, String, String, Int, Int)] = [
            ("escuela_frontal", "png", "3a6ff342d2eb51c4c47012d6706f79dcc5b137c9bad8f3e23a62063c6d86b005", 1_254, 1_254),
            ("individual_place_front_pin", "png", "7cebf0d8d232bfad6c43290bb8d5e72bfc346ad93f751764b54c551240193d25", 96, 121),
            ("escuela_manejo_pista", "webp", "8dea4fe3af75ebdaea8caa7615930104a521093ff66cb494d3ecf5a823874f30", 1_254, 1_254)
        ]
        for (name, fileExtension, expectedHash, expectedWidth, expectedHeight) in expectedRasterAssets {
            let url = try XCTUnwrap(
                Bundle.main.url(forResource: name, withExtension: fileExtension, subdirectory: "IndividualMapAssets"),
                "The popup should package the local \(name) artwork."
            )
            let data = try Data(contentsOf: url)
            XCTAssertEqual(Self.sha256(data), expectedHash, name)
            let image = try XCTUnwrap(UIImage(data: data)?.cgImage, name)
            XCTAssertEqual(image.width, expectedWidth, name)
            XCTAssertEqual(image.height, expectedHeight, name)
        }
    }

    func testEnabledHomeActionSignalsOneSfxAndPerformsOneAction() {
        var soundCount = 0
        var actionCount = 0
        let effects = HomeActionEffects(signalConfirmationSFX: { soundCount += 1 })

        effects.perform { actionCount += 1 }

        XCTAssertEqual(soundCount, 1)
        XCTAssertEqual(actionCount, 1)
    }

    func testDisabledHomeActionDoesNotSignalSfxOrPerformAction() {
        var soundCount = 0
        var actionCount = 0
        let effects = HomeActionEffects(signalConfirmationSFX: { soundCount += 1 })

        effects.perform(isEnabled: false) { actionCount += 1 }

        XCTAssertEqual(soundCount, 0)
        XCTAssertEqual(actionCount, 0)
    }

    func testIndividualPopupActionsSignalBeforeCloseAndOnlyEnabledLevelActions() {
        var events: [String] = []
        let actions = IndividualPlacePopupActionRouter(
            homeActionEffects: HomeActionEffects { events.append("sfx") }
        )

        actions.close { events.append("close") }
        XCTAssertEqual(events, ["sfx", "close"])

        events.removeAll()
        let availableLevel = IndividualLevelState(level: 1, isCompleted: false, isSelectable: true)
        actions.select(
            level: availableLevel,
            onLevelSelected: {
                events.append("select")
                return true
            },
            onDismiss: { events.append("dismiss") }
        )
        XCTAssertEqual(events, ["sfx", "select", "dismiss"])

        events.removeAll()
        let lockedLevel = IndividualLevelState(level: 2, isCompleted: false, isSelectable: false)
        actions.select(
            level: lockedLevel,
            onLevelSelected: {
                events.append("locked-select")
                return true
            },
            onDismiss: { events.append("locked-dismiss") }
        )
        XCTAssertTrue(events.isEmpty, "A disabled level must not signal SFX or perform an action.")
    }

    func testHomeMusicMuteLineUsesAndroidRelativeIconGeometry() {
        let line = HomeMusicMuteLineLayout(size: CGSize(width: 100, height: 100))

        XCTAssertEqual(line.start.x, 16, accuracy: 0.001)
        XCTAssertEqual(line.start.y, 9, accuracy: 0.001)
        XCTAssertEqual(line.end.x, 90, accuracy: 0.001)
        XCTAssertEqual(line.end.y, 83, accuracy: 0.001)
        XCTAssertEqual(line.strokeWidth, 10.5, accuracy: 0.001)
    }

    func testLiveIntroDurationMatchesAndroid1680MillisecondTimeline() {
        XCTAssertEqual(
            AppDependencies.live.introCompletionDelay,
            1.68,
            accuracy: 0.001,
            "The Android intro timeline runs for 1,680 ms before its final white frame."
        )
    }

    func testIntroPlaybackWaitsForFinalWhiteFrameAndCallsBackOnceUsingInjectedClock() {
        let clock = ManualIntroFrameClock()
        let playback = IntroPlayback(
            duration: AppDependencies.live.introCompletionDelay,
            clock: clock
        )
        var completionCount = 0

        playback.start { completionCount += 1 }
        playback.start { completionCount += 1 }

        XCTAssertEqual(playback.phase, .playing)
        clock.advance(to: 1.679)
        XCTAssertEqual(playback.phase, .playing)
        XCTAssertEqual(playback.elapsedTime, 1.679, accuracy: 0.0001)
        XCTAssertEqual(completionCount, 0)

        clock.advance(to: 1.68)
        XCTAssertEqual(playback.phase, .finalWhite)
        XCTAssertTrue(playback.presentsFinalWhiteFrame)
        XCTAssertEqual(completionCount, 0, "Completion follows one rendered white frame.")

        clock.advance(to: 1.68 + 1.0 / 60.0)
        XCTAssertEqual(playback.phase, .completed)
        XCTAssertEqual(completionCount, 1)

        clock.advance(to: 1.8)
        XCTAssertEqual(completionCount, 1, "The callback is one-shot for this autoplay cycle.")
    }

    func testIntroViewportUsesAspectFitForAndroid1920By1080Canvas() {
        let native = IntroCanvasLayoutPolicy.fit(width: 1_920, height: 1_080)
        XCTAssertEqual(native.scale, 1, accuracy: 0.0001)
        XCTAssertEqual(native.offsetX, 0, accuracy: 0.0001)
        XCTAssertEqual(native.offsetY, 0, accuracy: 0.0001)

        let square = IntroCanvasLayoutPolicy.fit(width: 1_000, height: 1_000)
        XCTAssertEqual(square.scale, 1_000.0 / 1_920.0, accuracy: 0.0001)
        XCTAssertEqual(square.offsetX, 0, accuracy: 0.0001)
        XCTAssertEqual(square.offsetY, 218.75, accuracy: 0.01)

        let wide = IntroCanvasLayoutPolicy.fit(width: 2_400, height: 1_080)
        XCTAssertEqual(wide.scale, 1, accuracy: 0.0001)
        XCTAssertEqual(wide.offsetX, 240, accuracy: 0.0001)
        XCTAssertEqual(wide.offsetY, 0, accuracy: 0.0001)
    }

    func testIntroMorphCompositionRetainsAndroidOverlayLayersAcrossMorphWindow() {
        XCTAssertEqual(IntroMorphArtwork.cleanPurplePaths.count, 6)
        XCTAssertFalse(IntroMorphArtwork.cleanRed.isEmpty)
        XCTAssertFalse(IntroMorphArtwork.cleanRedCounter.isEmpty)
        XCTAssertEqual(IntroMorphArtwork.cleanPurpleClip.boundingRect.minX, 295.146, accuracy: 0.001)
        XCTAssertEqual(IntroMorphArtwork.cleanPurpleClip.boundingRect.maxX, 460.194, accuracy: 0.001)
        XCTAssertEqual(IntroMorphArtwork.cleanPurpleClip.boundingRect.minY, 60.194, accuracy: 0.001)
        XCTAssertEqual(IntroMorphArtwork.cleanPurpleClip.boundingRect.maxY, 344.660, accuracy: 0.001)

        let beforeMorph = IntroMorphComposition.frame(atTimelineMilliseconds: 644)
        XCTAssertTrue(beforeMorph.layers.isEmpty)

        let halfMorph = IntroMorphComposition.frame(atTimelineMilliseconds: 645)
        XCTAssertEqual(
            halfMorph.layers.map(\.kind),
            [.finalArtwork, .cleanRed, .cleanRedCounter, .cleanPurple, .purpleMorphBar]
        )
        XCTAssertEqual(halfMorph.layers.map(\.opacity), [0.5, 0.5, 0, 0.5, 0.5])

        let completeMorph = IntroMorphComposition.frame(atTimelineMilliseconds: 646)
        XCTAssertEqual(completeMorph.layers.map(\.kind), halfMorph.layers.map(\.kind))
        XCTAssertEqual(completeMorph.layers.map(\.opacity), [1, 1, 0, 1, 1])

        let redCounterReveal = IntroMorphComposition.frame(atTimelineMilliseconds: 1_100)
        XCTAssertEqual(redCounterReveal.layers.map(\.kind), halfMorph.layers.map(\.kind))
        XCTAssertEqual(redCounterReveal.layers[2].opacity, 1, accuracy: 0.0001)
    }

    func testMotionProfileResolverMatchesAndroidPrecedenceAndiOSSignals() {
        XCTAssertEqual(
            MotionProfileResolver.resolve(MotionSystemSignals()),
            .full
        )
        XCTAssertEqual(
            MotionProfileResolver.resolve(MotionSystemSignals(powerSaveMode: true)),
            .reduced
        )
        XCTAssertEqual(
            MotionProfileResolver.resolve(
                MotionSystemSignals(powerSaveMode: true, reduceMotionRequested: true)
            ),
            .off,
            "Reduce Motion takes precedence over Low Power Mode, as Android OFF takes precedence over power save."
        )
    }

    func testOnlyHomeAmbientBackgroundStopsInOffWhileIntroAndFadeStayFixed() {
        XCTAssertEqual(MotionAnimationPolicy.godotEntryIntroDurationMilliseconds, 720)
        XCTAssertEqual(
            MotionAnimationPolicy.godotEntryIntroPlaybackSpeed,
            Double(MotionAnimationPolicy.fundacionAdoIntroDurationMilliseconds) / 720,
            accuracy: 0.0001
        )
        XCTAssertEqual(
            MotionAnimationPolicy.godotEntryIntroPlaybackSpeed *
                Double(MotionAnimationPolicy.godotEntryIntroDurationMilliseconds) / 1_000,
            MotionAnimationPolicy.introDuration,
            accuracy: 0.0001,
            "The faster Godot-entry intro should still play the entire logo animation."
        )

        for profile in [MotionProfile.full, .reduced, .off] {
            XCTAssertEqual(MotionAnimationPolicy.introDuration, 1.68, accuracy: 0.0001)
            XCTAssertEqual(MotionAnimationPolicy.introHomeFadeDuration, 0.42, accuracy: 0.0001)
            XCTAssertEqual(
                MotionAnimationPolicy.movesHomeBackground(profile: profile, homeVisible: true),
                profile != .off
            )
            XCTAssertFalse(
                MotionAnimationPolicy.movesHomeBackground(profile: profile, homeVisible: false),
                "The HOME background remains still while HOME is prepared behind the intro."
            )
        }
    }

    func testAndroidMotionContractListsExactProfileConsumersAndAnimationTokens() {
        XCTAssertEqual(
            AndroidMotionContract.profileAwareConsumers,
            Set([
                "destinationTransitions",
                "homeCornerReentry",
                "individualMapLayerReveal",
                "individualPlacePopup",
                "utilityPopups",
                "multiplayerSelectionAndSetup",
                "miniGamePlayGuidance",
                "musicMuteLine",
                "homeMobilityBackground"
            ])
        )
        XCTAssertEqual(
            AndroidMotionContract.profileAwareTokens,
            [
                "ContentFadeIn": MotionTokenContract(durationMilliseconds: 220),
                "Selection": MotionTokenContract(durationMilliseconds: 220),
                "PopupTransition": MotionTokenContract(durationMilliseconds: 150),
                "MusicMuteLine": MotionTokenContract(durationMilliseconds: 300),
                "HomeCornerReentry": MotionTokenContract(durationMilliseconds: 500, distance: 1),
                "MiniGamePlayGuidanceTransition": MotionTokenContract(durationMilliseconds: 220, distance: 32)
            ]
        )
        XCTAssertEqual(
            AndroidMotionContract.nonAnimationTimeouts,
            ["MiniGamePlayGuidanceTimeout": 2.5]
        )
    }

    func testInfoIsAnOverlayThatPreservesAndRestoresTheCurrentDestination() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .home))
        XCTAssertTrue(composition.navigate(to: .individual))

        composition.presentInfo()

        XCTAssertEqual(composition.route, .individual)
        XCTAssertEqual(composition.overlay, .info)

        composition.dismissOverlay()

        XCTAssertNil(composition.overlay)
        XCTAssertEqual(composition.route, .individual)
    }

    func testBackDismissesInfoBeforeNavigatingAwayFromHome() {
        let composition = AppComposition()
        composition.presentInfo()

        XCTAssertEqual(composition.handleBack(), .overlayDismissed)
        XCTAssertNil(composition.overlay)
        XCTAssertEqual(composition.route, .home)
        XCTAssertEqual(composition.handleBack(), .noNavigation)
        XCTAssertEqual(composition.route, .home)
    }

    func testBackDismissesInfoBeforeLeavingTheCurrentDestination() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .individual))
        composition.presentInfo()

        XCTAssertEqual(composition.handleBack(), .overlayDismissed)
        XCTAssertNil(composition.overlay)
        XCTAssertEqual(composition.route, .individual)
        XCTAssertEqual(composition.handleBack(), .navigated(.home))
        XCTAssertEqual(composition.route, .home)
    }

    func testBackDismissesIndividualPlacePopupBeforeLeavingMap() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .individual))
        composition.presentIndividualPlacePopup(placeID: "G2")
        XCTAssertEqual(composition.individualPopupPlaceID, "G2")

        XCTAssertEqual(composition.handleBack(), .overlayDismissed)
        XCTAssertNil(composition.individualPopupPlaceID)
        XCTAssertEqual(composition.route, .individual)
        XCTAssertEqual(composition.handleBack(), .navigated(.home))
        XCTAssertEqual(composition.route, .home)
    }

    func testBackReturnsToTheAndroidParentForAvailableRoutes() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .individual))
        XCTAssertTrue(composition.launchIndividualGameplay(placeID: "G2", level: 1))
        XCTAssertEqual(composition.handleBack(), .navigated(.individual))
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 0)
        XCTAssertEqual(composition.handleBack(), .navigated(.home))

        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertEqual(composition.handleBack(), .navigated(.multiplayerSetup))
        XCTAssertEqual(composition.handleBack(), .navigated(.home))
    }

    func testNewCompositionUsesCheckpointSettingsDefaults() {
        let composition = AppComposition()

        XCTAssertEqual(
            composition.settings,
            makeExpectedSettings(musicEnabled: true)
        )
        XCTAssertTrue(composition.audioSession.musicEnabled)
    }

    func testEnteringMultiplayerSetupFromHomeResetsAndroidSetupDraft() {
        let composition = AppComposition()
        composition.settings.musicEnabled = false
        composition.settings.playerCount = 4
        composition.settings.teamMode = .teams
        composition.settings.roundCount = 5
        composition.selectionStore.selectedIDs = ["selected-game"]

        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))

        XCTAssertEqual(composition.route, .multiplayerSetup)
        XCTAssertEqual(
            composition.settings,
            makeExpectedSettings(musicEnabled: false),
            "Starting multiplayer from HOME resets the setup draft but preserves the independent music toggle."
        )
        XCTAssertEqual(composition.selectionStore.selectedIDs, [])
    }

    func testMultiplayerCatalogAndAssignmentsMatchAndroidIdentityOrderCornersAndTeams() {
        XCTAssertEqual(MultiplayerSetupCatalog.android.playerCounts, [2, 3, 4])
        XCTAssertEqual(MultiplayerSetupCatalog.android.modes, [.noTeams, .teams])
        XCTAssertEqual(MultiplayerSetupCatalog.android.modes.map(\.rawValue), ["NO_TEAMS", "TEAMS"])
        XCTAssertEqual(MultiplayerSetupCatalog.android.roundCounts, [1, 3, 5])

        let expectedIDs = ["P1", "P2", "P3", "P4"]
        let expectedCorners: [MultiplayerPlayerCorner] = [
            .bottomRight, .topLeft, .topRight, .bottomLeft
        ]

        for count in MultiplayerSetupCatalog.android.playerCounts {
            guard let noTeams = MultiplayerPlayerAssignment.make(
                playerCount: count,
                mode: .noTeams
            ) else {
                XCTFail("Android player count \(count) should be assignable without teams.")
                continue
            }
            XCTAssertEqual(noTeams.players.map(\.id), Array(expectedIDs.prefix(count)))
            XCTAssertEqual(noTeams.players.map(\.corner), Array(expectedCorners.prefix(count)))
            XCTAssertEqual(
                noTeams.players.map { $0.corner.rawValue },
                Array(["BOTTOM_RIGHT", "TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT"].prefix(count))
            )
            XCTAssertEqual(noTeams.players.map(\.teamID), Array(repeating: nil, count: count))
            XCTAssertEqual(noTeams.playersByTeam, [:])

            guard let teams = MultiplayerPlayerAssignment.make(
                playerCount: count,
                mode: .teams
            ) else {
                XCTFail("Android player count \(count) should be assignable in teams.")
                continue
            }
            XCTAssertEqual(teams.players.map(\.id), Array(expectedIDs.prefix(count)))
            XCTAssertEqual(teams.players.map(\.corner), Array(expectedCorners.prefix(count)))
            XCTAssertEqual(
                teams.players.map(\.teamID),
                Array(["right", "left", "right", "left"].prefix(count)).map(Optional.some)
            )
        }

        let threePlayers = MultiplayerPlayerAssignment.make(playerCount: 3, mode: .teams)
        XCTAssertEqual(threePlayers?.players.map(\.id), ["P1", "P2", "P3"])
        XCTAssertFalse(threePlayers?.players.contains(where: { $0.id == "P4" }) ?? true)
        XCTAssertEqual(threePlayers?.playersByTeam, [
            "left": ["P2"],
            "right": ["P1", "P3"]
        ])

        let fourPlayers = MultiplayerPlayerAssignment.make(playerCount: 4, mode: .teams)
        XCTAssertEqual(fourPlayers?.playersByTeam, [
            "left": ["P2", "P4"],
            "right": ["P1", "P3"]
        ])
    }

    func testMultiplayerSetupConfigurationRejectsInvalidPlayerAndRoundCounts() {
        XCTAssertNil(MultiplayerPlayerAssignment.make(playerCount: 1, mode: .noTeams))
        XCTAssertNil(MultiplayerPlayerAssignment.make(playerCount: 5, mode: .teams))
        XCTAssertNil(MultiplayerSetupConfiguration(playerCount: 1, mode: .noTeams, totalRounds: 3))
        XCTAssertNil(MultiplayerSetupConfiguration(playerCount: 5, mode: .teams, totalRounds: 3))
        XCTAssertNil(MultiplayerSetupConfiguration(playerCount: 2, mode: .noTeams, totalRounds: 0))
        XCTAssertNil(MultiplayerSetupConfiguration(playerCount: 2, mode: .teams, totalRounds: -1))

        let configuration = MultiplayerSetupConfiguration(
            playerCount: 3,
            mode: .teams,
            totalRounds: 5
        )
        XCTAssertEqual(configuration?.playerCount, 3)
        XCTAssertEqual(configuration?.mode, .teams)
        XCTAssertEqual(configuration?.totalRounds, 5)
        XCTAssertEqual(configuration?.players.map(\.id), ["P1", "P2", "P3"])
    }

    func testInvalidMultiplayerDraftCannotAdvanceToTheSelector() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.playerCount = 1
        composition.settings.roundCount = 0

        XCTAssertFalse(composition.navigate(to: .miniGames))
        XCTAssertEqual(composition.route, .multiplayerSetup)
    }

    func testAdvancingFromSetupPublishesTheValidatedAndroidConfiguration() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.playerCount = 3
        composition.settings.teamMode = .teams
        composition.settings.roundCount = 2

        XCTAssertTrue(composition.navigate(to: .miniGames))

        XCTAssertEqual(composition.route, .miniGames)
        XCTAssertEqual(composition.multiplayerConfiguration?.playerCount, 3)
        XCTAssertEqual(composition.multiplayerConfiguration?.mode, .teams)
        XCTAssertEqual(composition.multiplayerConfiguration?.totalRounds, 2)
        XCTAssertEqual(
            composition.multiplayerConfiguration?.players,
            [
                MultiplayerActivePlayer(id: "P1", corner: .bottomRight, teamID: "right", displayName: "Jugador 1"),
                MultiplayerActivePlayer(id: "P2", corner: .topLeft, teamID: "left", displayName: "Jugador 2"),
                MultiplayerActivePlayer(id: "P3", corner: .topRight, teamID: "right", displayName: "Jugador 3")
            ]
        )
    }

    func testSelectorBackPreservesSetupAndSetupBackResetsAndroidDefaults() {
        let composition = AppComposition()
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        composition.settings.playerCount = 4
        composition.settings.teamMode = .teams
        composition.settings.roundCount = 2
        composition.selectionStore.selectedIDs = ["memorama"]

        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertEqual(composition.handleBack(), .navigated(.multiplayerSetup))
        XCTAssertEqual(
            composition.settings,
            makeExpectedSettings(musicEnabled: true, playerCount: 4, teamMode: .teams, roundCount: 2)
        )
        XCTAssertEqual(composition.selectionStore.selectedIDs, ["memorama"])
        XCTAssertEqual(composition.multiplayerConfiguration?.playerCount, 4)
        XCTAssertEqual(composition.multiplayerConfiguration?.mode, .teams)
        XCTAssertEqual(composition.multiplayerConfiguration?.totalRounds, 2)

        XCTAssertEqual(composition.handleBack(), .navigated(.home))
        XCTAssertEqual(composition.settings, RunSettings())
        XCTAssertEqual(composition.selectionStore.selectedIDs, [])
        XCTAssertNil(composition.multiplayerConfiguration)
    }

    func testNewCompositionStartsEmptyWhileLiveOwnerRetainsStateAcrossConsumerReconstruction() {
        let activeComposition = AppComposition()
        activeComposition.settings.musicEnabled = false
        activeComposition.settings.playerCount = 4
        activeComposition.settings.teamMode = .teams
        activeComposition.settings.roundCount = 5
        activeComposition.progressStore.records = ["progress-entry"]
        activeComposition.cupStore.entries = ["cup-entry"]
        activeComposition.selectionStore.selectedIDs = ["selection-entry"]
        XCTAssertTrue(activeComposition.navigate(to: .home))
        activeComposition.presentInfo()

        let firstConsumer = ContentView(dependencies: .test, composition: activeComposition)
        _ = firstConsumer.body
        let reconstructedConsumer = ContentView(dependencies: .test, composition: activeComposition)
        _ = reconstructedConsumer.body

        XCTAssertEqual(
            activeComposition.settings,
            makeExpectedSettings(musicEnabled: false, playerCount: 4, teamMode: .teams, roundCount: 5)
        )
        XCTAssertEqual(activeComposition.progressStore.records, ["progress-entry"])
        XCTAssertEqual(activeComposition.cupStore.entries, ["cup-entry"])
        XCTAssertEqual(activeComposition.selectionStore.selectedIDs, ["selection-entry"])
        XCTAssertEqual(activeComposition.route, .home)
        XCTAssertEqual(activeComposition.overlay, .info)

        let newProcessComposition = AppComposition()
        XCTAssertFalse(activeComposition === newProcessComposition)
        XCTAssertEqual(newProcessComposition.settings, RunSettings())
        XCTAssertEqual(newProcessComposition.progressStore.records, [])
        XCTAssertEqual(newProcessComposition.cupStore.entries, [])
        XCTAssertEqual(newProcessComposition.selectionStore.selectedIDs, [])
    }

    func testAudioSessionStartsAfterIntroPausesInGameplayAndDoesNotDuplicateAcrossRepeatedEvents() {
        let output = RecordingSessionAudioOutput()
        let track = AudioTrack(
            id: "stroll-through-the-grand-plaza",
            resourceURL: URL(fileURLWithPath: "/unused/stroll_through_the_grand_plaza.mp3")
        )
        let audio = AudioSessionController(
            playlist: AudioPlaylist(tracks: [track], seed: 0),
            output: output
        )
        let composition = AppComposition(audioSession: audio)

        composition.setAppActive(true)
        XCTAssertTrue(output.musicStartOffsets.isEmpty, "The intro must remain silent.")

        composition.finishIntro()
        XCTAssertEqual(output.musicStartOffsets, [0])

        XCTAssertTrue(composition.navigate(to: .individual))
        XCTAssertEqual(output.pauseCount, 0, "The individual map remains an eligible music destination.")

        composition.setAppActive(true)
        XCTAssertTrue(composition.navigate(to: .individual))
        XCTAssertEqual(output.musicStartOffsets, [0], "Repeated lifecycle and route updates must not start a second player.")
        XCTAssertEqual(output.resumeOffsets, [])

        audio.setDestination(.individualGameplay)
        XCTAssertEqual(output.pauseCount, 1, "Individual gameplay pauses the track.")
        audio.setDestination(.individualGameplay)
        XCTAssertEqual(output.pauseCount, 1, "Repeated gameplay route updates do not pause twice.")

        XCTAssertTrue(composition.navigate(to: .home))
        XCTAssertEqual(output.musicStartOffsets, [0, 0], "Returning from gameplay restarts the track.")
        XCTAssertTrue(output.resumeOffsets.isEmpty)
    }

    func testActiveCupAndGameplayAudioSurviveSceneInactiveAndActiveEvents() throws {
        let output = RecordingSessionAudioOutput()
        let audio = AudioSessionController(
            playlist: AudioPlaylist(
                tracks: [AudioTrack(
                    id: "stroll-through-the-grand-plaza",
                    resourceURL: URL(fileURLWithPath: "/unused/stroll-through-the-grand-plaza.mp3")
                )],
                seed: 0
            ),
            output: output,
            transitionDriver: ManualAudioMuteTransitionDriver()
        )
        let host = RecordingCupGameplayHost()
        let composition = AppComposition(
            audioSession: audio,
            cupGameplayHost: host,
            makeCupSessionID: { "cup-lifecycle-retained" }
        )

        composition.setAppActive(true)
        composition.finishIntro()
        XCTAssertEqual(output.musicStartOffsets, [0])
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        XCTAssertTrue(composition.navigate(to: .miniGames))
        XCTAssertTrue(composition.startMultiplayerCup(
            roundGameIDs: ["memorama", "carrera-reacciones"]
        ))

        let launchContext = try XCTUnwrap(composition.cupGameplayContext)
        let cupBeforeLifecycleChange = try XCTUnwrap(composition.cupController)
        XCTAssertEqual(host.activeContext, launchContext)
        XCTAssertEqual(host.contexts, [launchContext])
        XCTAssertFalse(audio.isPlaying, "Cup gameplay must keep music paused.")
        XCTAssertEqual(output.pauseCount, 1)
        XCTAssertTrue(output.resumeOffsets.isEmpty)
        let releaseCountBeforeLifecycleChange = host.releaseCount

        composition.setAppActive(false)
        composition.setAppActive(true)

        XCTAssertEqual(composition.route, .cupGameplay)
        XCTAssertEqual(composition.cupGameplayContext, launchContext)
        XCTAssertEqual(composition.cupController, cupBeforeLifecycleChange)
        XCTAssertEqual(composition.cupController?.currentRound, 1)
        XCTAssertEqual(host.activeContext, launchContext)
        XCTAssertEqual(host.contexts, [launchContext], "Scene activity changes must not restart the host.")
        XCTAssertEqual(host.releaseCount, releaseCountBeforeLifecycleChange)
        XCTAssertFalse(audio.isPlaying, "Restoring the scene during gameplay must not resume music.")
        XCTAssertEqual(output.musicStartOffsets, [0])
        XCTAssertTrue(output.resumeOffsets.isEmpty)

        XCTAssertTrue(composition.finishCupGameplayPlaceholder())
        XCTAssertEqual(composition.route, .home)
        XCTAssertNil(host.activeContext)
        XCTAssertEqual(host.releaseCount, releaseCountBeforeLifecycleChange + 1)
        XCTAssertEqual(output.musicStartOffsets, [0, 0], "Leaving gameplay restarts the track once.")
        XCTAssertTrue(output.resumeOffsets.isEmpty)

        composition.setAppActive(true)
        XCTAssertTrue(composition.navigate(to: .multiplayerSetup))
        XCTAssertEqual(output.musicStartOffsets, [0, 0], "Repeated active and route events must not create another music player.")
        XCTAssertTrue(output.resumeOffsets.isEmpty)
        XCTAssertEqual(host.contexts, [launchContext])
    }

    func testIndividualLevelSelectionHostsGameplayAndTemporaryExitPreservesSessionWithoutProgress() {
        let output = RecordingSessionAudioOutput()
        let audio = AudioSessionController(
            playlist: AudioPlaylist(
                tracks: [AudioTrack(id: "music", resourceURL: URL(fileURLWithPath: "/unused/music.mp3"))],
                seed: 0
            ),
            output: output
        )
        let gameplayHost = RecordingGameplayHost()
        let composition = AppComposition(audioSession: audio, gameplayHost: gameplayHost)

        composition.setAppActive(true)
        composition.finishIntro()
        XCTAssertTrue(composition.navigate(to: .individual))
        XCTAssertTrue(composition.launchIndividualGameplay(placeID: "G2", level: 1))

        let context = gameplayHost.activeContext
        XCTAssertNotNil(context)
        XCTAssertEqual(composition.route, .individualGameplay)
        XCTAssertEqual(composition.individualProgression.activeLaunch, context)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 0)
        XCTAssertEqual(audio.destination, .individualGameplay)
        XCTAssertEqual(output.pauseCount, 1)

        XCTAssertTrue(composition.finishIndividualGameplayPlaceholder())

        XCTAssertEqual(composition.route, .individual)
        XCTAssertNil(gameplayHost.activeContext)
        XCTAssertEqual(gameplayHost.releaseCount, 1)
        XCTAssertEqual(composition.individualProgression.activeLaunch, context)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 0)
        XCTAssertEqual(audio.destination, .individualMap)
        XCTAssertEqual(output.musicStartOffsets, [0, 0])
        XCTAssertTrue(output.resumeOffsets.isEmpty)
    }

    func testGameplayResultCallbackUsesCurrentIndividualContextAndExistingValidation() {
        let gameplayHost = RecordingGameplayHost()
        let composition = AppComposition(gameplayHost: gameplayHost)
        XCTAssertTrue(composition.navigate(to: .individual))
        XCTAssertTrue(composition.launchIndividualGameplay(placeID: "G2", level: 1))
        guard let first = gameplayHost.activeContext else {
            XCTFail("A valid selection must be hosted with its typed launch context.")
            return
        }

        let foreign = IndividualGameLaunchContext(
            contractVersion: first.contractVersion,
            sessionID: "foreign-session",
            gameID: first.gameID,
            flow: first.flow,
            placeID: first.placeID,
            level: first.level,
            difficulty: first.difficulty
        )
        gameplayHost.emit(IndividualGameResult(context: foreign, status: .completed), launchIndex: 0)
        XCTAssertEqual(composition.route, .individualGameplay)
        XCTAssertEqual(composition.individualProgression.activeLaunch, first)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 0)

        gameplayHost.emit(IndividualGameResult(context: first, status: .cancelled), launchIndex: 0)
        XCTAssertEqual(composition.route, .individual)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 0)

        XCTAssertTrue(composition.launchIndividualGameplay(placeID: "G2", level: 1))
        guard let second = gameplayHost.activeContext else {
            XCTFail("Retrying after cancellation must create a current hosted context.")
            return
        }
        gameplayHost.emit(IndividualGameResult(context: second, status: .completed), launchIndex: 1)
        XCTAssertEqual(composition.route, .individual)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 1)

        gameplayHost.emit(IndividualGameResult(context: first, status: .completed), launchIndex: 0)
        XCTAssertEqual(composition.individualProgression.maxLevelCompleted(for: "G2"), 1)
    }

    func testPlaceholderGameplayCoordinatorFiltersForeignAndReleasedResults() {
        let coordinator = PlaceholderGameplayHostCoordinator()
        var delivered: [IndividualGameResult] = []
        var progression = IndividualPlaceProgression()
        guard let context = progression.selectLevel(placeID: "G2", level: 1) else {
            XCTFail("The first individual level must create a context for the host seam.")
            return
        }
        coordinator.start(context: context) { delivered.append($0) }

        let foreign = IndividualGameLaunchContext(
            contractVersion: context.contractVersion,
            sessionID: "late-session",
            gameID: context.gameID,
            flow: context.flow,
            placeID: context.placeID,
            level: context.level,
            difficulty: context.difficulty
        )
        XCTAssertFalse(coordinator.receive(IndividualGameResult(context: foreign, status: .completed)))
        XCTAssertTrue(coordinator.receive(IndividualGameResult(context: context, status: .completed)))
        XCTAssertEqual(delivered.count, 1)

        coordinator.releaseActiveSession()
        XCTAssertFalse(coordinator.receive(IndividualGameResult(context: context, status: .completed)))
        XCTAssertEqual(delivered.count, 1)
    }

    func testIOSBundleIncludesThePatchedGodotPackWithoutLooseProjectSources() throws {
        let enumerator = try XCTUnwrap(
            FileManager.default.enumerator(
                at: Bundle.main.bundleURL,
                includingPropertiesForKeys: nil
            )
        )
        let forbiddenExtensions: Set<String> = ["tscn", "gd", "gdextension"]
        let bundledFiles = enumerator.compactMap { $0 as? URL }
        let packagedArtifacts = bundledFiles.filter {
            forbiddenExtensions.contains($0.pathExtension.lowercased()) ||
                ($0.pathExtension.lowercased() == "framework" &&
                    $0.deletingPathExtension().lastPathComponent.localizedCaseInsensitiveContains("godot"))
        }

        XCTAssertTrue(packagedArtifacts.isEmpty, "Loose Godot project sources must not be copied into the app bundle: \(packagedArtifacts)")
        let executableName = Bundle.main.object(forInfoDictionaryKey: "CFBundleExecutable") as? String
        let packagedPacks = bundledFiles.filter {
            $0.pathExtension.lowercased() == "pck"
        }
        XCTAssertEqual(packagedPacks.map(\.lastPathComponent), ["\(executableName ?? "").pck"])
    }

    func testMusicToggleSharesMuteProgressWithVolumeAndBlocksSFXWithoutRestartingMusic() {
        let output = RecordingSessionAudioOutput()
        let audio = AudioSessionController(
            playlist: AudioPlaylist(
                tracks: [AudioTrack(id: "stroll-through-the-grand-plaza", resourceURL: URL(fileURLWithPath: "/unused/music.mp3"))],
                seed: 0
            ),
            output: output,
            transitionDriver: ManualAudioMuteTransitionDriver()
        )

        audio.onLifecycleResumed()
        audio.playSFX(.confirm)
        XCTAssertTrue(output.sfx.isEmpty, "SFX stays off until the intro callback.")

        audio.startAfterIntro()
        let effects: [AudioSFX] = [.navigate, .back, .confirm, .start, .toggle, .cancel, .result]
        effects.forEach(audio.playSFX)
        XCTAssertEqual(output.sfx, effects)

        audio.setMusicEnabled(false, animationProfile: .full)
        XCTAssertEqual(audio.muteProgress, 0, accuracy: 0.001)
        XCTAssertEqual(audio.muteTargetProgress, 1, accuracy: 0.001)
        XCTAssertEqual(audio.muteTransitionDurationMilliseconds, 300)
        XCTAssertTrue(audio.isPlaying, "Muting changes volume without pausing the current track.")
        XCTAssertEqual(output.pauseCount, 0)
        XCTAssertEqual(output.musicStartOffsets, [0])

        audio.advanceMuteTransition(byMilliseconds: 71)
        let partialProgress = audio.muteProgress
        XCTAssertEqual(partialProgress, 71.0 / 300.0, accuracy: 0.001)
        XCTAssertEqual(output.musicVolumes.last ?? -1, Float((1 + cos(.pi * Double(partialProgress))) / 2), accuracy: 0.001)
        audio.playSFX(.confirm)
        XCTAssertEqual(output.sfx, effects, "Disabling music also disables every button effect.")

        audio.setMusicEnabled(true, animationProfile: .full)
        XCTAssertEqual(audio.muteProgress, partialProgress, accuracy: 0.001)
        XCTAssertEqual(audio.muteTargetProgress, 0, accuracy: 0.001)
        XCTAssertEqual(audio.muteTransitionDurationMilliseconds, 71)
        audio.advanceMuteTransition(byMilliseconds: 72)
        XCTAssertEqual(audio.muteProgress, 0, accuracy: 0.001)
        XCTAssertEqual(output.musicStartOffsets, [0])
        XCTAssertEqual(output.pauseCount, 0)
        audio.playSFX(.confirm)
        XCTAssertEqual(output.sfx.count, effects.count + 1)

        audio.setMusicEnabled(false, animationProfile: .reduced)
        XCTAssertEqual(audio.muteTransitionDurationMilliseconds, 150)
        audio.setMusicEnabled(true, animationProfile: .off)
        XCTAssertEqual(audio.muteTransitionDurationMilliseconds, 0)
        XCTAssertEqual(audio.muteProgress, 0, accuracy: 0.001)
    }

    func testAudioResourcesResolveFromAppBundleWithExactAndroidHashesAndSizes() throws {
        let resources = AudioResourceCatalog(bundle: .main)
        let musicURL = try XCTUnwrap(resources.musicURL, "The bundled Android music track must resolve at runtime.")
        let sfxURL = try XCTUnwrap(resources.sfxURL, "The bundled Android button sound must resolve at runtime.")
        let music = try Data(contentsOf: musicURL)
        let sfx = try Data(contentsOf: sfxURL)

        XCTAssertEqual(music.count, 1_415_326)
        XCTAssertEqual(Self.sha256(music), "158574374945851e811a83529530ba74e131b19b6da270b56ac0b12675d1bfdc")
        XCTAssertEqual(sfx.count, 77_518)
        XCTAssertEqual(Self.sha256(sfx), "9686cea1f6574842217a7433cb08afd9e46d8f7fec7d0e87595d6fee4a8c6a12")

    }

    func testMissingAudioResourcesStaySilentWithoutThrowing() {
        let resources = AudioResourceCatalog(musicURL: nil, sfxURL: nil)
        let output = AVFoundationSessionAudioOutput(resources: resources)
        let audio = AudioSessionController(
            playlist: AudioPlaylist(
                tracks: [AudioTrack(id: "missing", resourceURL: nil)],
                seed: 0
            ),
            output: output,
            transitionDriver: ManualAudioMuteTransitionDriver()
        )

        audio.onLifecycleResumed()
        audio.startAfterIntro()

        XCTAssertFalse(audio.isPlaying)
        XCTAssertNoThrow(audio.playSFX(.confirm))
        XCTAssertFalse(output.playMusic(AudioTrack(id: "missing", resourceURL: nil), at: 0))
        output.releaseResources()
    }

    func testAppLifecycleAndInterruptionNotificationsPauseAndResumeTheSavedOffset() {
        let output = RecordingSessionAudioOutput()
        let audio = AudioSessionController(
            playlist: AudioPlaylist(
                tracks: [AudioTrack(id: "stroll-through-the-grand-plaza", resourceURL: URL(fileURLWithPath: "/unused/music.mp3"))],
                seed: 0
            ),
            output: output,
            transitionDriver: ManualAudioMuteTransitionDriver()
        )
        let composition = AppComposition(audioSession: audio)

        composition.setAppActive(true)
        composition.finishIntro()
        XCTAssertEqual(output.musicStartOffsets, [0])
        audio.playSFX(.confirm)
        XCTAssertEqual(output.sfx, [.confirm])

        composition.setAppActive(false)
        composition.setAppActive(false)
        audio.playSFX(.back)
        XCTAssertEqual(output.sfx, [.confirm], "Background sessions suppress SFX.")
        XCTAssertEqual(output.pauseCount, 1)
        composition.setAppActive(true)
        XCTAssertEqual(output.resumeOffsets, [4_321])
        audio.playSFX(.back)
        XCTAssertEqual(output.sfx, [.confirm, .back])

        let began = Notification(
            name: AVAudioSession.interruptionNotification,
            userInfo: [AVAudioSessionInterruptionTypeKey: AVAudioSession.InterruptionType.began.rawValue]
        )
        composition.handleAudioInterruption(began)
        composition.handleAudioInterruption(began)
        XCTAssertEqual(output.pauseCount, 2)

        let endedWithoutResume = Notification(
            name: AVAudioSession.interruptionNotification,
            userInfo: [AVAudioSessionInterruptionTypeKey: AVAudioSession.InterruptionType.ended.rawValue]
        )
        composition.handleAudioInterruption(endedWithoutResume)
        XCTAssertEqual(output.resumeOffsets, [4_321])
        audio.playSFX(.toggle)
        XCTAssertEqual(output.sfx, [.confirm, .back, .toggle], "Ended interruptions allow button effects while music waits for an explicit resume.")

        let endedWithResume = Notification(
            name: AVAudioSession.interruptionNotification,
            userInfo: [
                AVAudioSessionInterruptionTypeKey: AVAudioSession.InterruptionType.ended.rawValue,
                AVAudioSessionInterruptionOptionKey: AVAudioSession.InterruptionOptions.shouldResume.rawValue
            ]
        )
        composition.handleAudioInterruption(endedWithResume)
        composition.handleAudioInterruption(endedWithResume)
        XCTAssertEqual(output.resumeOffsets, [4_321, 4_321])
        XCTAssertEqual(output.musicStartOffsets, [0])
    }

    func testTestDependenciesProvideSilentAudioOutputForAutomaticUIFlows() {
        let audio = AppDependencies.test.makeAudioSession()

        XCTAssertTrue(audio.musicEnabled)
        audio.onLifecycleResumed()
        audio.startAfterIntro()
        XCTAssertTrue(audio.isPlaying, "The fake output keeps policy tests observable without starting an audible player.")
        audio.playSFX(.confirm)
        audio.close()
    }

    private static func sha256(_ data: Data) -> String {
        SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
    }
}

private final class RecordingSessionAudioOutput: SessionAudioOutput {
    private(set) var musicStartOffsets: [Int64] = []
    private(set) var resumeOffsets: [Int64] = []
    private(set) var pauseCount = 0
    private(set) var musicVolumes: [Float] = []
    private(set) var sfx: [AudioSFX] = []
    private var completion: (() -> Void)?

    func playMusic(_ track: AudioTrack, at position: Int64) -> Bool {
        musicStartOffsets.append(position)
        return true
    }

    func resumeMusic(_ track: AudioTrack, at position: Int64) -> Bool {
        resumeOffsets.append(position)
        return true
    }

    func pauseMusic() -> Int64 {
        pauseCount += 1
        return 4_321
    }

    func setMusicVolume(_ normalizedVolume: Float) { musicVolumes.append(normalizedVolume) }
    func playSFX(_ effect: AudioSFX) { sfx.append(effect) }
    func setMusicCompletionHandler(_ handler: @escaping () -> Void) { completion = handler }
    func releaseResources() {}
}

private final class RecordingGameplayHost: GameplayHosting {
    private(set) var activeContext: IndividualGameLaunchContext?
    private(set) var releaseCount = 0
    private var resultCallbacks: [(IndividualGameResult) -> Void] = []

    func start(
        context: IndividualGameLaunchContext,
        onResult: @escaping (IndividualGameResult) -> Void
    ) {
        activeContext = context
        resultCallbacks.append(onResult)
    }

    func releaseActiveSession() {
        activeContext = nil
        releaseCount += 1
    }

    func emit(_ result: IndividualGameResult, launchIndex: Int) {
        resultCallbacks[launchIndex](result)
    }
}

private final class RecordingCupGameplayHost: CupGameplayHosting {
    private(set) var activeContext: CupGameLaunchContext?
    private(set) var contexts: [CupGameLaunchContext] = []
    private(set) var releaseCount = 0
    private var resultCallbacks: [(CupGameResult) -> Void] = []

    func start(
        context: CupGameLaunchContext,
        onResult: @escaping (CupGameResult) -> Void
    ) {
        activeContext = context
        contexts.append(context)
        resultCallbacks.append(onResult)
    }

    func releaseActiveSession() {
        activeContext = nil
        releaseCount += 1
    }

    func emit(_ result: CupGameResult, launchIndex: Int) {
        resultCallbacks[launchIndex](result)
    }
}

private final class SynchronousCompletionCupGameplayHost: CupGameplayHosting {
    private(set) var activeContext: CupGameLaunchContext?
    private(set) var contexts: [CupGameLaunchContext] = []
    private var didEmitInitialResult = false

    func start(
        context: CupGameLaunchContext,
        onResult: @escaping (CupGameResult) -> Void
    ) {
        activeContext = context
        contexts.append(context)
        guard !didEmitInitialResult, context.currentRound == 1 else { return }
        didEmitInitialResult = true
        if let result = CupGameResult.completed(sessionID: context.sessionID, gameID: context.gameID) {
            onResult(result)
        }
    }

    func releaseActiveSession() {
        activeContext = nil
    }
}

private final class ManualAudioMuteTransitionDriver: AudioMuteTransitionDriver {
    private var onTick: ((Int) -> Void)?

    func start(_ onTick: @escaping (Int) -> Void) { self.onTick = onTick }
    func stop() { onTick = nil }
}

@MainActor
private final class ManualIntroFrameClock: IntroFrameClock {
    private(set) var now: TimeInterval = 0
    private var onFrame: ((TimeInterval) -> Void)?

    func start(_ onFrame: @escaping (TimeInterval) -> Void) {
        self.onFrame = onFrame
    }

    func stop() {
        onFrame = nil
    }

    func advance(to time: TimeInterval) {
        now = time
        onFrame?(time)
    }
}
