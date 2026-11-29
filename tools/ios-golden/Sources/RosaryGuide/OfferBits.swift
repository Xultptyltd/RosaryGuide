import Foundation
enum IntentionListRules {
    /// "See all intentions" appears once the user has this many intentions.
    static let seeAllMinimum = 4

    static func showsSeeAll(intentionCount: Int) -> Bool {
        intentionCount >= seeAllMinimum
    }
}

/// Intention lengths sized to the detail screen at the largest standard text size on
/// iPhone 17 Pro Max and smaller phones. Kept under the Firestore rules (title 160, note 2000).
enum IntentionTextLimit {
    static let title = 100
    static let note = 500
    /// Lines a 500-character note needs on the detail screen; older, longer notes end in "…".
    static let detailNoteLines = 14
    /// The counter appears once the text reaches this share of its limit.
    static let counterThreshold = 0.8

    /// Characters that will be saved (the store trims surrounding whitespace).
    static func count(_ text: String) -> Int {
        text.trimmingCharacters(in: .whitespacesAndNewlines).count
    }

    static func isOver(_ text: String, limit: Int) -> Bool {
        count(text) > limit
    }

    static func showsCounter(_ text: String, limit: Int) -> Bool {
        Double(count(text)) >= Double(limit) * counterThreshold
    }

    static func fits(title: String, note: String?) -> Bool {
        !isOver(title, limit: self.title) && !(note.map { isOver($0, limit: self.note) } ?? false)
    }

    static func errorMessage(limit: Int) -> String {
        "Keep it to \(limit) characters or fewer."
    }
}

enum JourneyHistoryPaging {
    static let monthsPerPage = 3

    /// Start of the oldest month shown.
    static func cutoff(monthsShown: Int, now: Date = Date(), calendar: Calendar = .current) -> Date {
        let thisMonth = calendar.dateInterval(of: .month, for: now)?.start ?? calendar.startOfDay(for: now)
        return calendar.date(byAdding: .month, value: -(max(monthsShown, 1) - 1), to: thisMonth) ?? thisMonth
    }
}

struct JourneyPrayerDetailFacts: Equatable {
    struct Fact: Equatable { let label: String; let value: String }
    let title: String
    let facts: [Fact]

    init(mystery: MysterySetKind?, decade: Int?, completedAt: Date, startedAt: Date?, duration: TimeInterval?) {
        title = mystery.map { "\($0.shortName) Mysteries" } ?? "Rosary prayed"
        var facts = [Fact(label: "Date", value: completedAt.formatted(.dateTime.weekday(.wide).day().month(.wide).year()))]
        let start = startedAt ?? (duration.flatMap { JourneyDuration.reliable($0) }.map { completedAt.addingTimeInterval(-$0) })
        facts.append(Fact(label: "Started", value: start.map { $0.formatted(date: .omitted, time: .shortened) } ?? "Not recorded"))
        facts.append(Fact(label: "Duration", value: JourneyDuration.reliable(duration).map { JourneyDuration.text($0) } ?? "Not recorded"))
        if let mystery { facts.append(Fact(label: "Mysteries", value: mystery.shortName)) }
        if let decade {
            let name = mystery.flatMap { set in MysteryCatalog.mysteries(for: set).first { $0.number == decade } }
            facts.append(Fact(label: "Decade", value: "\(OrdinalWord.roman(decade))" + (name.map { " · \($0.title.english)" } ?? "")))
        }
        self.facts = facts
    }
}

