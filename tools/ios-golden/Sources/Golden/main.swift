import Foundation
@testable import RosaryGuide

// Writes iOS reference outputs ("golden") for the Android parity tests.
// Usage: Golden <outdir>
let outDir = CommandLine.arguments.count > 1 ? CommandLine.arguments[1] : "golden"
try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
var cal = Calendar(identifier: .gregorian)
cal.timeZone = TimeZone.current
cal.locale = Locale(identifier: "en_US_POSIX")

func ymd(_ d: Date?) -> String {
    guard let d else { return "nil" }
    let c = cal.dateComponents([.year, .month, .day], from: d)
    return String(format: "%04d-%02d-%02d", c.year!, c.month!, c.day!)
}
func day(_ y: Int, _ m: Int, _ d: Int) -> Date { cal.date(from: DateComponents(year: y, month: m, day: d))! }
func write(_ name: String, _ lines: [String]) {
    try! (lines.joined(separator: "\n") + "\n").write(toFile: "\(outDir)/\(name)", atomically: true, encoding: .utf8)
}
func esc(_ s: String?) -> String { (s ?? "nil").replacingOccurrences(of: "\\", with: "\\\\").replacingOccurrences(of: "\n", with: "\\n").replacingOccurrences(of: "\t", with: "\\t") }

// 1. Movable dates per year.
var lines: [String] = []
for y in 1990...2100 {
    let L = LiturgicalCalendar.self
    lines.append([String(y), ymd(L.easter(year: y)), ymd(L.ashWednesday(year: y)), ymd(L.holyThursday(year: y)),
                  ymd(L.pentecost(year: y)), ymd(L.sacredHeart(year: y)), ymd(L.firstSundayOfAdvent(year: y)),
                  ymd(L.epiphany(year: y)), ymd(L.baptismOfTheLord(year: y)), ymd(L.holyFamily(year: y)),
                  ymd(L.annunciation(year: y)), ymd(L.saintJoseph(year: y)), ymd(L.immaculateConception(year: y)),
                  ymd(L.mondayAfterDivineMercy(year: y))].joined(separator: "\t"))
}
write("liturgical-years.tsv", lines)

// 2. Every day 2024-2037: season, weekday set, top feast, seasonal Sunday, suggestion, default set, feast line, all feasts.
lines = []
var d = day(2024, 1, 1)
let endDay = day(2038, 1, 1)
while d < endDay {
    let a = MysteryCalendar.assignment(on: d, calendar: cal)
    let feasts = FeastCatalog.feasts(on: d, calendar: cal).map { "\($0.feast.id)" }.joined(separator: ",")
    lines.append([ymd(d), a.season.rawValue, a.set.rawValue, a.feast?.feast.id ?? "nil",
                  a.seasonalSunday.map { "\($0.set.rawValue)|\($0.occasion)" } ?? "nil",
                  a.feastSuggestion?.rawValue ?? "nil", a.defaultSet(prefersWeekday: false).rawValue,
                  a.defaultSet(prefersWeekday: true).rawValue, a.pickerDotSet.rawValue,
                  esc(a.feastLine?.lead), esc(a.feastLine?.setName), esc(a.feastLine?.tail), feasts].joined(separator: "\t"))
    d = cal.date(byAdding: .day, value: 1, to: d)!
}
write("mystery-days.tsv", lines)

// 3. Dated feasts per year (order matters).
lines = []
for y in 2015...2045 {
    for f in FeastCatalog.dated(in: y, calendar: cal) {
        lines.append([String(y), f.feast.id, ymd(f.date), f.feast.rank.rawValue, f.feast.isMarian ? "1" : "0",
                      f.feast.suggestedMysterySet?.rawValue ?? "nil", f.feast.recommendsOnHome ? "1" : "0",
                      esc(f.feast.shortTitle), esc(f.feast.tagline), esc(f.feast.name.english)].joined(separator: "\t"))
    }
}
write("feasts-dated.tsv", lines)

// 4. Upcoming from various dates.
lines = []
for y in 2025...2028 { for m in 1...12 { for dd in [1, 15, 28] {
    let from = day(y, m, dd)
    let up = FeastCatalog.upcoming(from: from, limit: 12, calendar: cal).map { "\($0.feast.id)@\(ymd($0.date))" }
    lines.append(ymd(from) + "\t" + up.joined(separator: ","))
}}}
write("feasts-upcoming.tsv", lines)

