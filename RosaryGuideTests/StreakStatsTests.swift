import XCTest
@testable import RosaryGuide

final class StreakStatsTests: XCTestCase {
    private var calendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Australia/Perth")!
        cal.locale = Locale(identifier: "en_AU")
        return cal
    }

    private func date(_ year: Int, _ month: Int, _ day: Int, hour: Int = 12) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day, hour: hour))!
    }

    private func keys(_ dates: [Date]) -> Set<String> {
        Set(dates.map { SyncedProgress.dayKey(for: $0, calendar: calendar) })
    }

    func testEmptyIsZero() {
        let stats = StreakStats.from(dayKeys: [], now: date(2026, 12, 7), calendar: calendar)
        XCTAssertEqual(stats, .empty)
    }

    func testMultipleRosariesOnOneDayCountOnce() {
        let monday = date(2026, 12, 7, hour: 8)
        let later = date(2026, 12, 7, hour: 21)
        let dayKeys: Set<String> = [
            SyncedProgress.dayKey(for: monday, calendar: calendar),
            SyncedProgress.dayKey(for: later, calendar: calendar),
        ]
        XCTAssertEqual(dayKeys.count, 1)
        let stats = StreakStats.from(dayKeys: dayKeys, now: later, calendar: calendar)
        XCTAssertEqual(stats.current, 1)
        XCTAssertEqual(stats.best, 1)
    }

    func testCurrentUsesTodayWhenTodayIsDone() {
        // Thu 3 – Mon 7 December 2026, today (Monday) is done.
        let days = (0..<5).map { calendar.date(byAdding: .day, value: $0, to: date(2026, 12, 3))! }
        let stats = StreakStats.from(dayKeys: keys(days), now: date(2026, 12, 7, hour: 21), calendar: calendar)
        XCTAssertEqual(stats.current, 5)
        XCTAssertEqual(stats.best, 5)
    }

    func testCurrentStaysAliveUntilMidnightWhenTodayIsNotDone() {
        // Thu 3 – Sun 6 done; Monday 7 not yet. Current is still 4.
        let days = (0..<4).map { calendar.date(byAdding: .day, value: $0, to: date(2026, 12, 3))! }
        let stats = StreakStats.from(dayKeys: keys(days), now: date(2026, 12, 7, hour: 21), calendar: calendar)
        XCTAssertEqual(stats.current, 4)
        XCTAssertEqual(stats.best, 4)
    }

    func testCurrentDropsAfterAMissedDay() {
        // Last rosary was Saturday 5; today is Monday 7. The run has ended.
        let stats = StreakStats.from(
            dayKeys: keys([date(2026, 12, 4), date(2026, 12, 5)]),
            now: date(2026, 12, 7, hour: 9),
            calendar: calendar
        )
        XCTAssertEqual(stats.current, 0)
        XCTAssertEqual(stats.best, 2)
    }

    func testBestIsTheLongestHistoricalRunAndNeverLessThanCurrent() {
        // A 3-day run in November, then a 2-day run ending yesterday.
        let older = (0..<3).map { calendar.date(byAdding: .day, value: $0, to: date(2026, 11, 2))! }
        let recent = [date(2026, 12, 5), date(2026, 12, 6)]
        let stats = StreakStats.from(dayKeys: keys(older + recent), now: date(2026, 12, 7, hour: 10), calendar: calendar)
        XCTAssertEqual(stats.current, 2)
        XCTAssertEqual(stats.best, 3)
    }

    func testBestEqualsCurrentWhenTheLiveRunIsTheLongest() {
        let days = (0..<6).map { calendar.date(byAdding: .day, value: $0, to: date(2026, 12, 1))! }
        let stats = StreakStats.from(dayKeys: keys(days), now: date(2026, 12, 7, hour: 8), calendar: calendar)
        // 1–6 done, today (7) not done: current 6, best 6.
        XCTAssertEqual(stats.current, 6)
        XCTAssertEqual(stats.best, 6)
        XCTAssertGreaterThanOrEqual(stats.best, stats.current)
    }

    func testTimeZoneTravelComparesDayKeysNotElapsedHours() {
        var perth = Calendar(identifier: .gregorian)
        perth.timeZone = TimeZone(identifier: "Australia/Perth")!
        var la = Calendar(identifier: .gregorian)
        la.timeZone = TimeZone(identifier: "America/Los_Angeles")!

        // Completed in Perth on 7 Dec. The stored key stays "2026-12-07".
        let perthEvening = perth.date(from: DateComponents(year: 2026, month: 12, day: 7, hour: 21))!
        let key = SyncedProgress.dayKey(for: perthEvening, calendar: perth)
        XCTAssertEqual(key, "2026-12-07")

        // A few hours later it is still 6 Dec in Los Angeles. Today there is not "2026-12-07",
        // and yesterday is the 5th, so the current run is no longer live — we do not keep it
        // alive by measuring 24-hour elapsed time from the completion.
        let laMorning = la.date(from: DateComponents(year: 2026, month: 12, day: 6, hour: 10))!
        let stats = StreakStats.from(dayKeys: [key], now: laMorning, calendar: la)
        XCTAssertEqual(SyncedProgress.dayKey(for: laMorning, calendar: la), "2026-12-06")
        XCTAssertEqual(stats.current, 0)
        XCTAssertEqual(stats.best, 1)
    }

    func testDSTDoesNotBreakConsecutiveCalendarDays() {
        // US spring-forward, 2026: 8 March 02:00 → 03:00. 7 March and 8 March are still
        // consecutive calendar days, even though the interval is not 24 hours.
        var newYork = Calendar(identifier: .gregorian)
        newYork.timeZone = TimeZone(identifier: "America/New_York")!
        let seventh = newYork.date(from: DateComponents(year: 2026, month: 3, day: 7, hour: 12))!
        let eighth = newYork.date(from: DateComponents(year: 2026, month: 3, day: 8, hour: 12))!
        let keys: Set<String> = [
            SyncedProgress.dayKey(for: seventh, calendar: newYork),
            SyncedProgress.dayKey(for: eighth, calendar: newYork),
        ]
        let interval = eighth.timeIntervalSince(seventh)
        XCTAssertNotEqual(interval, 24 * 60 * 60)
        let stats = StreakStats.from(dayKeys: keys, now: eighth, calendar: newYork)
        XCTAssertEqual(stats.current, 2)
        XCTAssertEqual(stats.best, 2)
    }

    func testDayKeysUseTheLocalCalendarOfTheEvent() {
        // Midnight in Perth is still the evening of the 6th in UTC; the key is the local date.
        let midnight = date(2026, 12, 7, hour: 0)
        XCTAssertEqual(SyncedProgress.dayKey(for: midnight, calendar: calendar), "2026-12-07")
    }
}

