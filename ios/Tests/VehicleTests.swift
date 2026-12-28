import Foundation
import XCTest
@testable import SpurfalkeKit

final class VehicleTests: XCTestCase {
    func testTank() {
        XCTAssertNil(Tank(capacity: 50, rate: nil, distance: 300))
        XCTAssertNil(Tank(capacity: 0, rate: 6, distance: 100))
        XCTAssertEqual(Tank(capacity: 50, rate: 5, distance: 300)?.percent, 70)
        XCTAssertEqual(Tank(capacity: 50, rate: 6, distance: 1400)?.litres, 0)
        XCTAssertEqual(Tank.number("5,3"), 5.3)
    }
    func testCatalog() throws {
        let root = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
        let models = try JSONDecoder().decode([VehicleModel].self,
            from: Data(contentsOf: root.appendingPathComponent("vehicles/catalog.json")))
        XCTAssertEqual(models.first { $0.id == "golf7-variant" }?.litres, 50)
        XCTAssertEqual(Set(models.map(\.id)).count, models.count)
        XCTAssertTrue(models.allSatisfy { $0.source.scheme == "https" && $0.litres > 0 })
    }
    func testSuggestions() {
        XCTAssertEqual(VehicleModel.suggestion(for: "WVWZZZAUZFA600001"), "golf7-variant")
        XCTAssertEqual(VehicleModel.suggestion(for: "WVWZZZAUZFA100001"), "golf7")
        XCTAssertNil(VehicleModel.suggestion(for: "WVWZZZ"))
    }
}