// 5. Search.
lines = []
let queries = ["mary", "Mary", "assumption", "rosary", "christmas", "easter", "joseph", "lourdes", "guadalupe", "fatima",
               "immaculate", "heart", "sorrows", "ash", "candlemas", "epiphany", "visitation", "queen", "all saints",
               "souls", "pentecost", "trinity", "corpus", "king", "advent", "baptism", "holy", "cross", "angels",
               "carmel", "loreto", "a", "xyz", "  mary  ", "Our Lady", "nativity", "annunciation", "mother", "divine mercy", "palm"]
for from in [day(2026, 11, 30), day(2026, 1, 1), day(2027, 12, 31), day(2028, 8, 16)] {
    for q in queries {
        let r = FeastCatalog.searchResults(matching: q, from: from, calendar: cal).map { "\($0.feast.id)@\(ymd($0.date))" }
        lines.append([ymd(from), esc(q), r.joined(separator: ",")].joined(separator: "\t"))
    }
}
write("feasts-search.tsv", lines)

// 6. Week strips.
lines = []
for fw in 1...7 {
    var w = day(2026, 1, 1)
    while w < day(2027, 1, 15) {
        let week = MysteryCalendar.week(containing: w, calendar: cal, firstWeekday: fw)
        lines.append([String(fw), ymd(w), week.map { "\(ymd($0.0))=\($0.1.set.rawValue)" }.joined(separator: ",")].joined(separator: "\t"))
        w = cal.date(byAdding: .day, value: 3, to: w)!
    }
}
write("week-strips.tsv", lines)

// 7. Feast agenda + month layout.
lines = []
let allItems = FeastCatalog.dated(in: 2026, calendar: cal) + FeastCatalog.dated(in: 2027, calendar: cal) + FeastCatalog.dated(in: 2028, calendar: cal)
for fw in [1, 2] {
    var c2 = cal; c2.firstWeekday = fw
    var s = day(2026, 1, 1)
    while s < day(2027, 12, 31) {
        let agenda = FeastAgenda(items: allItems, selectedDay: s, today: day(2026, 11, 30), calendar: c2)
        let text = agenda.sections.map { sec in sec.title + ":" + sec.items.map { "\($0.feast.id)@\(ymd($0.date))" }.joined(separator: ",") }.joined(separator: " | ")
        lines.append([String(fw), ymd(s), text].joined(separator: "\t"))
        s = cal.date(byAdding: .day, value: 5, to: s)!
    }
}
write("feast-agenda.tsv", lines)
lines = []
for fw in 1...7 {
    var c2 = cal; c2.firstWeekday = fw
    for y in [2024, 2026, 2027] { for m in 1...12 {
        let layout = FeastMonthLayout(month: day(y, m, 10), calendar: c2)
        lines.append([String(fw), String(format: "%04d-%02d", y, m), layout.cells.map { $0.map { String(cal.component(.day, from: $0)) } ?? "-" }.joined(separator: ",")].joined(separator: "\t"))
    }}
}
write("feast-month-layout.tsv", lines)

// 8. Notifications copy and feast schedule.
lines = []
for f in FeastCatalog.all { lines.append("phrase\t\(f.id)\t\(esc(NotificationService.feastPhrase(f)))") }
var dd2 = day(2026, 11, 29)
for _ in 0..<14 {
    let wd = cal.component(.weekday, from: dd2)
    lines.append("daily\t\(ymd(dd2))\t\(wd)\t\(esc(NotificationService.dailyBody(weekday: wd, day: dd2)))")
    dd2 = cal.date(byAdding: .day, value: 1, to: dd2)!
}
for (y, m, dd, h, mi) in [(2026, 11, 30, 6, 12), (2026, 12, 8, 8, 59), (2026, 12, 8, 9, 0), (2026, 12, 8, 9, 1), (2027, 3, 1, 0, 0), (2027, 12, 20, 23, 30), (2028, 2, 29, 12, 0)] {
    let now = cal.date(from: DateComponents(year: y, month: m, day: dd, hour: h, minute: mi))!
    for minutes in [540, 0, 1439, 75] {
        let reqs = NotificationService.feastSchedule(minutes: minutes, now: now)
        lines.append("feast\t\(ymd(now))T\(h):\(mi)\t\(minutes)\t" + reqs.map { "\($0.id)|\(esc($0.body))" }.joined(separator: ";;"))
    }
}
write("notifications.tsv", lines)

