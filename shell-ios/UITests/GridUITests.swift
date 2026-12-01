import XCTest

// The fixture: `uv run uvicorn examples.tabs:app --host 0.0.0.0 --port 8001`
// from sdk-python/ on the host.
final class GridUITests: XCTestCase {
    /// A grid cell that asks to fill its column has to say how the column
    /// divides the row, or the column is laid out zero wide: the tile is
    /// drawn nowhere while its row still takes the height, which reads as a
    /// screen that rendered half of itself.
    func testTilesThatFillTheirColumnShareTheRow() {
        let app = XCUIApplication()
        app.launchEnvironment["LATAWIEC_SERVER_URL"] = "http://127.0.0.1:8001"
        app.launch()
        XCTAssertTrue(app.staticTexts["Home tab"].waitForExistence(timeout: 15))
        XCUIDevice.shared.system.open(URL(string: "latawiec://tiles")!)

        // The heading says the screen arrived, so a tile missing below it is
        // the grid's doing and not a deep link that went nowhere.
        XCTAssertTrue(
            app.staticTexts["Tiles"].waitForExistence(timeout: 15),
            "the tiles screen never arrived"
        )
        let north = app.staticTexts["north"]
        let south = app.staticTexts["south"]
        XCTAssertTrue(north.waitForExistence(timeout: 5), "the first tile was drawn nowhere")
        XCTAssertTrue(south.waitForExistence(timeout: 5), "the second tile was drawn nowhere")

        XCTAssertEqual(
            north.frame.minY, south.frame.minY, accuracy: 1,
            "the two tiles did not land in one row"
        )
        let width = app.windows.firstMatch.frame.width
        XCTAssertGreaterThan(
            south.frame.minX - north.frame.minX, width * 0.4,
            "the second tile did not start a column of its own"
        )
    }
}