final class AppOpenStreakStoreTests: XCTestCase {
    private var calendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Australia/Perth")!
        return cal
    }

    private var defaults: UserDefaults!

    override func setUp() {
        super.setUp()
        defaults = UserDefaults(suiteName: "AppOpenStreakStoreTests.\(UUID().uuidString)")
    }

    override func tearDown() {
        if let defaults {
            for key in defaults.dictionaryRepresentation().keys {
                defaults.removeObject(forKey: key)
            }
        }
        defaults = nil
        super.tearDown()
    }

    private func date(_ year: Int, _ month: Int, _ day: Int, hour: Int = 9) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day, hour: hour))!
    }

    @MainActor
    func testRecordsOncePerLocalDay() {
        let store = AppOpenStreakStore(defaults: defaults)
        let morning = date(2026, 12, 7, hour: 8)
        let evening = date(2026, 12, 7, hour: 21)
        store.recordOpen(now: morning, calendar: calendar)
        store.recordOpen(now: evening, calendar: calendar)
        XCTAssertEqual(store.dayKeys.count, 1)
        XCTAssertEqual(store.stats(now: evening, calendar: calendar).current, 1)
        XCTAssertEqual(store.stats(now: evening, calendar: calendar).best, 1)
    }

    @MainActor
    func testConsecutiveOpensBuildACurrentStreak() {
        let store = AppOpenStreakStore(defaults: defaults)
        for offset in 0..<5 {
            store.recordOpen(now: date(2026, 12, 3 + offset), calendar: calendar)
        }
        let stats = store.stats(now: date(2026, 12, 7, hour: 18), calendar: calendar)
        XCTAssertEqual(stats.current, 5)
        XCTAssertEqual(stats.best, 5)
    }

    @MainActor
    func testAMissedDayEndsCurrentButKeepsBest() {
        let store = AppOpenStreakStore(defaults: defaults)
        store.recordOpen(now: date(2026, 12, 3), calendar: calendar)
        store.recordOpen(now: date(2026, 12, 4), calendar: calendar)
        store.recordOpen(now: date(2026, 12, 5), calendar: calendar)
        // Skip the 6th; open again on the 7th.
        store.recordOpen(now: date(2026, 12, 7), calendar: calendar)
        let stats = store.stats(now: date(2026, 12, 7, hour: 10), calendar: calendar)
        XCTAssertEqual(stats.current, 1)
        XCTAssertEqual(stats.best, 3)
    }

    @MainActor
    func testClearRemovesStoredDays() {
        let store = AppOpenStreakStore(defaults: defaults)
        store.recordOpen(now: date(2026, 12, 7), calendar: calendar)
        store.clear()
        XCTAssertTrue(store.dayKeys.isEmpty)
        XCTAssertEqual(store.stats(now: date(2026, 12, 7), calendar: calendar), .empty)
        let reloaded = AppOpenStreakStore(defaults: defaults)
        XCTAssertTrue(reloaded.dayKeys.isEmpty)
    }

    @MainActor
    func testPersistedDaysReload() {
        let first = AppOpenStreakStore(defaults: defaults)
        first.recordOpen(now: date(2026, 12, 6), calendar: calendar)
        first.recordOpen(now: date(2026, 12, 7), calendar: calendar)
        let second = AppOpenStreakStore(defaults: defaults)
        XCTAssertEqual(second.dayKeys, first.dayKeys)
        XCTAssertEqual(second.stats(now: date(2026, 12, 7), calendar: calendar).current, 2)
    }
}

