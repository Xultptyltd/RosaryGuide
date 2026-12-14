import Foundation
import Observation

/// Current and best run of consecutive local calendar days.
///
/// Current stays alive until local midnight: it is the run ending today if today
/// is in the set, otherwise the run ending yesterday. Best is the longest run
/// in the set, and is never less than current. Days are compared by `yyyy-MM-dd`
/// keys, not by 24-hour intervals, so time-zone travel and DST do not invent a gap.
struct StreakStats: Equatable, Sendable {
    var current: Int
    var best: Int

    static let empty = StreakStats(current: 0, best: 0)

    static func from(dayKeys: Set<String>, now: Date = Date(), calendar: Calendar = .current) -> StreakStats {
        let todayKey = SyncedProgress.dayKey(for: now, calendar: calendar)
        let todayStart = calendar.startOfDay(for: now)
        let yesterdayKey = calendar.date(byAdding: .day, value: -1, to: todayStart)
            .map { SyncedProgress.dayKey(for: $0, calendar: calendar) }

        let current: Int
        if dayKeys.contains(todayKey) {
            current = run(endingOn: todayKey, in: dayKeys, calendar: calendar)
        } else if let yesterdayKey, dayKeys.contains(yesterdayKey) {
            current = run(endingOn: yesterdayKey, in: dayKeys, calendar: calendar)
        } else {
            current = 0
        }
        return StreakStats(current: current, best: max(current, longestRun(in: dayKeys, calendar: calendar)))
    }

    /// How many consecutive days, walking backwards from `endKey`, are present in `dayKeys`.
    static func run(endingOn endKey: String, in dayKeys: Set<String>, calendar: Calendar) -> Int {
        var count = 0
        var key: String? = endKey
        while let current = key, dayKeys.contains(current) {
            count += 1
            key = previousDayKey(current, calendar: calendar)
        }
        return count
    }

    /// The longest consecutive run anywhere in the set.
    static func longestRun(in dayKeys: Set<String>, calendar: Calendar) -> Int {
        let sorted = dayKeys.compactMap { key -> (String, Date)? in
            guard let date = SyncedProgress.date(forDayKey: key, calendar: calendar) else { return nil }
            return (key, date)
        }
        .sorted { $0.1 < $1.1 }

        var best = 0
        var run = 0
        var previous: Date?
        for (_, date) in sorted {
            if let previous,
               let next = calendar.date(byAdding: .day, value: 1, to: previous),
               calendar.isDate(next, inSameDayAs: date) {
                run += 1
            } else {
                run = 1
            }
            if run > best { best = run }
            previous = date
        }
        return best
    }

    static func previousDayKey(_ key: String, calendar: Calendar) -> String? {
        guard let date = SyncedProgress.date(forDayKey: key, calendar: calendar),
              let previous = calendar.date(byAdding: .day, value: -1, to: date)
        else { return nil }
        return SyncedProgress.dayKey(for: previous, calendar: calendar)
    }

    #if DEBUG
    /// Fixed, representative numbers for Home screenshots (`-RGDebugSampleStreaks`).
    static func debugSample() -> (prayer: StreakStats, appOpen: StreakStats)? {
        guard DebugHooks.has("-RGDebugSampleStreaks") else { return nil }
        return (StreakStats(current: 4, best: 12), StreakStats(current: 7, best: 21))
    }
    #endif
}

/// Days the app was opened, stored on this device only. Not synced (that would
/// need a Firestore rules change). Current and best are derived from the stored
/// day keys the same way as the Rosary streak.
@MainActor
@Observable
final class AppOpenStreakStore {
    static let dayKeysKey = "settings.streaks.appOpenDays"

    private let defaults: UserDefaults
    private(set) var dayKeys: Set<String>

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        if let stored = defaults.array(forKey: Self.dayKeysKey) as? [String] {
            dayKeys = Set(stored)
        } else {
            dayKeys = []
        }
    }

    func stats(now: Date = Date(), calendar: Calendar = .current) -> StreakStats {
        StreakStats.from(dayKeys: dayKeys, now: now, calendar: calendar)
    }

    /// Records today's local calendar day on first launch or first foreground of that day.
    func recordOpen(now: Date = Date(), calendar: Calendar = .current) {
        let key = SyncedProgress.dayKey(for: now, calendar: calendar)
        guard !dayKeys.contains(key) else { return }
        dayKeys.insert(key)
        persist()
    }

    func clear() {
        guard !dayKeys.isEmpty else { return }
        dayKeys = []
        persist()
    }

    private func persist() {
        defaults.set(dayKeys.sorted(), forKey: Self.dayKeysKey)
    }
}

extension StreakStats {
    /// Short label for the Home control. `nil` when there is no current run,
    /// so the control can stay quiet instead of showing "0 days".
    var compactCurrentLabel: String? {
        guard current > 0 else { return nil }
        return Self.dayCount(current)
    }

    /// Home's top-left control shows its number from 1 up; at 0 only the flame shows.
    static func showsHeaderCount(current: Int) -> Bool { current > 0 }

    /// The count text. At 0 it is still laid out (hidden) so the control keeps its size.
    static func headerCountText(current: Int) -> String { "\(current)" }

    /// VoiceOver label for Home's streak control.
    static func headerAccessibilityLabel(current: Int, compactLabel: String?) -> String {
        guard current > 0, let compactLabel else { return "No streak yet" }
        return "Prayer streak, \(compactLabel)"
    }

    var detailValueText: String {
        if current == 0 && best == 0 { return "None yet" }
        return "\(Self.dayCount(current)) now · \(Self.dayCount(best)) best"
    }

    func detailAccessibilityLabel(title: String) -> String {
        if current == 0 && best == 0 { return "\(title): none yet" }
        return "\(title): \(Self.dayCount(current)) now, \(Self.dayCount(best)) best"
    }

    static func dayCount(_ n: Int) -> String { n == 1 ? "1 day" : "\(n) days" }

    /// Distinct completed-Rosary calendar days in the same year as `now`, on or before today.
    static func completedDaysThisYear(
        dayKeys: Set<String>,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> Int {
        let year = calendar.component(.year, from: now)
        let todayStart = calendar.startOfDay(for: now)
        return dayKeys.reduce(into: 0) { count, key in
            guard let date = SyncedProgress.date(forDayKey: key, calendar: calendar) else { return }
            let day = calendar.startOfDay(for: date)
            guard calendar.component(.year, from: day) == year, day <= todayStart else { return }
            count += 1
        }
    }

    static func weeksInARowLabel(_ n: Int) -> String {
        n == 1 ? "1 week in a row" : "\(n) weeks in a row"
    }

    /// Words beside the big week count: "week in a row" / "weeks in a row".
    static func weeksInARowPhrase(_ n: Int) -> String {
        n == 1 ? "week in a row" : "weeks in a row"
    }

    static func daysPrayingThisYearLabel(_ n: Int) -> String {
        n == 1 ? "1 day praying this year" : "\(n) days praying this year"
    }

    /// Words beside the big year count: "day prayed this year" / "days prayed this year".
    static func daysPrayedThisYearPhrase(_ n: Int) -> String {
        n == 1 ? "day prayed this year" : "days prayed this year"
    }

    static func bestDaysLabel(_ n: Int) -> String {
        "Best · \(dayCount(n))"
    }

    func cardAccessibilityLabel(title: String) -> String {
        "\(title), \(current), best \(best)"
    }
}
