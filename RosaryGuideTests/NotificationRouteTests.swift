import XCTest
@testable import RosaryGuide

final class NotificationRouteTests: XCTestCase {
    private var calendar: Calendar {
        LiturgicalCalendar.gregorian
    }

    private func date(_ year: Int, _ month: Int, _ day: Int) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day))!
    }

    func testFeastUserInfoPutsPrimaryIdAndDate() {
        let allSaints = FeastCatalog.feast(id: "all-saints")!
        let day = date(2026, 11, 1)
        let info = NotificationService.feastUserInfo(feasts: [allSaints], day: day, calendar: calendar)

        XCTAssertEqual(info[NotificationService.UserInfoKey.type] as? String, NotificationService.PayloadType.feast)
        XCTAssertEqual(info[NotificationService.UserInfoKey.feastId] as? String, "all-saints")
        XCTAssertEqual(info[NotificationService.UserInfoKey.feastDate] as? String, "2026-11-01")
        XCTAssertEqual(info[NotificationService.UserInfoKey.feastIds] as? [String], ["all-saints"])

        guard case let .feast(id, parsedDay) = NotificationRoute.from(userInfo: info, calendar: calendar) else {
            return XCTFail("expected a feast route")
        }
        XCTAssertEqual(id, "all-saints")
        XCTAssertEqual(parsedDay.map { calendar.startOfDay(for: $0) }, calendar.startOfDay(for: day))
    }

    func testFeastUserInfoPrefersHighestRankWhenSeveralShareADay() {
        let rosary = FeastCatalog.feast(id: "rosary")!
        let peterPaul = FeastCatalog.feast(id: "peter-paul")!
        let info = NotificationService.feastUserInfo(feasts: [rosary, peterPaul], day: date(2026, 6, 29), calendar: calendar)
        XCTAssertEqual(info[NotificationService.UserInfoKey.feastId] as? String, "peter-paul")
        XCTAssertEqual(info[NotificationService.UserInfoKey.feastIds] as? [String], ["peter-paul", "rosary"])
    }

    func testRouteIsNilWhenFeastIdIsMissing() {
        let info: [AnyHashable: Any] = [
            NotificationService.UserInfoKey.type: NotificationService.PayloadType.feast,
            NotificationService.UserInfoKey.feastDate: "2026-11-01"
        ]
        XCTAssertNil(NotificationRoute.from(userInfo: info, calendar: calendar))
        XCTAssertNil(NotificationRoute.from(userInfo: [:], calendar: calendar))
    }

    func testRouteResolvesDatedFeastFromPayloadDate() {
        let christmas = FeastCatalog.feast(id: "christmas")!
        let day = date(2026, 12, 25)
        let info = NotificationService.feastUserInfo(feasts: [christmas], day: day, calendar: calendar)
        let route = NotificationRoute.from(userInfo: info, calendar: calendar)
        let item = route?.datedFeast(from: date(2026, 1, 2), calendar: calendar)
        XCTAssertEqual(item?.feast.id, "christmas")
        XCTAssertEqual(item.map { calendar.startOfDay(for: $0.date) }, calendar.startOfDay(for: day))
    }

    func testRouteWithoutDateUsesNextUpcomingOccurrence() {
        let from = date(2026, 6, 1)
        let route = NotificationRoute.from(
            userInfo: [NotificationService.UserInfoKey.feastId: "assumption"],
            calendar: calendar
        )
        let item = route?.datedFeast(from: from, calendar: calendar)
        XCTAssertEqual(item?.feast.id, "assumption")
        XCTAssertEqual(calendar.component(.month, from: item!.date), 8)
        XCTAssertEqual(calendar.component(.day, from: item!.date), 15)
        XCTAssertGreaterThanOrEqual(item!.date, calendar.startOfDay(for: from))
    }
}