final class StreakStatsDisplayTests: XCTestCase {
    func testCompactLabelIsQuietWhenEmpty() {
        XCTAssertNil(StreakStats.empty.compactCurrentLabel)
        XCTAssertEqual(StreakStats(current: 1, best: 4).compactCurrentLabel, "1 day")
        XCTAssertEqual(StreakStats(current: 4, best: 12).compactCurrentLabel, "4 days")
    }

    func testDetailCopy() {
        XCTAssertEqual(StreakStats.empty.detailValueText, "None yet")
        XCTAssertEqual(
            StreakStats(current: 4, best: 12).detailValueText,
            "4 days now · 12 days best"
        )
        XCTAssertEqual(
            StreakStats(current: 1, best: 1).detailValueText,
            "1 day now · 1 day best"
        )
        XCTAssertEqual(
            StreakStats.empty.detailAccessibilityLabel(title: "Days with a Rosary"),
            "Days with a Rosary: none yet"
        )
        XCTAssertEqual(
            StreakStats(current: 4, best: 12).detailAccessibilityLabel(title: "Days with a Rosary"),
            "Days with a Rosary: 4 days now, 12 days best"
        )
    }

    func testSheetCopy() {
        XCTAssertEqual(StreakStats.weeksInARowLabel(0), "0 weeks in a row")
        XCTAssertEqual(StreakStats.weeksInARowLabel(1), "1 week in a row")
        XCTAssertEqual(StreakStats.weeksInARowLabel(4), "4 weeks in a row")
        XCTAssertEqual(StreakStats.daysPrayingThisYearLabel(0), "0 days praying this year")
        XCTAssertEqual(StreakStats.daysPrayingThisYearLabel(1), "1 day praying this year")
        XCTAssertEqual(StreakStats.daysPrayingThisYearLabel(22), "22 days praying this year")
        XCTAssertEqual(StreakStats.weeksInARowPhrase(1), "week in a row")
        XCTAssertEqual(StreakStats.weeksInARowPhrase(7), "weeks in a row")
        XCTAssertEqual(StreakStats.daysPrayedThisYearPhrase(1), "day prayed this year")
        XCTAssertEqual(StreakStats.daysPrayedThisYearPhrase(21), "days prayed this year")
        XCTAssertEqual(StreakStats.bestDaysLabel(1), "Best · 1 day")
        XCTAssertEqual(StreakStats.bestDaysLabel(4), "Best · 4 days")
        XCTAssertEqual(
            StreakStats(current: 4, best: 12).cardAccessibilityLabel(title: "Prayer streak"),
            "Prayer streak, 4, best 12"
        )
        XCTAssertEqual(
            StreakStats.empty.cardAccessibilityLabel(title: "App streak"),
            "App streak, 0, best 0"
        )
    }
}

