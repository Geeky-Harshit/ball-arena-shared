import XCTest

/// UI tests launch the built app and drive it the way a user does, by accessibility identifier.
/// They cover acceptance criteria marked (ui): put the criterion's ID in the activity name.
final class HomeUITests: XCTestCase {
    override func setUp() {
        continueAfterFailure = false
    }

    @MainActor
    func testHomeShowsPresetsHudAndRunControls() {
        XCTContext.runActivity(named: "AC-home-2: Home shows the five presets, the HUD labels, Start, Pause, Resume, and Reset") { _ in
            let app = XCUIApplication()
            app.launch()

            XCTAssertTrue(app.buttons["home.start"].waitForExistence(timeout: 5))
            XCTAssertTrue(app.buttons["home.pause"].exists)
            XCTAssertTrue(app.buttons["home.resume"].exists)
            XCTAssertTrue(app.buttons["home.reset"].exists)

            let presets = app.buttons.matching(identifier: "home.benchmark")
            XCTAssertTrue(presets.element(boundBy: 0).waitForExistence(timeout: 5))
            XCTAssertEqual(presets.count, 5)

            let hud = app.descendants(matching: .any)["home.hud"]
            reveal(hud, in: app)
            XCTAssertTrue(hud.waitForExistence(timeout: 5))
            assertMetric("home.metrics.activeBalls", in: app)
            assertMetric("home.metrics.totalCreated", in: app)
            assertMetric("home.metrics.wallCollisions", in: app)
            assertMetric("home.metrics.fps", in: app)
            assertMetric("home.metrics.maxFps", in: app)
            assertMetric("home.metrics.minFps", in: app)
            assertMetric("home.metrics.memory", in: app)
            assertMetric("home.metrics.elapsed", in: app)
            assertMetric("home.metrics.benchmark", in: app)
        }
    }

    @MainActor
    func testSettingsEntryOpensSettings() {
        XCTContext.runActivity(named: "AC-home-3: Home has an entry point that opens Settings") { _ in
            let app = XCUIApplication()
            app.launch()

            app.buttons["home.openSettings"].tap()
            XCTAssertTrue(app.descendants(matching: .any)["settings.appearance"].waitForExistence(timeout: 5))

            // Back returns to Home.
            app.navigationBars.buttons.element(boundBy: 0).tap()
            XCTAssertTrue(app.buttons["home.openSettings"].waitForExistence(timeout: 5))
        }
    }

    @MainActor
    private func reveal(_ element: XCUIElement, in app: XCUIApplication) {
        if element.waitForExistence(timeout: 1) { return }
        for _ in 0..<4 {
            app.swipeUp()
            if element.exists { return }
        }
    }

    @MainActor
    private func assertMetric(_ id: String, in app: XCUIApplication) {
        let metric = app.descendants(matching: .any)[id]
        reveal(metric, in: app)
        XCTAssertTrue(metric.waitForExistence(timeout: 5))
    }
}
