import XCTest
@testable import RosaryGuide

private func XCTAssertEqual(
    _ expression1: @autoclosure () throws -> (Int, Int),
    _ expression2: @autoclosure () throws -> (Int, Int),
    _ message: @autoclosure () -> String = "",
    file: StaticString = #filePath,
    line: UInt = #line
) {
    do {
        let lhs = try expression1()
        let rhs = try expression2()
        XCTAssertEqual(lhs.0, rhs.0, message(), file: file, line: line)
        XCTAssertEqual(lhs.1, rhs.1, message(), file: file, line: line)
    } catch {
        XCTFail("Thrown error: \(error)", file: file, line: line)
    }
}

final class LiturgicalCalendarTests: XCTestCase {
    private let calendar = LiturgicalCalendar.gregorian

    func testEasterDates() {
        XCTAssertEqual(monthDay(LiturgicalCalendar.easter(year: 2024)), (3, 31))
        XCTAssertEqual(monthDay(LiturgicalCalendar.easter(year: 2025)), (4, 20))
        XCTAssertEqual(monthDay(LiturgicalCalendar.easter(year: 2026)), (4, 5))
        XCTAssertEqual(monthDay(LiturgicalCalendar.easter(year: 2027)), (3, 28))
        XCTAssertEqual(monthDay(LiturgicalCalendar.easter(year: 2028)), (4, 16))
    }

    func testAshWednesdayIsFortySixDaysBeforeEaster() {
        let easter = LiturgicalCalendar.easter(year: 2026)!
        let ash = LiturgicalCalendar.ashWednesday(year: 2026)!
        let days = calendar.dateComponents([.day], from: ash, to: easter).day
        XCTAssertEqual(days, 46)
        XCTAssertEqual(monthDay(ash), (2, 18))
    }

    func testAdvent2026StartsNovember29() {
        XCTAssertEqual(monthDay(LiturgicalCalendar.firstSundayOfAdvent(year: 2026)), (11, 29))
    }

    func testSeasonAroundEaster2026() {
        XCTAssertEqual(season(2026, 2, 17), .ordinary)
        XCTAssertEqual(season(2026, 2, 18), .lent)
        XCTAssertEqual(season(2026, 4, 2), .triduum)
        XCTAssertEqual(season(2026, 4, 5), .easter)
        XCTAssertEqual(season(2026, 5, 24), .easter)
        XCTAssertEqual(season(2026, 5, 25), .ordinary)
        XCTAssertEqual(season(2026, 12, 1), .advent)
        XCTAssertEqual(season(2026, 12, 25), .christmas)
        XCTAssertEqual(season(2027, 1, 6), .christmas)
    }