final class QuoteNotificationTests: XCTestCase {
    private var calendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Australia/Perth")!
        cal.locale = Locale(identifier: "en_AU")
        return cal
    }

    private var defaults: UserDefaults!

    override func setUp() {
        super.setUp()
        defaults = UserDefaults(suiteName: "QuoteNotificationTests.\(UUID().uuidString)")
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

    private func date(_ year: Int, _ month: Int, _ day: Int, hour: Int = 12, minute: Int = 0) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day, hour: hour, minute: minute))!
    }

    func testDefaultQuoteTimeIs7pmOnSundaysAndQuotesStartOn() {
        XCTAssertEqual(NotificationService.defaultQuoteMinutes, 19 * 60)
        let store = SettingsStore(defaults: defaults)
        XCTAssertTrue(store.quoteAlertsEnabled)
        XCTAssertEqual(store.quoteAlertMinutes, 19 * 60)
        XCTAssertTrue(store.notificationPlan.quotesEnabled)
    }

    func testSavedQuoteToggleAndTimeAreNotOverwritten() {
        defaults.set(false, forKey: "settings.notifications.quoteAlerts")
        defaults.set(8 * 60, forKey: "settings.notifications.quoteAlertMinutes")
        let store = SettingsStore(defaults: defaults)
        XCTAssertFalse(store.quoteAlertsEnabled)
        XCTAssertEqual(store.quoteAlertMinutes, 8 * 60)
    }

    func testRotationDoesNotRepeatUntilPoolIsExhausted() {
        // Sunday 13 December 2026 is the first fire after the Monday this test uses elsewhere.
        let anchor = date(2026, 12, 13)
        XCTAssertEqual(calendar.component(.weekday, from: anchor), 1)
        let pool = QuoteCatalog.all
        XCTAssertGreaterThanOrEqual(pool.count, 2)
        let firstCycle = (0..<pool.count).map { offset -> String in
            let day = calendar.date(byAdding: .day, value: offset * 7, to: anchor)!
            return NotificationService.quote(on: day, anchor: anchor, calendar: calendar).id
        }
        XCTAssertEqual(Set(firstCycle).count, pool.count, "every quote should appear once before a repeat")
        let next = calendar.date(byAdding: .day, value: pool.count * 7, to: anchor)!
        XCTAssertEqual(
            NotificationService.quote(on: next, anchor: anchor, calendar: calendar).id,
            firstCycle[0],
            "the pool wraps after it is exhausted"
        )
    }

    func testAssignmentsAreStableAcrossReschedule() {
        // Monday 7 December 2026, noon: the next Sunday is the 13th.
        let now = date(2026, 12, 7, hour: 12)
        let first = NotificationService.quoteAssignments(
            minutes: NotificationService.defaultQuoteMinutes,
            now: now,
            limit: 14,
            defaults: defaults,
            calendar: calendar
        )
        let second = NotificationService.quoteAssignments(
            minutes: NotificationService.defaultQuoteMinutes,
            now: now,
            limit: 14,
            defaults: defaults,
            calendar: calendar
        )
        XCTAssertEqual(first.map(\.quote.id), second.map(\.quote.id))
        XCTAssertEqual(first.map(\.date), second.map(\.date))
        XCTAssertEqual(first.count, 14)
        XCTAssertEqual(calendar.component(.hour, from: first[0].date), 19)
        XCTAssertEqual(calendar.component(.day, from: first[0].date), 13)
        XCTAssertTrue(first.allSatisfy { calendar.component(.weekday, from: $0.date) == 1 })
        // One week between consecutive fires.
        let week = calendar.date(byAdding: .day, value: 7, to: first[0].date)!
        XCTAssertEqual(first[1].date, week)
    }

    func testQuoteBudgetLeavesRoomForReminderAndFeasts() {
        XCTAssertEqual(NotificationService.pendingLimit, 64)
        XCTAssertEqual(NotificationService.dailyWeekdayCount, 7)
        XCTAssertEqual(NotificationService.feastDayLimit, 30)
        XCTAssertEqual(NotificationService.quoteDayLimitWhenAllEnabled, 27)
        XCTAssertEqual(
            NotificationService.dailyWeekdayCount
                + NotificationService.feastDayLimit
                + NotificationService.quoteDayLimitWhenAllEnabled,
            NotificationService.pendingLimit
        )

        let now = date(2026, 12, 7, hour: 12)
        let assignments = NotificationService.quoteAssignments(
            minutes: NotificationService.defaultQuoteMinutes,
            now: now,
            limit: NotificationService.quoteDayLimitWhenAllEnabled,
            defaults: defaults,
            calendar: calendar
        )
        XCTAssertEqual(assignments.count, 27)
    }

    func testTodaysQuoteIsSkippedOnceTheTimeHasPassed() {
        // Sunday 13 December 2026, just after 7:00 pm: the next fire is Sunday the 20th.
        let now = date(2026, 12, 13, hour: 19, minute: 1)
        XCTAssertEqual(calendar.component(.weekday, from: now), 1)
        let fires = NotificationService.quoteFireDates(
            minutes: NotificationService.defaultQuoteMinutes,
            now: now,
            limit: 3,
            calendar: calendar
        )
        XCTAssertEqual(fires.count, 3)
        XCTAssertEqual(calendar.component(.day, from: fires[0]), 20)
        XCTAssertEqual(calendar.component(.hour, from: fires[0]), 19)
        XCTAssertTrue(fires.allSatisfy { calendar.component(.weekday, from: $0) == 1 })
    }

    func testThisSundayIsUsedWhenTheTimeHasNotPassed() {
        let now = date(2026, 12, 13, hour: 12)
        let fires = NotificationService.quoteFireDates(
            minutes: NotificationService.defaultQuoteMinutes,
            now: now,
            limit: 2,
            calendar: calendar
        )
        XCTAssertEqual(calendar.component(.day, from: fires[0]), 13)
        XCTAssertEqual(calendar.component(.day, from: fires[1]), 20)
    }
}

