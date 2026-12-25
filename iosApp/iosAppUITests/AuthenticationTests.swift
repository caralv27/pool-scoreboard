import XCTest

final class AuthenticationTests: XCTestCase {
    private func tapWhenSettled(_ element: XCUIElement) {
        XCTAssertTrue(element.waitForExistence(timeout: 10))
        var lastFrame = CGRect.null
        var stableSince = Date()
        let stable = NSPredicate { _, _ in
            guard element.exists, element.isHittable else { return false }
            let frame = element.frame
            if frame != lastFrame {
                lastFrame = frame
                stableSince = Date()
                return false
            }
            return Date().timeIntervalSince(stableSince) >= 0.5
        }
        XCTAssertEqual(XCTWaiter.wait(for: [XCTNSPredicateExpectation(predicate: stable, object: nil)], timeout: 10), .completed)
        element.tap()
    }

    func testLoginPersistsInKeychainAndLogoutClearsIt() throws {
        try XCTSkipUnless(ProcessInfo.processInfo.environment["RUN_LIVE_AUTH_TESTS"] == "1",
                          "Requires the isolated live API fixture at 127.0.0.1:18763.")
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        if app.staticTexts["Welcome, Native Test"].waitForExistence(timeout: 5) {
            tapWhenSettled(app.buttons["Settings"])
            tapWhenSettled(app.buttons["Sign out"])
        }
        XCTAssertTrue(app.staticTexts["Welcome back"].waitForExistence(timeout: 20))
        let email = app.textFields["Email"]
        XCTAssertTrue(email.waitForExistence(timeout: 10))
        email.tap()
        email.typeText("native@example.com")
        let password = app.secureTextFields["Password"]
        password.tap()
        password.typeText("Native-Password12!")
        app.buttons["Sign in"].tap()
        XCTAssertTrue(app.staticTexts["Welcome, Native Test"].waitForExistence(timeout: 20))

        app.terminate()
        app.launch()
        XCTAssertTrue(app.staticTexts["Welcome, Native Test"].waitForExistence(timeout: 20),
                      "A new process must restore and validate the Keychain token.")

        tapWhenSettled(app.buttons["Settings"])
        tapWhenSettled(app.buttons["Sign out"])
        XCTAssertTrue(app.staticTexts["Welcome back"].waitForExistence(timeout: 20))
        app.terminate()
        app.launch()
        XCTAssertTrue(app.staticTexts["Welcome back"].waitForExistence(timeout: 20))
    }
}