    func testEpiphanyIsSundayOnOrAfterJanuary2() {
        // US transferred Epiphany
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2026)), (1, 4))
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2027)), (1, 3))
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2028)), (1, 2))
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2029)), (1, 7))
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2030)), (1, 6))
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2034)), (1, 8))
        XCTAssertEqual(monthDay(LiturgicalCalendar.epiphany(year: 2035)), (1, 7))
    }

    func testBaptismOfTheLordFollowsAppEpiphanyRule() {
        // Sunday after Epiphany; Monday when Epiphany falls on Jan 7 or 8.
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2026)), (1, 11))
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2027)), (1, 10))
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2028)), (1, 9))
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2029)), (1, 8))  // Mon after Epiphany Jan 7
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2030)), (1, 13))
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2034)), (1, 9))  // Mon after Epiphany Jan 8
        XCTAssertEqual(monthDay(LiturgicalCalendar.baptismOfTheLord(year: 2035)), (1, 8))  // Mon after Epiphany Jan 7

        for year in 2026...2036 {
            let epiphany = LiturgicalCalendar.epiphany(year: year)!
            let baptism = LiturgicalCalendar.baptismOfTheLord(year: year)!
            XCTAssertGreaterThanOrEqual(
                baptism,
                epiphany,
                "Baptism must not precede Epiphany in \(year)"
            )
        }
    }

    func testImpededSolemnitiesMoveOffSundaysAndHolyWeek() {
        // 19 March 2023 was a Sunday of Lent: kept Monday 20 March.
        XCTAssertEqual(monthDay(LiturgicalCalendar.saintJoseph(year: 2023)), (3, 20))
        // 19 March 2035 is Monday of Holy Week: kept the Saturday before Palm Sunday.
        XCTAssertEqual(monthDay(LiturgicalCalendar.saintJoseph(year: 2035)), (3, 17))
        XCTAssertEqual(monthDay(LiturgicalCalendar.saintJoseph(year: 2026)), (3, 19))

        // 25 March 2012 was a Sunday of Lent, before Palm Sunday: kept 26 March.
        XCTAssertEqual(monthDay(LiturgicalCalendar.annunciation(year: 2012)), (3, 26))
        // Palm Sunday 2029 is 25 March: Monday of Holy Week is still impeded.
        XCTAssertEqual(monthDay(LiturgicalCalendar.annunciation(year: 2029)), (4, 9))
        XCTAssertEqual(monthDay(LiturgicalCalendar.annunciation(year: 2026)), (3, 25))

        // 8 December 2024 was the Second Sunday of Advent.
        XCTAssertEqual(monthDay(LiturgicalCalendar.immaculateConception(year: 2024)), (12, 9))
        XCTAssertEqual(monthDay(LiturgicalCalendar.immaculateConception(year: 2026)), (12, 8))
    }

    func testFeastLookupUsesTheGregorianYear() {
        var buddhist = Calendar(identifier: .buddhist)
        buddhist.timeZone = TimeZone.current
        let christmas = LiturgicalCalendar.date(year: 2026, month: 12, day: 25)!
        XCTAssertNotEqual(buddhist.component(.year, from: christmas), 2026)
        let onChristmas = FeastCatalog.feasts(on: christmas, calendar: buddhist)
        XCTAssertTrue(onChristmas.contains { $0.feast.id == "christmas" })
        let upcoming = FeastCatalog.upcoming(from: christmas, limit: 4, calendar: buddhist)
        XCTAssertEqual(upcoming.first?.feast.id, "christmas")
    }

    func testMotherOfTheChurchIsMondayAfterPentecost() {
        // Easter + 50.
        XCTAssertEqual(monthDay(motherOfTheChurch(year: 2026)), (5, 25))
        XCTAssertEqual(monthDay(motherOfTheChurch(year: 2027)), (5, 17))
        XCTAssertEqual(monthDay(motherOfTheChurch(year: 2028)), (6, 5))

        for year in 2026...2036 {
            let easter = LiturgicalCalendar.easter(year: year)!
            let mother = motherOfTheChurch(year: year)!
            let days = calendar.dateComponents([.day], from: easter, to: mother).day
            XCTAssertEqual(days, 50, "Mother of the Church should be Easter+50 in \(year)")
            XCTAssertEqual(calendar.component(.weekday, from: mother), 2, "Should be Monday in \(year)")
        }
    }

    private func motherOfTheChurch(year: Int) -> Date? {
        FeastCatalog.all.first(where: { $0.id == "mother-of-the-church" })?.dateProvider(year)
    }

    private func season(_ y: Int, _ m: Int, _ d: Int) -> LiturgicalSeason {
        LiturgicalCalendar.season(on: LiturgicalCalendar.date(year: y, month: m, day: d)!, calendar: calendar)
    }

    private func monthDay(_ date: Date?) -> (Int, Int) {
        guard let date else { return (0, 0) }
        return (
            calendar.component(.month, from: date),
            calendar.component(.day, from: date)
        )
    }

    func testGeneralRomanCalendarSolemnitiesArePresent() {
        let required: [(id: String, name: String)] = [
            ("easter", "Easter Sunday of the Resurrection of the Lord"),
            ("ascension", "The Ascension of the Lord"),
            ("pentecost", "Pentecost Sunday"),
            ("trinity", "The Most Holy Trinity"),
            ("corpus-christi", "The Most Holy Body and Blood of Christ"),
            ("sacred-heart", "The Most Sacred Heart of Jesus"),
            ("christ-the-king", "Our Lord Jesus Christ, King of the Universe"),
            ("mary-mother-of-god", "Mary, Mother of God"),
            ("epiphany", "Epiphany of the Lord"),
            ("joseph", "Saint Joseph, Spouse of the Blessed Virgin Mary"),
            ("annunciation", "The Annunciation of the Lord"),
            ("john-baptist", "The Nativity of Saint John the Baptist"),
            ("peter-paul", "Saints Peter and Paul"),
            ("assumption", "The Assumption of the Blessed Virgin Mary"),
            ("all-saints", "All Saints"),
            ("immaculate-conception", "The Immaculate Conception of the Blessed Virgin Mary"),
            ("christmas", "The Nativity of the Lord"),
        ]
        let ids = Set(FeastCatalog.all.map(\.id))
        for item in required {
            XCTAssertTrue(ids.contains(item.id), "missing solemnity \(item.id)")
            let feast = FeastCatalog.feast(id: item.id)
            XCTAssertEqual(feast?.rank, .solemnity, item.id)
            XCTAssertNotNil(FeastNarratives.narrative(for: item.id), "missing info page for \(item.id)")
            XCTAssertFalse(FeastScriptures.passages(for: item.id).isEmpty, "missing scripture for \(item.id)")
        }
    }

    func testUSAscensionAndEpiphanyTransfers() {
        // Easter 2026 is 5 April; US Ascension is the following Sunday (Easter + 42 = 17 May).
        let easter = LiturgicalCalendar.easter(year: 2026)!
        XCTAssertEqual(monthDay(easter), (4, 5))
        let ascension = FeastCatalog.feast(id: "ascension")?.dateProvider(2026)
        XCTAssertEqual(monthDay(ascension), (5, 17))
        XCTAssertEqual(LiturgicalCalendar.gregorian.component(.weekday, from: ascension!), 1)

        // US Epiphany: Sunday on or after 2 January. 2026-01-02 is a Friday, so 4 January.
        let epiphany = LiturgicalCalendar.epiphany(year: 2026)
        XCTAssertEqual(monthDay(epiphany), (1, 4))
    }

}