// 9. Sequences.
lines = []
func bead(_ b: BeadLocus?) -> String {
    guard let b else { return "nil" }
    switch b {
    case .crucifix: return "crucifix"
    case .openingOurFather: return "openingOurFather"
    case .openingHail(let n): return "openingHail\(n)"
    case .openingGlory: return "openingGlory"
    case .decadeOurFather(let n): return "decadeOurFather\(n)"
    case .decadeHail(let a, let b): return "decadeHail\(a).\(b)"
    case .decadeGlory(let n): return "decadeGlory\(n)"
    case .decadeFatima(let n): return "decadeFatima\(n)"
    case .closing: return "closing"
    }
}
func kindName(_ k: RosaryStepKind) -> String { "\(k)" }
func hapticName(_ h: HapticKind) -> String { "\(h)" }
func configs() -> [RosaryConfig] {
    var out: [RosaryConfig] = []
    for mask in 0..<32 {
        var c = RosaryConfig()
        c.fatimaPrayer = mask & 1 != 0; c.oSacrament = mask & 2 != 0; c.closingPrayers = mask & 4 != 0
        c.memorare = mask & 8 != 0; c.saintMichael = mask & 16 != 0
        out.append(c)
    }
    return out
}
func cfgKey(_ c: RosaryConfig) -> String {
    "\(c.translation.rawValue),\(c.fatimaPrayer ? 1 : 0)\(c.oSacrament ? 1 : 0)\(c.closingPrayers ? 1 : 0)\(c.memorare ? 1 : 0)\(c.saintMichael ? 1 : 0)"
}
for set in MysterySetKind.allCases {
    for c in configs() {
        let steps = RosarySequenceBuilder.build(set: set, config: c)
        for s in steps {
            lines.append([set.rawValue, cfgKey(c), String(s.id), kindName(s.kind), String(s.stage.rawValue), s.decadeNumber.map(String.init) ?? "nil",
                          s.hailMaryNumber.map(String.init) ?? "nil", bead(s.bead), hapticName(s.haptic), s.closesDecade ? "1" : "0", s.isLastPrayer ? "1" : "0"].joined(separator: "\t"))
        }
    }
}
write("sequence-structure.tsv", lines)
lines = []
for set in MysterySetKind.allCases {
    for t in BibleTranslation.allCases {
        var c = RosaryConfig(); c.translation = t; c.oSacrament = true; c.memorare = true; c.saintMichael = true
        for s in RosarySequenceBuilder.build(set: set, config: c) {
            lines.append([set.rawValue, t.rawValue, String(s.id), esc(s.title.english), esc(s.title.latin), esc(s.body.english), esc(s.body.latin),
                          esc(s.subtitle?.english), esc(s.subtitle?.latin), esc(s.intention?.english), esc(s.scriptureReference), esc(s.mystery?.id)].joined(separator: "\t"))
        }
    }
}
write("sequence-content.tsv", lines)
// Remap across every pair of configs at every index (joyful).
lines = []
let all = configs()
for (i, a) in all.enumerated() {
    let old = RosarySequenceBuilder.build(set: .joyful, config: a)
    for (j, b) in all.enumerated() where (i * 7 + j) % 5 == 0 {
        let new = RosarySequenceBuilder.build(set: .joyful, config: b)
        let mapped = (0..<old.count).map { String(RosarySequenceBuilder.remap(index: $0, from: old, to: new)) }
        lines.append([cfgKey(a), cfgKey(b), mapped.joined(separator: ",")].joined(separator: "\t"))
    }
}
write("sequence-remap.tsv", lines)
// Haptic arrivals: every ordered pair (prev -> next) at distance -1, +1, and complete-decade jumps.
lines = []
for c in [all[0], all[5], all[7], all[31]] {
    let steps = RosarySequenceBuilder.build(set: .sorrowful, config: c)
    for i in 0..<steps.count {
        for j in [i - 1, i + 1] where steps.indices.contains(j) {
            for via in [false, true] {
                for celebrated in [Set<Int>(), Set([1, 2, 3, 4, 5])] {
                    let r = RosaryHaptics.arrival(at: steps[j], from: steps[i], viaCompleteDecade: via, celebrated: celebrated)
                    lines.append([cfgKey(c), String(i), String(j), via ? "1" : "0", celebrated.isEmpty ? "0" : "1", hapticName(r.kind), r.celebratedDecade.map(String.init) ?? "nil"].joined(separator: "\t"))
                }
            }
        }
        let r = RosaryHaptics.arrival(at: steps[i], from: nil)
        lines.append([cfgKey(c), "nil", String(i), "0", "0", hapticName(r.kind), r.celebratedDecade.map(String.init) ?? "nil"].joined(separator: "\t"))
    }
}
write("haptics.tsv", lines)

