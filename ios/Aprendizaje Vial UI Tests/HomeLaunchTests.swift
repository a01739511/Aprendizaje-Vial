import XCTest
import UIKit

final class HomeLaunchTests: XCTestCase {
    func testGodotKeepsLandscapeAndFollowsHalfTurnFromLandscapeLeft() {
        assertProductionGodotOrientation(initialDeviceOrientation: .landscapeLeft, halfTurnDeviceOrientation: .landscapeRight)
    }

    func testGodotKeepsLandscapeAndFollowsHalfTurnFromLandscapeRight() {
        assertProductionGodotOrientation(initialDeviceOrientation: .landscapeRight, halfTurnDeviceOrientation: .landscapeLeft)
    }

    func testStartingSelectedMultiplayerGamesPresentsTheCupGameplayPlaceholder() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        XCTAssertTrue(app.buttons["Multijugador"].waitForExistence(timeout: 5))
        app.buttons["Multijugador"].tap()
        app.buttons["multiplayer.setup.next"].tap()
        app.buttons["minigame.option.memorama"].tap()
        app.buttons["minigame.option.carrera-reacciones"].tap()
        app.buttons["JUGAR"].tap()

        XCTAssertTrue(
            app.staticTexts["gameplay.placeholder.title"].waitForExistence(timeout: 3),
            "Confirming the exact ordered game selection should start round one of the cup."
        )
        app.buttons["gameplay.placeholder.finish"].tap()
        XCTAssertTrue(
            app.buttons["Multijugador"].waitForExistence(timeout: 2),
            "Finishing multiplayer gameplay returns directly to HOME."
        )
    }

    func testBackButtonDuringCupGameplayCancelsAndReturnsHome() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        XCTAssertTrue(app.buttons["Multijugador"].waitForExistence(timeout: 5))
        app.buttons["Multijugador"].tap()
        app.buttons["multiplayer.setup.next"].tap()
        app.buttons["minigame.option.memorama"].tap()
        app.buttons["minigame.option.carrera-reacciones"].tap()
        app.buttons["JUGAR"].tap()

        XCTAssertTrue(app.staticTexts["gameplay.placeholder.title"].waitForExistence(timeout: 3))
        app.buttons["gameplay.placeholder.back"].tap()

        XCTAssertTrue(
            app.buttons["Multijugador"].waitForExistence(timeout: 3),
            "The cup gameplay Back action cancels the session and returns directly to HOME."
        )
    }

    func testCupFakeHostAdvancesToNextOrderedRoundAndCanFinishAtHome() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies", "--cup-host-auto-complete-first-round"]
        app.launch()

        XCTAssertTrue(app.buttons["Multijugador"].waitForExistence(timeout: 5))
        app.buttons["Multijugador"].tap()
        app.buttons["multiplayer.setup.next"].tap()
        app.buttons["minigame.option.memorama"].tap()
        app.buttons["minigame.option.carrera-reacciones"].tap()
        app.buttons["JUGAR"].tap()

        let gameplayTitle = app.staticTexts["gameplay.placeholder.title"]
        XCTAssertTrue(gameplayTitle.waitForExistence(timeout: 3))
        let secondRound = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "value == %@", "Ronda 2 de 2: carrera-reacciones"),
            object: gameplayTitle
        )
        XCTAssertEqual(
            XCTWaiter.wait(for: [secondRound], timeout: 3),
            .completed,
            "The fake host should advance directly to the next selected game."
        )
        app.buttons["gameplay.placeholder.finish"].tap()
        XCTAssertTrue(
            app.buttons["Multijugador"].waitForExistence(timeout: 5),
            "Finishing the final cup round should return directly to HOME."
        )
    }

    func testCupCanBeFinishedRepeatedlyWithoutStackingGameplayControls() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        XCTAssertTrue(app.buttons["Multijugador"].waitForExistence(timeout: 5))

        func startCup() {
            if app.buttons["Multijugador"].exists {
                app.buttons["Multijugador"].tap()
            }
            app.buttons["multiplayer.setup.next"].tap()
            for id in ["memorama", "carrera-reacciones"] {
                let option = app.buttons["minigame.option.\(id)"]
                if !(option.value as? String ?? "").hasPrefix("Seleccionado ") {
                    option.tap()
                }
            }
            XCTAssertTrue(app.buttons["JUGAR"].isEnabled)
            app.buttons["JUGAR"].tap()
        }

        func assertOneGameplayPlaceholder(file: StaticString = #filePath, line: UInt = #line) {
            let title = app.staticTexts.matching(identifier: "gameplay.placeholder.title")
            let back = app.buttons.matching(identifier: "gameplay.placeholder.back")
            let finish = app.buttons.matching(identifier: "gameplay.placeholder.finish")
            XCTAssertTrue(title.firstMatch.waitForExistence(timeout: 3), file: file, line: line)
            XCTAssertEqual(title.count, 1, "Only one gameplay placeholder should be in the hierarchy.", file: file, line: line)
            XCTAssertEqual(back.count, 1, "Only one Back action should be in the hierarchy.", file: file, line: line)
            XCTAssertEqual(finish.count, 1, "Only one Finish action should be in the hierarchy.", file: file, line: line)
        }

        func finishCupAndAssertHome(file: StaticString = #filePath, line: UInt = #line) {
            app.buttons["gameplay.placeholder.finish"].tap()
            let multiplayer = app.buttons["Multijugador"]
            XCTAssertTrue(multiplayer.waitForExistence(timeout: 3), "Finishing the cup should return to HOME.", file: file, line: line)
            let titleDisappears = XCTNSPredicateExpectation(
                predicate: NSPredicate(format: "exists == false"),
                object: app.staticTexts["gameplay.placeholder.title"]
            )
            XCTAssertEqual(XCTWaiter.wait(for: [titleDisappears], timeout: 3), .completed, file: file, line: line)
        }

        startCup()
        assertOneGameplayPlaceholder()
        finishCupAndAssertHome()

        startCup()
        assertOneGameplayPlaceholder()
        finishCupAndAssertHome()
    }

    func testMiniGameSelectorShowsAndroidCatalogArtworkAndAccessibleSelectionOrder() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        XCTAssertTrue(app.buttons["Multijugador"].waitForExistence(timeout: 5))
        app.buttons["Multijugador"].tap()
        app.buttons["multiplayer.setup.next"].tap()

        let expectedOptions = [
            ("memorama", "Memorama"),
            ("carrera-reacciones", "Carrera de Reacciones")
        ]
        for (id, title) in expectedOptions {
            let option = app.buttons["minigame.option.\(id)"]
            XCTAssertTrue(option.waitForExistence(timeout: 2), "Missing Android minigame option \(id).")
            XCTAssertEqual(option.label, title)
        }
        for artworkKey in [
            "minigame_memorama",
            "minigame_carrera_reacciones"
        ] {
            XCTAssertTrue(
                app.descendants(matching: .any)["minigame.artwork.\(artworkKey)"].firstMatch.exists,
                "The selector must render the Android artwork for \(artworkKey)."
            )
        }

        let first = app.buttons["minigame.option.memorama"]
        let second = app.buttons["minigame.option.carrera-reacciones"]
        first.tap()
        second.tap()
        XCTAssertEqual(first.value as? String, "Seleccionado 1 de 2")
        XCTAssertEqual(second.value as? String, "Seleccionado 2 de 2")
        XCTAssertTrue(app.buttons["JUGAR"].isEnabled)
    }

    func testRandomMiniGameSelectionLaunchesSameFirstCupRoundOnRelaunch() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let optionIDs = ["memorama", "carrera-reacciones"]

        func runRandomSelection(in app: XCUIApplication) -> String {
            XCTAssertTrue(app.buttons["Multijugador"].waitForExistence(timeout: 5))
            app.buttons["Multijugador"].tap()
            app.buttons["multiplayer.setup.next"].tap()
            let randomButton = app.buttons["AL AZAR"]
            XCTAssertTrue(randomButton.waitForExistence(timeout: 2))
            randomButton.tap()

            let randomSurface = app.otherElements["minigame.random"]
            XCTAssertTrue(randomSurface.waitForExistence(timeout: 2))
            let currentRound = app.staticTexts["gameplay.placeholder.title"]
            XCTAssertTrue(currentRound.waitForExistence(timeout: 8))
            let roundValue = currentRound.value as? String ?? ""
            let prefix = "Ronda 1 de 2: "
            XCTAssertTrue(roundValue.hasPrefix(prefix), "Expected the randomized cup to launch round one, received: \(roundValue)")
            let gameID = optionIDs.first { roundValue == "\(prefix)\($0)" }
            XCTAssertNotNil(gameID, "The first cup round should use an Android catalog ID.")
            return gameID ?? ""
        }

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()
        let first = runRandomSelection(in: app)
        app.terminate()
        app.launch()
        let repeated = runRandomSelection(in: app)
        XCTAssertEqual(first, repeated, "The injected seed must reproduce the same ordered selection.")
    }

    func testIndividualMapExposesManifestPlaceMarker() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()

        let expectedPlaces = [
            (id: "G2", name: "ESCUELA", value: "Desbloqueado", isEnabled: true),
            (id: "G9", name: "Escuela de manejo", value: "Desbloqueado", isEnabled: true)
        ]
        for place in expectedPlaces {
            let marker = app.buttons["individual.place.\(place.id)"]
            XCTAssertTrue(marker.waitForExistence(timeout: 5), "The map should expose the real \(place.id) place marker.")
            XCTAssertEqual(marker.label, place.name)
            XCTAssertEqual(marker.value as? String, place.value)
            XCTAssertEqual(marker.isEnabled, place.isEnabled)
            XCTAssertTrue(marker.isHittable)
        }
    }

    func testTappingG2MarkerOpensItsCompactPopup() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        let marker = app.buttons["individual.place.G2"]
        XCTAssertTrue(marker.waitForExistence(timeout: 5))
        marker.tap()

        let popup = app.descendants(matching: .any)["individual.place.popup"]
        XCTAssertTrue(popup.waitForExistence(timeout: 3), "Tapping the unlocked place marker should open its place popup.")
    }

    func testTappingG9MarkerOpensItsPlacePopup() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        let marker = app.buttons["individual.place.G9"]
        XCTAssertTrue(marker.waitForExistence(timeout: 5))
        XCTAssertTrue(marker.isHittable)
        marker.tap()

        let popup = app.descendants(matching: .any)["individual.place.popup"]
        XCTAssertTrue(popup.waitForExistence(timeout: 3), "Tapping unlocked place G9 should open its place popup.")
        XCTAssertTrue(app.staticTexts["Escuela de manejo"].exists)
    }

    func testG2PopupExposesSchoolFacadeAccessibilityDescription() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        app.buttons["individual.place.G2"].tap()

        let popup = app.descendants(matching: .any)["individual.place.popup"]
        XCTAssertTrue(popup.waitForExistence(timeout: 3))
        let facade = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@", "Fachada de la escuela"))
            .firstMatch
        XCTAssertTrue(facade.waitForExistence(timeout: 2), "The G2 school facade should expose its Android-equivalent accessibility description.")
        XCTAssertEqual(facade.label, "Fachada de la escuela")
    }

    func testG9PopupExposesDrivingTrackAccessibilityDescription() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = [
            "--use-test-dependencies",
            "--individual-secondary-place-popup-accessibility-fixture"
        ]
        app.launch()

        let popup = app.descendants(matching: .any)["individual.place.popup"]
        XCTAssertTrue(popup.waitForExistence(timeout: 5), "The debug fixture should open the unlocked secondary-place popup.")
        let placeName = app.staticTexts["Escuela de manejo"]
        XCTAssertTrue(placeName.waitForExistence(timeout: 2), "The popup should represent unlocked place G9.")
        let trackArtwork = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@", "Pista de la escuela de manejo"))
            .firstMatch
        XCTAssertTrue(trackArtwork.waitForExistence(timeout: 2))
        XCTAssertTrue(popup.frame.intersects(trackArtwork.frame))
    }

    func testCompactPlacePopupShowsLevelAvailabilityAndSelection() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        app.buttons["individual.place.G2"].tap()

        let popup = app.descendants(matching: .any)["individual.place.popup"]
        XCTAssertTrue(popup.waitForExistence(timeout: 3))
        XCTAssertEqual(popup.value as? String, "compact")
        let closeButton = app.buttons["individual.place.popup.close"]
        assertPopupUsesAndroidViewportScale(popup, in: app)
        XCTAssertTrue(app.staticTexts["Niveles"].exists)
        XCTAssertEqual(app.staticTexts["individual.place.popup.progress"].label, "Progreso: 0/5")

        let firstLevel = app.buttons["individual.place.popup.level.1"]
        XCTAssertTrue(firstLevel.exists)
        XCTAssertTrue(firstLevel.isEnabled)
        XCTAssertEqual(firstLevel.value as? String, "Disponible")
        for level in 2...5 {
            let lockedLevel = app.buttons["individual.place.popup.level.\(level)"]
            XCTAssertTrue(lockedLevel.exists)
            XCTAssertFalse(lockedLevel.isEnabled)
            XCTAssertEqual(lockedLevel.value as? String, "Bloqueado")
        }

        XCTAssertTrue(closeButton.isHittable)
        app.buttons["individual.place.popup.close"].tap()
        assertPopupEventuallyDismisses(popup)

        app.buttons["individual.place.G2"].tap()
        app.buttons["individual.place.popup.level.1"].tap()
        assertPopupEventuallyDismisses(popup, message: "Selecting the available level should deliver a launch context and close the popup.")
        XCTAssertTrue(app.staticTexts["gameplay.placeholder.title"].waitForExistence(timeout: 2))
        XCTAssertEqual(app.staticTexts["gameplay.placeholder.title"].label, "Gameplay")
        let finish = app.buttons["gameplay.placeholder.finish"]
        XCTAssertTrue(finish.isHittable)
        XCTAssertEqual(finish.label, "Finalizar gameplay")
        finish.tap()

        XCTAssertTrue(app.buttons["individual.place.G2"].exists)
    }

    func testRegularPlacePopupFitsIPadAndKeepsControlsVisible() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        app.buttons["individual.place.G2"].tap()

        let popup = app.descendants(matching: .any)["individual.place.popup"]
        XCTAssertTrue(popup.waitForExistence(timeout: 3))
        XCTAssertEqual(popup.value as? String, "regular")
        assertPopupUsesAndroidViewportScale(popup, in: app)
        XCTAssertTrue(app.staticTexts["ESCUELA"].exists)
        XCTAssertEqual(app.staticTexts["individual.place.popup.progress"].label, "Progreso: 0/5")
        XCTAssertTrue(app.buttons["individual.place.popup.close"].isHittable)
        XCTAssertTrue(app.buttons["individual.place.popup.level.1"].isHittable)
        XCTAssertTrue(app.buttons["individual.place.popup.level.1"].isEnabled)
        for level in 2...5 {
            let lockedLevel = app.buttons["individual.place.popup.level.\(level)"]
            XCTAssertTrue(lockedLevel.exists)
            XCTAssertFalse(lockedLevel.isEnabled)
        }
        app.buttons["individual.place.popup.close"].tap()
        assertPopupEventuallyDismisses(popup)
    }

    func testPlaceMarkerScalesWithTheMapOnPinch() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        let viewport = app.otherElements["individual.map.viewport"]
        XCTAssertTrue(viewport.waitForExistence(timeout: 5))
        let marker = app.buttons["individual.place.G2"]
        XCTAssertTrue(marker.waitForExistence(timeout: 5))
        let originalDiameter = marker.frame.width

        viewport.pinch(withScale: 2, velocity: 1)

        XCTAssertGreaterThan(
            marker.frame.width,
            originalDiameter * 1.5,
            "Place markers should retain their world-space size as the map zooms."
        )
    }

    func testPlaceMarkerHitTargetUsesItsWorldCircleAfterPanAndZoom() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        let viewport = app.otherElements["individual.map.viewport"]
        XCTAssertTrue(viewport.waitForExistence(timeout: 5))
        let marker = app.buttons["individual.place.G2"]
        XCTAssertTrue(marker.waitForExistence(timeout: 5))

        viewport.pinch(withScale: 2, velocity: 1)
        let panStart = viewport.coordinate(withNormalizedOffset: CGVector(dx: 0.20, dy: 0.75))
        let panEnd = viewport.coordinate(withNormalizedOffset: CGVector(dx: 0.45, dy: 0.45))
        panStart.press(forDuration: 0.05, thenDragTo: panEnd)
        XCTAssertTrue(marker.isHittable)

        let markerFrame = marker.frame
        let viewportFrame = viewport.frame
        XCTAssertGreaterThan(markerFrame.midY, viewportFrame.minY + viewportFrame.height * 0.2)
        let radius = markerFrame.width / 2
        func worldOffsetPoint(_ xRatio: CGFloat, _ yRatio: CGFloat) -> XCUICoordinate {
            let x = markerFrame.midX + radius * xRatio
            let y = markerFrame.midY + radius * yRatio
            return viewport.coordinate(withNormalizedOffset: CGVector(
                dx: (x - viewportFrame.minX) / viewportFrame.width,
                dy: (y - viewportFrame.minY) / viewportFrame.height
            ))
        }
        func assertG2PopupOpens(at point: XCUICoordinate, file: StaticString = #filePath, line: UInt = #line) {
            point.tap()
            XCTAssertTrue(
                app.descendants(matching: .any)["individual.place.popup"].waitForExistence(timeout: 3),
                file: file,
                line: line
            )
            app.buttons["individual.place.popup.close"].tap()
        }

        // The corner of PlaceBounds and a point 500 world units from its centre are both inside the 576-unit hit circle.
        assertG2PopupOpens(at: worldOffsetPoint(256 / 576, 256 / 576))
        assertG2PopupOpens(at: worldOffsetPoint(500 / 576, 0))

        // This point lies outside the circle but inside the marker's rectangular frame.
        worldOffsetPoint(500 / 576, 500 / 576).tap()
        XCTAssertFalse(app.descendants(matching: .any)["individual.place.popup"].exists)

        // 600 world units from the centre is beyond the circular hit radius.
        worldOffsetPoint(600 / 576, 0).tap()
        XCTAssertFalse(app.descendants(matching: .any)["individual.place.popup"].exists)
    }

    func testMapNativeGesturesPreserveWorldHitTargetInLandscape() {
        XCUIDevice.shared.orientation = .landscapeLeft
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies", "--map-gesture-fixture"]
        app.launch()
        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()
        let viewport = app.otherElements["individual.map.viewport"]
        guard viewport.waitForExistence(timeout: 5) else {
            XCTFail("The illustrated map must expose its native gesture surface.")
            return
        }
        let ready = NSPredicate(format: "label == %@", "Mapa listo")
        expectation(for: ready, evaluatedWith: viewport)
        waitForExpectations(timeout: 5)
        XCTAssertGreaterThan(viewport.frame.width, viewport.frame.height)
        let marker = app.buttons["individual.map.gestureFixture"]
        XCTAssertTrue(marker.waitForExistence(timeout: 2))
        XCTAssertTrue(marker.isHittable)
        let originalValue = viewport.value as? String
        viewport.pinch(withScale: 2, velocity: 1)
        XCTAssertNotEqual(viewport.value as? String, originalValue)
        let markerBeforePan = marker.frame
        let start = viewport.coordinate(withNormalizedOffset: CGVector(dx: 0.28, dy: 0.68))
        let end = viewport.coordinate(withNormalizedOffset: CGVector(dx: 0.48, dy: 0.68))
        start.press(forDuration: 0.05, thenDragTo: end)
        XCTAssertGreaterThan(marker.frame.midX - markerBeforePan.midX, 30)
        XCTAssertTrue(marker.isHittable)
        marker.tap()
        XCTAssertEqual(marker.value as? String, "9728,6144")
    }
    func testAppCompositionUsesInjectedTestDependencies() {
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        XCTAssertTrue(
            app.buttons["Individual"].waitForExistence(timeout: 0.35),
            "The app composition should use the injected intro completion dependency."
        )
    }

    func testIntroCompletesAndHomeExposesAnAction() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launch()

        XCTAssertTrue(
            app.buttons["Individual"].waitForExistence(timeout: 10),
            "The intro should complete and expose the Individual action on HOME."
        )
    }

    func testIntroOverlayAbsorbsTapsAndHidesHomeControls() {
        let app = XCUIApplication()
        app.launchArguments = ["--hold-intro-for-tests"]
        app.launch()

        let intro = app.descendants(matching: .any)["ado.intro.overlay"]
        XCTAssertTrue(intro.waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["Individual"].isHittable)
        intro.tap()
        XCTAssertTrue(intro.exists, "Touch input must not dismiss or skip the intro.")
        XCTAssertFalse(app.buttons["Individual"].isHittable)
    }

    func testHomeActionsRemainAccessibleInLandscapeWindow() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        let multiplayer = app.buttons["Multijugador"]
        let info = app.buttons["Información, Fundación ADO"]
        let music = app.buttons["Música"]

        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        XCTAssertTrue(individual.isHittable)
        XCTAssertTrue(multiplayer.isHittable)
        XCTAssertTrue(info.isHittable)
        XCTAssertTrue(music.isHittable)
    }

    func testHomeActionsExposeAccessibleStateAndOnlyCheckpointChoices() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        let multiplayer = app.buttons["Multijugador"]
        let info = app.buttons["Información, Fundación ADO"]
        let music = app.buttons["Música"]

        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        XCTAssertTrue(individual.isHittable)
        XCTAssertTrue(multiplayer.isHittable)
        XCTAssertTrue(info.isHittable)
        XCTAssertTrue(music.isHittable)
        XCTAssertEqual(music.value as? String, "Activada")
        XCTAssertEqual(music.frame.midY, info.frame.midY, accuracy: 2)
        XCTAssertLessThan(info.frame.midX, music.frame.midX)
        XCTAssertEqual(individual.frame.midY, multiplayer.frame.midY, accuracy: 2)
        XCTAssertLessThan(individual.frame.maxY, info.frame.minY)

        for unavailableChoice in ["Tienda", "Guardar", "Iniciar sesión", "Login"] {
            XCTAssertFalse(
                app.buttons[unavailableChoice].exists,
                "HOME must not expose the \(unavailableChoice) route."
            )
        }
    }

    func testMusicControlReportsItsStateAfterOneToggle() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let music = app.buttons["Música"]
        XCTAssertTrue(music.waitForExistence(timeout: 5))
        music.tap()

        let disabledMusic = app.buttons["Música"]
        XCTAssertEqual(disabledMusic.value as? String, "Desactivada")
        disabledMusic.tap()
        XCTAssertEqual(app.buttons["Música"].value as? String, "Activada")
    }

    func testHomeRemainsLandscapeWhenPortraitOrientationIsRequested() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies", "--capture-interface-orientation"]
        app.launch()

        XCTAssertTrue(app.buttons["Individual"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 2))
        let interfaceOrientation = orientationProbe("ios.orientation.interface", in: app)
        XCTAssertTrue(interfaceOrientation.waitForExistence(timeout: 3))
        let landscapeOrientation = interfaceOrientation.label
        XCTAssertTrue(["landscapeLeft", "landscapeRight"].contains(landscapeOrientation))

        XCUIDevice.shared.orientation = .portrait

        let window = app.windows.firstMatch
        XCTAssertTrue(window.waitForExistence(timeout: 2))
        waitForLabel(interfaceOrientation, toEqual: landscapeOrientation, timeout: 10)

        let titles = ["Individual", "Multijugador", "Información, Fundación ADO", "Música"]
        let actions = titles.map { app.buttons[$0] }
        for action in actions {
            XCTAssertTrue(action.waitForExistence(timeout: 2))
        }
        let hittableActions = actions.map { action in
            XCTNSPredicateExpectation(
                predicate: NSPredicate(format: "isHittable == true"),
                object: action
            )
        }
        XCTAssertEqual(XCTWaiter.wait(for: hittableActions, timeout: 5), .completed)
        for (title, action) in zip(titles, actions) {
            XCTAssertTrue(action.isHittable, "The \(title) HOME action should remain hittable after portrait is requested.")
        }
    }

    func testHomeRequestsLandscapeWhenDeviceStartsPortrait() {
        XCUIDevice.shared.orientation = .portrait

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies", "--capture-interface-orientation"]
        app.launch()

        XCTAssertTrue(app.buttons["Individual"].waitForExistence(timeout: 10))
        let interfaceOrientation = orientationProbe("ios.orientation.interface", in: app)
        let rootPolicy = orientationProbe("ios.orientation.rootPolicy", in: app)
        XCTAssertTrue(interfaceOrientation.waitForExistence(timeout: 3))
        XCTAssertTrue(rootPolicy.waitForExistence(timeout: 3))
        waitForLabel(rootPolicy, containing: "auto=true left=true right=true", timeout: 10)
        let orientationDeadline = ProcessInfo.processInfo.systemUptime + 5
        while !["landscapeLeft", "landscapeRight"].contains(interfaceOrientation.label),
              ProcessInfo.processInfo.systemUptime < orientationDeadline {
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.1))
        }
        XCTAssertTrue(
            ["landscapeLeft", "landscapeRight"].contains(interfaceOrientation.label),
            "The app must open in landscape; the scene reported \(interfaceOrientation.label), policy \(rootPolicy.label)."
        )
    }

    func testBackFromIndividualMapReturnsToHome() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let individual = app.buttons["Individual"]
        XCTAssertTrue(individual.waitForExistence(timeout: 5))
        individual.tap()

        let back = app.buttons["Back"]
        XCTAssertTrue(back.waitForExistence(timeout: 2))
        back.tap()
        XCTAssertTrue(individual.waitForExistence(timeout: 2))
    }

    func testBackFromMultiplayerSelectorReturnsToSetup() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let multiplayer = app.buttons["Multijugador"]
        XCTAssertTrue(multiplayer.waitForExistence(timeout: 5))
        multiplayer.tap()

        let next = app.buttons["multiplayer.setup.next"]
        XCTAssertTrue(next.waitForExistence(timeout: 2))
        XCTAssertTrue(next.isHittable)
        for title in ["JUGADORES", "EQUIPOS", "RONDAS"] {
            let cardTitle = app.staticTexts[title]
            XCTAssertTrue(cardTitle.waitForExistence(timeout: 2))
            XCTAssertTrue(cardTitle.isHittable)
        }
        next.tap()

        let selectorHeading = app.staticTexts["MINIJUEGOS"]
        XCTAssertTrue(selectorHeading.waitForExistence(timeout: 2))
        let back = app.buttons["navigation.back"].firstMatch
        XCTAssertTrue(back.isHittable)
        back.tap()
        XCTAssertTrue(app.staticTexts["CONFIGURACIÓN DE PARTIDA"].waitForExistence(timeout: 2))
    }

    func testMultiplayerSetupExposesEveryAndroidOptionAndBackContinuity() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let multiplayer = app.buttons["Multijugador"]
        XCTAssertTrue(multiplayer.waitForExistence(timeout: 5))
        multiplayer.tap()

        for count in [2, 3, 4] {
            let option = app.buttons["multiplayer.setup.players.\(count)"]
            XCTAssertTrue(option.waitForExistence(timeout: 2))
            XCTAssertTrue(option.isHittable)
            option.tap()
            XCTAssertEqual(option.value as? String, "Seleccionado")
        }

        let noTeams = app.buttons["multiplayer.setup.teams.no"]
        let teams = app.buttons["multiplayer.setup.teams.yes"]
        XCTAssertTrue(noTeams.waitForExistence(timeout: 2))
        XCTAssertTrue(teams.exists)
        noTeams.tap()
        XCTAssertEqual(noTeams.value as? String, "Seleccionado")
        teams.tap()
        XCTAssertEqual(teams.value as? String, "Seleccionado")

        let rounds = app.otherElements["multiplayer.setup.rounds"]
        XCTAssertTrue(rounds.waitForExistence(timeout: 2))
        for choice in [
            (fraction: 0.03, value: "1"),
            (fraction: 0.97, value: "2")
        ] {
            rounds.coordinate(withNormalizedOffset: CGVector(dx: choice.fraction, dy: 0.5)).tap()
            XCTAssertEqual(rounds.value as? String, choice.value)
        }

        app.buttons["multiplayer.setup.next"].tap()
        XCTAssertTrue(app.staticTexts["MINIJUEGOS"].waitForExistence(timeout: 2))
        XCTAssertTrue(app.staticTexts["4 JUGADORES"].exists)
        XCTAssertTrue(app.staticTexts["2 RONDAS"].exists)
        XCTAssertTrue(app.staticTexts["POR EQUIPOS"].exists)

        app.buttons["navigation.back"].firstMatch.tap()
        XCTAssertTrue(app.staticTexts["CONFIGURACIÓN DE PARTIDA"].waitForExistence(timeout: 2))
        XCTAssertEqual(app.buttons["multiplayer.setup.players.4"].value as? String, "Seleccionado")
        XCTAssertEqual(app.buttons["multiplayer.setup.teams.yes"].value as? String, "Seleccionado")
        XCTAssertEqual(app.otherElements["multiplayer.setup.rounds"].value as? String, "2")

        app.buttons["navigation.back"].firstMatch.tap()
        XCTAssertTrue(multiplayer.waitForExistence(timeout: 2))
        multiplayer.tap()
        XCTAssertEqual(app.buttons["multiplayer.setup.players.2"].value as? String, "Seleccionado")
        XCTAssertEqual(app.buttons["multiplayer.setup.teams.no"].value as? String, "Seleccionado")
        XCTAssertEqual(app.otherElements["multiplayer.setup.rounds"].value as? String, "2")
    }

    func testClosingInfoOverlayKeepsTheCurrentHomeDestination() {
        XCUIDevice.shared.orientation = .landscapeLeft

        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let info = app.buttons["Información, Fundación ADO"]
        XCTAssertTrue(info.waitForExistence(timeout: 5))
        info.tap()

        let close = app.buttons["info.close"]
        XCTAssertTrue(close.waitForExistence(timeout: 2))
        XCTAssertTrue(close.isHittable)
        close.tap()
        XCTAssertFalse(close.waitForExistence(timeout: 1))
        XCTAssertTrue(app.buttons["Individual"].waitForExistence(timeout: 2))
        XCTAssertTrue(app.buttons["Individual"].isHittable)
    }

    func testInfoOverlayActionsRemainAccessibleInCompactLandscapeWindow() {
        XCUIDevice.shared.orientation = .landscapeLeft
        assertInfoOverlayContentAndActions(expectedCompactWindow: true)
    }

    func testInfoOverlayActionsRemainAccessibleInRegularLandscapeWindow() {
        XCUIDevice.shared.orientation = .landscapeLeft
        assertInfoOverlayContentAndActions(expectedCompactWindow: false)
    }

    private func assertInfoOverlayContentAndActions(expectedCompactWindow: Bool) {
        let app = XCUIApplication()
        app.launchArguments = ["--use-test-dependencies"]
        app.launch()

        let info = app.buttons["Información, Fundación ADO"]
        XCTAssertTrue(info.waitForExistence(timeout: 5))
        info.tap()

        let window = app.windows.firstMatch
        XCTAssertGreaterThan(window.frame.width, window.frame.height)
        let isCompactWindow = window.frame.width < 760 || window.frame.height < 760
        XCTAssertEqual(isCompactWindow, expectedCompactWindow)
        XCTAssertTrue(app.staticTexts["La parte más humana de MOBILITY ADO®"].waitForExistence(timeout: 2))
        XCTAssertTrue(app.staticTexts["Trabajamos por comunidades sostenibles en el Sur, Golfo y Sureste de México."].exists)
        XCTAssertTrue(app.staticTexts["NUESTRAS RUTAS"].exists)
        for title in [
            "DESARROLLO DE MUJERES",
            "CUIDADO DEL MEDIO AMBIENTE",
            "EDUCACIÓN VIAL Y PROTECCIÓN CIVIL",
            "VOLUNTARIADO CORPORATIVO"
        ] {
            XCTAssertTrue(app.staticTexts[title].exists, "Missing INFO route title: \(title)")
        }
        for description in [
            "Impulsamos grupos de mujeres organizadas para consolidar emprendimientos productivos.",
            "Fomentamos estrategias de manejo sostenible de los recursos naturales.",
            "Fortalecemos iniciativas de protección civil y promovemos opciones de movilidad.",
            "Fortalecemos capacidades a través de los conocimientos de nuestros voluntarios."
        ] {
            XCTAssertTrue(app.staticTexts[description].exists, "Missing INFO route description: \(description)")
        }

        let close = app.buttons["info.close"]
        let more = app.buttons["info.externalLink"]
        XCTAssertTrue(close.waitForExistence(timeout: 2))
        XCTAssertTrue(close.isHittable)
        XCTAssertTrue(more.waitForExistence(timeout: 2))
        let scrollView = app.scrollViews.firstMatch
        for _ in 0..<3 where !more.isHittable {
            scrollView.swipeUp()
        }
        XCTAssertTrue(more.isHittable)
        XCTAssertEqual(more.label, "CONOCE MÁS")
        more.tap()
        XCTAssertTrue(
            app.staticTexts["No hay un navegador disponible para abrir el sitio de Fundación ADO."].waitForExistence(timeout: 2)
        )
        XCTAssertTrue(close.isHittable)
    }

    private func assertPopupUsesAndroidViewportScale(
        _ popupSurface: XCUIElement,
        in app: XCUIApplication,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        let viewport = app.windows.firstMatch.frame
        let visibleSurfaceFrame = popupSurface.frame
        XCTAssertEqual(
            visibleSurfaceFrame.width / viewport.width,
            0.825,
            accuracy: 0.02,
            "Popup surface width ratio against window frame: surface=\(visibleSurfaceFrame), viewport=\(viewport)",
            file: file,
            line: line
        )
        XCTAssertEqual(
            visibleSurfaceFrame.height / viewport.height,
            0.825,
            accuracy: 0.02,
            "Popup surface height ratio against window frame: surface=\(visibleSurfaceFrame), viewport=\(viewport)",
            file: file,
            line: line
        )
    }

    private func assertPopupEventuallyDismisses(
        _ popup: XCUIElement,
        message: String = "The popup should close after the dismissal transition.",
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "exists == false"),
            object: popup
        )
        XCTAssertEqual(XCTWaiter.wait(for: [expectation], timeout: 2), .completed, message, file: file, line: line)
    }

    private func assertProductionGodotOrientation(
        initialDeviceOrientation: UIDeviceOrientation,
        halfTurnDeviceOrientation: UIDeviceOrientation
    ) {
        XCUIDevice.shared.orientation = initialDeviceOrientation

        let app = XCUIApplication()
        defer {
            XCUIDevice.shared.orientation = .landscapeLeft
            app.terminate()
        }
        app.launchArguments = ["--capture-interface-orientation"]
        app.launch()

        let interfaceOrientation = orientationProbe("ios.orientation.interface", in: app)
        let rootPolicy = orientationProbe("ios.orientation.rootPolicy", in: app)
        XCTAssertTrue(interfaceOrientation.waitForExistence(timeout: 10))
        XCTAssertTrue(rootPolicy.waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Individual"].waitForExistence(timeout: 20))

        let initialDeviceLabel = deviceOrientationName(initialDeviceOrientation)
        let halfTurnDeviceLabel = deviceOrientationName(halfTurnDeviceOrientation)
        let initialInterfaceLabel = interfaceOrientationName(for: initialDeviceOrientation)
        let halfTurnInterfaceLabel = interfaceOrientationName(for: halfTurnDeviceOrientation)

        waitForLabel(rootPolicy, containing: "auto=true left=true right=true", timeout: 10)
        waitForLabel(rootPolicy, containing: "device=\(initialDeviceLabel)", timeout: 10)
        waitForLabel(interfaceOrientation, toEqual: initialInterfaceLabel, timeout: 10)

        // Check that the native app shell follows a 180-degree turn before Godot is mounted.
        XCUIDevice.shared.orientation = halfTurnDeviceOrientation
        waitForLabel(rootPolicy, containing: "device=\(halfTurnDeviceLabel)", timeout: 10)
        waitForLabel(interfaceOrientation, toEqual: halfTurnInterfaceLabel, timeout: 15)

        XCUIDevice.shared.orientation = initialDeviceOrientation
        waitForLabel(rootPolicy, containing: "device=\(initialDeviceLabel)", timeout: 10)
        waitForLabel(interfaceOrientation, toEqual: initialInterfaceLabel, timeout: 15)
        let orientationBeforeGodot = interfaceOrientation.label

        app.buttons["Multijugador"].tap()
        let next = app.buttons["multiplayer.setup.next"]
        XCTAssertTrue(next.waitForExistence(timeout: 10))
        next.tap()
        let memorama = app.buttons["minigame.option.memorama"]
        let carrera = app.buttons["minigame.option.carrera-reacciones"]
        XCTAssertTrue(memorama.waitForExistence(timeout: 10))
        XCTAssertTrue(carrera.waitForExistence(timeout: 10))
        memorama.tap()
        carrera.tap()

        let play = app.buttons["minigame.play"]
        XCTAssertTrue(play.waitForExistence(timeout: 10))
        XCTAssertTrue(play.isEnabled)
        play.tap()

        let godotCup = app.descendants(matching: .any)
            .matching(identifier: "gameplay.godot.cup")
            .firstMatch
        XCTAssertTrue(godotCup.waitForExistence(timeout: 20), "The production route must mount embedded Godot.")
        waitForLabel(rootPolicy, containing: "mounted=true", timeout: 10)
        let runtimeState = app.staticTexts["gameplay.godot.runtime-state"]
        XCTAssertTrue(runtimeState.waitForExistence(timeout: 5))
        waitForLabel(runtimeState, toEqual: "ready", timeout: 35)
        let screenshot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        screenshot.name = "Godot gameplay after readiness"
        screenshot.lifetime = .keepAlways
        add(screenshot)
        let playDismissed = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "exists == false"),
            object: play
        )
        XCTAssertEqual(XCTWaiter.wait(for: [playDismissed], timeout: 20), .completed)

        let godotStatus = app.staticTexts["gameplay.godot.status"]
        if godotStatus.waitForExistence(timeout: 5) {
            let ready = XCTNSPredicateExpectation(
                predicate: NSPredicate(format: "exists == false"),
                object: godotStatus
            )
            XCTAssertEqual(XCTWaiter.wait(for: [ready], timeout: 40), .completed)
        }
        XCTAssertFalse(app.staticTexts["No se pudo iniciar Godot."].exists)
        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 5))

        waitForLabel(rootPolicy, containing: "auto=true left=true right=true", timeout: 10)
        XCTAssertEqual(
            interfaceOrientation.label,
            orientationBeforeGodot,
            "Mounting Godot must keep the same landscape direction while the device stays still."
        )

        XCUIDevice.shared.orientation = halfTurnDeviceOrientation
        waitForLabel(rootPolicy, containing: "device=\(halfTurnDeviceLabel)", timeout: 10)
        waitForLabel(interfaceOrientation, toEqual: halfTurnInterfaceLabel, timeout: 15)

        XCUIDevice.shared.orientation = .portrait
        waitForLabel(rootPolicy, containing: "device=portrait", timeout: 10)
        waitForLabel(interfaceOrientation, toEqual: halfTurnInterfaceLabel, timeout: 15)
    }

    private func orientationProbe(_ identifier: String, in app: XCUIApplication) -> XCUIElement {
        app.descendants(matching: .any)
            .matching(identifier: identifier)
            .firstMatch
    }

    private func deviceOrientationName(_ orientation: UIDeviceOrientation) -> String {
        switch orientation {
        case .landscapeLeft: return "landscapeLeft"
        case .landscapeRight: return "landscapeRight"
        case .portrait: return "portrait"
        case .portraitUpsideDown: return "portraitUpsideDown"
        case .faceUp: return "faceUp"
        case .faceDown: return "faceDown"
        case .unknown: return "unknown"
        @unknown default: return "unknown"
        }
    }

    private func interfaceOrientationName(for deviceOrientation: UIDeviceOrientation) -> String {
        switch deviceOrientation {
        case .landscapeLeft: return "landscapeRight"
        case .landscapeRight: return "landscapeLeft"
        default: return "unknown"
        }
    }

    private func waitForLabel(
        _ element: XCUIElement,
        toEqual expected: String,
        timeout: TimeInterval
    ) {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "label == %@", expected),
            object: element
        )
        XCTAssertEqual(
            XCTWaiter.wait(for: [expectation], timeout: timeout),
            .completed,
            "Expected orientation \(expected); observed \(element.label)."
        )
    }

    private func waitForLabel(
        _ element: XCUIElement,
        containing value: String,
        timeout: TimeInterval
    ) {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "label CONTAINS %@", value),
            object: element
        )
        XCTAssertEqual(
            XCTWaiter.wait(for: [expectation], timeout: timeout),
            .completed,
            "Expected orientation diagnostics containing \(value); observed \(element.label)."
        )
    }
}