final class FeastAgendaTests: XCTestCase {
    private var calendar: Calendar {
        var value = Calendar(identifier: .gregorian)
        value.timeZone = TimeZone(secondsFromGMT: 0)!
        value.firstWeekday = 2
        return value
    }
    private func day(_ month: Int, _ day: Int, year: Int = 2026) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day))!
    }
    private func feast(_ date: Date, index: Int = 0) -> DatedFeast {
        DatedFeast(feast: FeastCatalog.all[index], date: date)
    }
    func testAgendaPartitionsDatesWithoutRepeatingFocus() {
        let anchor = day(10, 9)
        let dates = [anchor, day(10, 10), day(10, 15), day(11, 1), day(12, 1), day(1, 31, year: 2027), day(12, 31, year: 2027)]
        let input = dates.map { feast($0) } + [feast(day(1, 1, year: 2028))]
        let value = FeastAgenda(items: input, selectedDay: anchor, today: anchor, calendar: calendar)
        XCTAssertEqual(value.sections.map(\.title), ["Today", "This week", "This month", "Next month", "Later this year", "Next year"])
        let all = value.sections.flatMap(\.items)
        XCTAssertEqual(all.map(\.date), dates)
        XCTAssertEqual(Set(all.map(\.id)).count, all.count)
    }
    func testEmptyDayShowsAllFeastsOnNextDateOnlyOnce() {
        let anchor = day(10, 9)
        let next = day(10, 10)
        let value = FeastAgenda(items: [feast(next), feast(next, index: 1), feast(day(10, 15))],
                               selectedDay: anchor, today: anchor, calendar: calendar)
        XCTAssertEqual(value.sections.map(\.title), ["Next", "This month"])
        XCTAssertEqual(value.sections[0].items.count, 2)
        XCTAssertEqual(value.sections.flatMap(\.items).count, 3)
    }
    func testEmptyAgendaAndPastDates() {
        let anchor = day(10, 9)
        XCTAssertTrue(FeastAgenda(items: [], selectedDay: anchor, calendar: calendar).sections.isEmpty)
        XCTAssertTrue(FeastAgenda(items: [feast(day(10, 8))], selectedDay: anchor, calendar: calendar).sections.isEmpty)
    }
    func testSelectedFutureDayUsesItsDateAndYearBoundary() {
        let anchor = day(12, 31)
        let value = FeastAgenda(items: [feast(anchor), feast(day(1, 1, year: 2027)), feast(day(3, 31, year: 2027)),
                                      feast(day(4, 1, year: 2027))],
                               selectedDay: anchor, today: day(10, 9), calendar: calendar)
        XCTAssertEqual(value.sections.first?.title, "")
        XCTAssertEqual(value.sections.map(\.title), ["", "Next month", "Next year"])
        XCTAssertEqual(value.sections.flatMap(\.items).count, 4)
    }
}


