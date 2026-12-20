import XCTest

/// Launches the app on a simulator, dismisses the first-launch permission
/// prompts, and captures store screenshots into the runner's Documents dir.
final class TandemUITests: XCTestCase {

    private func outDir() -> URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    }

    private func save(_ app: XCUIApplication, _ name: String) {
        let url = outDir().appendingPathComponent("\(name).png")
        try? app.screenshot().pngRepresentation.write(to: url)
    }

    private func dismissHealthSheet(_ app: XCUIApplication) {
        // The Health Access sheet is rendered by a system process — probe the
        // app's sheets, the app itself, and springboard for its buttons.
        let parents: [(String, XCUIElement)] = [
            ("app.sheets", app.sheets.firstMatch),
            ("app.otherElements", app.otherElements.firstMatch),
            ("springboard", XCUIApplication(bundleIdentifier: "com.apple.springboard")),
            ("health", XCUIApplication(bundleIdentifier: "com.apple.Health")),
        ]
        for (name, parent) in parents {
            let b = parent.buttons["Don't Allow"]
            if b.exists {
                NSLog("[UITest] dismissing Health sheet via %@", name)
                b.tap()
                return
            }
        }
        NSLog("[UITest] no Don't Allow found; app.sheets.count=%d", app.sheets.count)
    }

    func testMainScreenShowsCardsAndCapturesShots() throws {
        let app = XCUIApplication()
        app.launchArguments = ["-uiTestsSkipAuth"]
        app.launch()

        // System alerts (camera, contacts, media library) — tap Don't Allow.
        addUIInterruptionMonitor(withDescription: "Alerts") { el in
            let b = el.buttons["Don't Allow"]
            if b.exists { b.tap(); return true }
            return false
        }
        for _ in 0..<4 { app.tap(); RunLoop.current.run(until: Date().addingTimeInterval(0.6)) }

        RunLoop.current.run(until: Date().addingTimeInterval(1.5))
        dismissHealthSheet(app)
        RunLoop.current.run(until: Date().addingTimeInterval(1.5))
        dismissHealthSheet(app)

        // Core UI assertions — status + health + activity cards.
        XCTAssertTrue(app.staticTexts["Tandem"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.staticTexts["Health sync"].exists)
        XCTAssertTrue(app.staticTexts["Activity"].exists)
        RunLoop.current.run(until: Date().addingTimeInterval(0.5))
        save(app, "shot-main")

        // Scrolled view showing the activity log card.
        app.swipeUp()
        RunLoop.current.run(until: Date().addingTimeInterval(1))
        save(app, "shot-activity")
    }
}
