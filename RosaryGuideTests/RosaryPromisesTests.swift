import XCTest
@testable import RosaryGuide

final class RosaryPromisesTests: XCTestCase {
    func testFifteenPromisesAreTheTraditionalText() {
        XCTAssertEqual(RosaryPromises.items.count, 15)
        XCTAssertEqual(
            RosaryPromises.items.first,
            "Whoever shall faithfully serve me by the recitation of the Rosary, shall receive signal graces."
        )
        XCTAssertEqual(
            RosaryPromises.items.last,
            "Devotion of my Rosary is a great sign of predestination."
        )
        XCTAssertEqual(RosaryPromises.title, "The Fifteen Promises of the Rosary")
    }

    func testProvenanceIsSoberAndCitesTheCatechism() {
        let note = RosaryPromises.provenance
        XCTAssertTrue(note.contains("traditionally attributed"), note)
        XCTAssertTrue(note.contains("St Dominic"), note)
        XCTAssertTrue(note.contains("Blessed Alan de la Roche"), note)
        XCTAssertTrue(note.contains("private revelation"), note)
        XCTAssertTrue(note.contains("Catechism of the Catholic Church, 67"), note)
        XCTAssertTrue(note.contains("free to accept them or not"), note)
    }

    func testLearnSearchFindsThePromises() {
        XCTAssertTrue(RosaryPromises.matchesSearch("promises"))
        XCTAssertTrue(RosaryPromises.matchesSearch("Dominic"))
        XCTAssertTrue(RosaryPromises.matchesSearch("Alan"))
        XCTAssertFalse(RosaryPromises.matchesSearch(""))
        XCTAssertFalse(RosaryPromises.matchesSearch("xyzzy"))
    }
}