// 10. Stage labels / continue titles / step labels.
lines = []
for set in MysterySetKind.allCases {
    let steps = RosarySequenceBuilder.build(set: set, config: .default)
    for s in steps {
        var session = PrayerSession(mysterySet: set, stepIndex: s.id, startedAt: Date(), updatedAt: Date(), includeSaintMichael: false, language: .english, intentionId: nil, intentionTitle: nil)
        session.stepIndex = s.id
        lines.append([set.rawValue, String(s.id), esc(s.progressLabel), esc(s.nextLabel), esc(session.continueCTATitle), esc(s.stage.label)].joined(separator: "\t"))
    }
}
write("step-labels.tsv", lines)

// 11. Durations / counts.
lines = []
for s in stride(from: 0.0, through: 20000.0, by: 7.5) { lines.append("text\t\(s)\t\(JourneyDuration.text(s))") }
for s in [-5.0, 0, 0.5, 1, 59, 3600, 10800, 10800.5, 43200, 50000, .infinity, .nan] {
    lines.append("reliable\t\(s)\t\(JourneyDuration.reliable(s).map { String($0) } ?? "nil")\t\(JourneyDuration.dayTotal(s))")
}
for n in 0...25 { lines.append("count\t\(n)\t\(CountWords.sentenceStart(n))\t\(CountWords.rosariesOfferedThisWeek(n))") }
write("durations.tsv", lines)
print("wrote \(outDir)")

// 16. Language-dependent text outside the prayer flow (Home mystery rail and sheet, Feasts
// related prayers, How to Pray). Feast prayer text mirrors FeastsView.prayerText.
lines = []
for lang in PrayerLanguage.allCases {
    for set in MysterySetKind.allCases {
        lines.append(["set", lang.rawValue, set.rawValue, esc(set.name.primary(for: lang))].joined(separator: "\t"))
    }
    for m in MysteryCatalog.all {
        lines.append(["mystery", lang.rawValue, m.id, esc(m.title.primary(for: lang)), esc(m.fruit.primary(for: lang))].joined(separator: "\t"))
        for t in BibleTranslation.allCases {
            lines.append(["scripture", lang.rawValue, m.id, t.rawValue, esc(MysteryScripture.display(for: m, translation: t, language: lang))].joined(separator: "\t"))
        }
    }
    for feast in FeastCatalog.all {
        guard let n = FeastNarratives.narrative(for: feast.id) else { continue }
        for p in n.relatedPrayers {
            let main: String = lang == .latin ? (p.latin ?? p.english) : p.english
            let second: String? = (lang == .bilingual && !(p.latin ?? "").isEmpty) ? p.latin : nil
            lines.append(["feast-prayer", lang.rawValue, feast.id, p.id, esc(main), esc(second)].joined(separator: "\t"))
        }
    }
    lines.append(["howto-intro", lang.rawValue, esc(HowToPrayContent.introduction.primary(for: lang))].joined(separator: "\t"))
    for s in HowToPrayContent.steps {
        lines.append(["howto-step", lang.rawValue, String(s.id), esc(s.title.primary(for: lang))].joined(separator: "\t"))
    }
}
write("language-text.tsv", lines)