final class StreakStatsYearCountTests: XCTestCase {
    private var calendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Australia/Perth")!
        cal.locale = Locale(identifier: "en_AU")
        return cal
    }

    private func date(_ year: Int, _ month: Int, _ day: Int, hour: Int = 12) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day, hour: hour))!
    }

    private func keys(_ dates: [Date]) -> Set<String> {
        Set(dates.map { SyncedProgress.dayKey(for: $0, calendar: calendar) })
    }

    private func count(_ dates: [Date], now: Date) -> Int {
        StreakStats.completedDaysThisYear(dayKeys: keys(dates), now: now, calendar: calendar)
    }

    func testEmptyIsZero() {
        XCTAssertEqual(count([], now: date(2026, 12, 7)), 0)
    }

    func testCountsDistinctDaysInTheCurrentYearOnly() {
        let days = [
            date(2025, 12, 31),
            date(2026, 1, 1),
            date(2026, 6, 15),
            date(2026, 12, 7),
        ]
        XCTAssertEqual(count(days, now: date(2026, 12, 7, hour: 21)), 3)
    }

    func testIncludesTodayAndExcludesFutureDays() {
        let days = [
            date(2026, 12, 6),
            date(2026, 12, 7),
            date(2026, 12, 8),
        ]
        XCTAssertEqual(count(days, now: date(2026, 12, 7, hour: 9)), 2)
    }

    func testYearBoundaryResetsOnNewYearsDay() {
        let days = [date(2025, 12, 31), date(2026, 1, 1)]
        XCTAssertEqual(count(days, now: date(2025, 12, 31, hour: 21)), 1)
        XCTAssertEqual(count(days, now: date(2026, 1, 1, hour: 1)), 1)
    }

    func testInvalidKeysAreIgnored() {
        let dayKeys: Set<String> = ["2026-12-07", "not-a-date", "2025-06-01"]
        XCTAssertEqual(
            StreakStats.completedDaysThisYear(dayKeys: dayKeys, now: date(2026, 12, 7), calendar: calendar),
            1
        )
    }
}

final class HomeStreakHeaderTests: XCTestCase {
    func testZeroHidesTheNumberAndSaysNoStreakYet() {
        XCTAssertFalse(StreakStats.showsHeaderCount(current: 0))
        XCTAssertEqual(StreakStats.headerCountText(current: 0), "0")
        XCTAssertEqual(StreakStats.headerAccessibilityLabel(current: 0, compactLabel: nil), "No streak yet")
    }

    func testOneAndUpShowTheNumberWithTheExistingLabel() {
        for n in [1, 2, 12] {
            XCTAssertTrue(StreakStats.showsHeaderCount(current: n))
            XCTAssertEqual(StreakStats.headerCountText(current: n), "\(n)")
            let stats = StreakStats(current: n, best: max(n, 3))
            XCTAssertEqual(StreakStats.headerAccessibilityLabel(current: n, compactLabel: stats.compactCurrentLabel),
                           "Prayer streak, \(stats.compactCurrentLabel ?? "")")
        }
    }
}