extension FeastAgendaTests {
    func testDecemberNextMonthDoesNotRepeatInNextYear() {
        let anchor = day(12, 10)
        let value = FeastAgenda(items: [feast(day(12, 11)), feast(day(1, 15, year: 2027)), feast(day(2, 1, year: 2027))],
                               selectedDay: anchor, today: anchor, calendar: calendar)
        XCTAssertEqual(value.sections.map(\.title), ["Next", "Next month", "Next year"])
        XCTAssertEqual(value.sections[1].items.map(\.date), [day(1, 15, year: 2027)])
        XCTAssertEqual(value.sections[2].items.map(\.date), [day(2, 1, year: 2027)])
    }
}

final class LearnScreenTests: XCTestCase {
    func testLearnTabTitleAndIcon() {
        XCTAssertEqual(AppTab.pray.title, "Learn")
        XCTAssertEqual(AppTab.pray.iconAsset, "TabLearnOutline")
        XCTAssertEqual(AppTab.pray.selectedIconAsset, "TabLearnFilled")
        XCTAssertEqual(AppTab.allCases.map(\.title), ["Today", "Learn", "Feasts", "Profile"])
    }

    func testMeditatingOnTheMysteriesIsACommonQuestion() {
        XCTAssertTrue(LearnArticle.commonQuestions.contains(.meditate))
        XCTAssertEqual(LearnArticle.meditate.title, "How do I meditate on the mysteries?")
        XCTAssertEqual(LearnArticle.meditate.paragraphs.count, 3)
        for paragraph in LearnArticle.meditate.paragraphs {
            XCTAssertFalse(paragraph.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
        XCTAssertEqual(LearnArticle.commonQuestions.map(\.title).count, Set(LearnArticle.commonQuestions.map(\.title)).count)
    }

    func testWhatIsAndHowToPrayCommonQuestions() {
        XCTAssertEqual(LearnArticle.commonQuestions.first, .whatIsRosary)
        XCTAssertEqual(LearnArticle.commonQuestions[1], .howToPray)
        XCTAssertEqual(LearnArticle.whatIsRosary.title, "What is the Rosary?")
        XCTAssertEqual(LearnArticle.howToPray.title, "How do I pray the Rosary?")
        XCTAssertEqual(LearnArticle.whatIsRosary.paragraphs.count, 4)
        XCTAssertEqual(LearnArticle.howToPray.paragraphs.count, 6)
        let history = LearnArticle.whatIsRosary.paragraphs.joined(separator: " ").lowercased()
        for term in ["middle ages", "mysteries", "decades", "x10"] {
            XCTAssertTrue(history.contains(term), term)
        }
        let structure = LearnArticle.howToPray.paragraphs.joined(separator: " ").lowercased()
        for term in ["decade", "apostles", "hail mary", "mystery", "holy queen", "x1"] {
            XCTAssertTrue(structure.contains(term), term)
        }
        XCTAssertEqual(LearnArticle.commonQuestions.map(\.title).count, Set(LearnArticle.commonQuestions.map(\.title)).count)
    }
}

final class FeastSearchTests: XCTestCase {
    private let calendar = LiturgicalCalendar.gregorian

    func testSearchAliasesBelongToExistingFeasts() {
        let ids = Set(FeastCatalog.all.map(\.id))
        XCTAssertFalse(FeastCatalog.searchAliases.isEmpty)
        for id in FeastCatalog.searchAliases.keys {
            XCTAssertTrue(ids.contains(id), id)
        }
    }

    func testFamiliarNamesResolveToExistingFeasts() {
        let cases: [(String, String)] = [
            ("Candlemas", "presentation"),
            ("Theotokos", "mary-mother-of-god"),
            ("Holy Thursday", "holy-thursday"),
            ("Good Friday", "good-friday"),
            ("Corpus Christi", "corpus-christi"),
            ("Divine Mercy Sunday", "divine-mercy"),
            ("Divine Mercy", "divine-mercy"),
            ("Christ the King", "christ-the-king"),
            ("All Souls Day", "all-souls"),
            ("Mother of the Church", "mother-of-the-church"),
            ("Our Lady of Guadalupe", "guadalupe"),
            ("Assumptio", "assumption")
        ]
        for (query, id) in cases {
            let hits = FeastCatalog.all.filter { FeastCatalog.matchesSearch($0, query: query) }
            XCTAssertEqual(hits.map(\.id), [id], query)
        }
        XCTAssertFalse(FeastCatalog.matchesSearch(FeastCatalog.all[0], query: "   "))
        XCTAssertTrue(FeastCatalog.searchResults(matching: "  ", from: date(2026, 6, 1), calendar: calendar).isEmpty)
    }

    func testEveryFeastIsSearchableByNameAndOpensOnItsNextDate() {
        let from = date(2026, 1, 1)
        let ids = Set(FeastCatalog.all.map(\.id))
        for feast in FeastCatalog.all {
            XCTAssertTrue(FeastCatalog.matchesSearch(feast, query: feast.name.english), feast.id)
            XCTAssertTrue(FeastCatalog.matchesSearch(feast, query: feast.shortTitle), feast.id)
            XCTAssertFalse(feast.name.latin.isEmpty, feast.id)
            let hits = FeastCatalog.searchResults(matching: feast.name.english, from: from, calendar: calendar)
            XCTAssertEqual(Set(hits.map(\.feast.id)).count, hits.count, feast.id)
            let match = hits.first { $0.feast.id == feast.id }
            XCTAssertNotNil(match, feast.id)
            XCTAssertTrue(ids.contains(match?.feast.id ?? ""), feast.id)
            XCTAssertGreaterThanOrEqual(match?.date ?? .distantPast, from)
        }
    }

    func testAssumptionSearchUsesTheNextCelebration() throws {
        let before = FeastCatalog.searchResults(matching: "Assumption", from: date(2026, 6, 1), calendar: calendar)
        XCTAssertEqual(before.map(\.feast.id), ["assumption"])
        let beforeDate = try XCTUnwrap(before.first?.date)
        XCTAssertEqual(monthDay(beforeDate), (8, 15))
        XCTAssertEqual(calendar.component(.year, from: beforeDate), 2026)

        let after = FeastCatalog.searchResults(matching: "Assumption", from: date(2026, 8, 16), calendar: calendar)
        XCTAssertEqual(after.map(\.feast.id), ["assumption"])
        let afterDate = try XCTUnwrap(after.first?.date)
        XCTAssertEqual(monthDay(afterDate), (8, 15))
        XCTAssertEqual(calendar.component(.year, from: afterDate), 2027)
    }

    func testMotherOfTheChurchSearchKeepsSharedAssumptionArt() throws {
        let hits = FeastCatalog.searchResults(matching: "Mother of the Church", from: date(2026, 1, 1), calendar: calendar)
        let feast = try XCTUnwrap(hits.first?.feast)
        XCTAssertEqual(feast.id, "mother-of-the-church")
        let mother = ArtCatalog.feastHeroPath(feastId: feast.id, scheme: .light)
        let assumption = ArtCatalog.feastHeroPath(feastId: "assumption", scheme: .light)
        XCTAssertEqual(mother?.directory, assumption?.directory)
        XCTAssertEqual(mother?.name, "feast-assumption")
        XCTAssertEqual(mother?.name, assumption?.name)
        let motherDark = ArtCatalog.feastHeroPath(feastId: "mother-of-the-church", scheme: .dark)
        let assumptionDark = ArtCatalog.feastHeroPath(feastId: "assumption", scheme: .dark)
        XCTAssertEqual(motherDark?.name, assumptionDark?.name)
    }

    private func date(_ year: Int, _ month: Int, _ day: Int) -> Date {
        LiturgicalCalendar.date(year: year, month: month, day: day, calendar: calendar)!
    }

    private func monthDay(_ date: Date?) -> (Int, Int) {
        guard let date else { return (0, 0) }
        return (calendar.component(.month, from: date), calendar.component(.day, from: date))
    }
}

final class FeastMonthLayoutTests: XCTestCase {
    func testMonthAlignmentAndLeapDays() {
        var calendar = Calendar(identifier: .gregorian)
        calendar.firstWeekday = 2
        calendar.timeZone = TimeZone(secondsFromGMT: 0)!
        for (year, month, count, leading, rows) in [(2024, 2, 29, 3, 5), (2021, 2, 28, 0, 4), (2026, 8, 31, 5, 6)] {
            let date = calendar.date(from: DateComponents(year: year, month: month, day: 1))!
            let layout = FeastMonthLayout(month: date, calendar: calendar)
            XCTAssertEqual(layout.cells.compactMap { $0 }.count, count)
            XCTAssertEqual(layout.cells.prefix(while: { $0 == nil }).count, leading)
            XCTAssertEqual(layout.rows, rows)
            XCTAssertEqual(calendar.component(.day, from: layout.cells.compactMap { $0 }.last!), count)
        }
        calendar.firstWeekday = 1
        let october = calendar.date(from: DateComponents(year: 2026, month: 10, day: 1))!
        XCTAssertEqual(FeastMonthLayout(month: october, calendar: calendar).cells.prefix(while: { $0 == nil }).count, 4)
    }
}

extension FeastAgendaTests {
    func testNoRemainingFeastsThisMonthKeepsNextFeastInNextMonth() {
        let anchor = day(10, 31)
        let dates = [day(11, 1), day(11, 2), day(12, 8)]
        let value = FeastAgenda(items: dates.map { feast($0) }, selectedDay: anchor,
                               today: anchor, calendar: calendar)
        XCTAssertEqual(value.sections.map(\.title), ["Next month", "Later this year"])
        XCTAssertEqual(value.sections[0].items.map(\.date), Array(dates.prefix(2)))
        XCTAssertEqual(value.sections.flatMap(\.items).map(\.date), dates)
    }
    func testNoRemainingDecemberFeastsUsesNextMonthForJanuary() {
        let anchor = day(12, 31)
        let value = FeastAgenda(items: [feast(day(1, 1, year: 2027))], selectedDay: anchor,
                               today: anchor, calendar: calendar)
        XCTAssertEqual(value.sections.map(\.title), ["Next month"])
    }
}
