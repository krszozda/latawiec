import XCTest

// The fixture: `uv run uvicorn examples.tabs:app --host 0.0.0.0 --port 8001`
// from sdk-python/ on the host. On iOS 26.5 the simulator ships photos of
// its own, so the whole pick → upload → preview loop is drivable with
// nothing added to the library.
final class ImagePickerUITests: XCTestCase {
    func testPickingAPhotoUploadsAndPreviews() {
        let app = XCUIApplication()
        app.launchEnvironment["LATAWIEC_SERVER_URL"] = "http://127.0.0.1:8001"
        app.launch()
        XCTAssertTrue(app.staticTexts["Home tab"].waitForExistence(timeout: 15))
        XCUIDevice.shared.system.open(URL(string: "latawiec://photo")!)
        XCTAssertTrue(app.staticTexts["Pick a photo"].waitForExistence(timeout: 15))

        app.staticTexts["Choose a photo"].tap()
        // PHPicker renders out of process. PXGGridLayout-Info is Photos' own
        // identifier for a grid cell: private and undocumented, so an iOS
        // bump can rename it and this test would then fail as "no element
        // matched" with nothing naming Photos — read it that way. Matching
        // it is the fix for this test's own bug: a "private access" banner
        // sits above the grid, its icon is the scroll view's first image,
        // and that is what the old query took, so the tap selected nothing,
        // the picker never returned, and the shell was never asked to
        // upload — which made correct shell code look broken.
        let photo = app.images.matching(identifier: "PXGGridLayout-Info").firstMatch
        // A guard rather than a measurement: one run matched no cell inside
        // 15 seconds, and whether the picker was still loading or had
        // nothing to match was never established.
        XCTAssertTrue(photo.waitForExistence(timeout: 45))
        // Measured: these cells are never hittable, so tap() waits them out.
        // The cell is on screen regardless, so tap where it is.
        photo.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()

        // The upload handler echoes a URL carrying the byte count; the
        // screen shows it once the shell sets the variable.
        let echoed = app.staticTexts.matching(
            NSPredicate(format: "label CONTAINS 'bytes='")
        ).firstMatch
        XCTAssertTrue(echoed.waitForExistence(timeout: 20))
    }
}
