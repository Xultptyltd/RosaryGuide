import Foundation
enum NotificationService {
    static let dailyPrefix = "rosary.daily."
    static let feastPrefix = "rosary.feast."

    /// iOS keeps at most 64 pending local notifications per app. The daily
    /// reminder uses 7 (one repeating trigger per weekday), feasts up to 30.
    private static let feastDayLimit = 30

    /// What should be scheduled, taken from SettingsStore.
    struct Plan: Equatable, Sendable {
        var dailyEnabled: Bool
        var dailyMinutes: Int
        var feastsEnabled: Bool
        var feastMinutes: Int = SyncedPreferences.defaultFeastAlertMinutes

        var isEmpty: Bool { !dailyEnabled && !feastsEnabled }
    }
    static func dailyBody(weekday: Int, day: Date) -> String {
        let set = MysteryCalendar.assignment(on: day).set
        return "Time to pray the \(set.shortName) Mysteries. Take a few quiet minutes for the Rosary."
    }

    // MARK: - Feast days

    /// "Today is the solemnity of All Saints"; several feasts on one day join with "and".
    static func feastBody(_ feasts: [Feast]) -> String {
        "Today is " + feasts.map(feastPhrase).joined(separator: " and ")
    }

    /// "the memorial of Our Lady of the Rosary". Seasonal days have no rank word, so they
    /// read as the day itself: "Ash Wednesday", "the First Sunday of Advent".
    static func feastPhrase(_ feast: Feast) -> String {
        let name = feast.name.english
        let named = articled(name)
        guard let rank = feast.rank.notificationWord else { return named }
        return "the \(rank) of \(named)"
    }

    /// Mystery and season names take "the" ("the Presentation of the Lord", "the First Sunday
    /// of Advent"); people and titles don't ("All Saints", "Saint Joseph", "Our Lady of Lourdes").
    private static func articled(_ name: String) -> String {
        if name.hasPrefix("The ") { return "the " + name.dropFirst(4) }
        let takesArticle = ["Presentation", "Epiphany", "Annunciation", "Visitation", "Nativity", "Baptism",
                            "Ascension", "Assumption", "Commemoration", "First", "Second", "Third", "Fourth", "Fifth"]
        return takesArticle.contains { name.hasPrefix($0 + " ") } ? "the " + name : name
    }

    struct FeastRequest: Equatable { let id: String; let fire: Date; let body: String }
    static func feastSchedule(minutes: Int, now: Date) -> [FeastRequest] {
        let calendar = Calendar.current
        let hour = max(0, min(23, minutes / 60))
        let minute = max(0, min(59, minutes % 60))
        let upcoming = FeastCatalog.upcoming(from: now, limit: feastDayLimit * 2, calendar: calendar)
        let byDay = Dictionary(grouping: upcoming) { calendar.startOfDay(for: $0.date) }
        return byDay.keys.sorted()
            .compactMap { day -> FeastRequest? in
                guard
                    let fireDate = calendar.date(bySettingHour: hour, minute: minute, second: 0, of: day),
                    fireDate > now,
                    let feasts = byDay[day], !feasts.isEmpty
                else { return nil }
                let id = calendar.dateComponents([.year, .month, .day], from: day)
                return FeastRequest(id: "\(feastPrefix)\(id.year ?? 0)-\(id.month ?? 0)-\(id.day ?? 0)", fire: fireDate, body: feastBody(feasts.map(\.feast)))
            }
            .prefix(feastDayLimit)
            .map { $0 }
    }
    static func dailySchedule(minutes: Int, now: Date) -> [(Int, Int, Int, String)] {
        let calendar = Calendar.current
        let hour = max(0, min(23, minutes / 60))
        let minute = max(0, min(59, minutes % 60))
        let today = calendar.startOfDay(for: now)
        return (1...7).compactMap { weekday in
            let offset = (weekday - calendar.component(.weekday, from: today) + 7) % 7
            guard let day = calendar.date(byAdding: .day, value: offset, to: today) else { return nil }
            return (weekday, hour, minute, dailyBody(weekday: weekday, day: day))
        }
    }
}
enum UNAuthorizationStatus { case notDetermined, denied, authorized, provisional, ephemeral }
/// Device-only permission prompt bookkeeping. Not synced; authorization is per iPhone.
enum NotificationPrompt {
    static let askedKey = "settings.notifications.askedForNotifications"
    /// Wait until the Home transition (splash or sign-in cover) has settled.
    static let homeArrivalDelay: Double = 1

    static func hasAsked(in defaults: UserDefaults = .standard) -> Bool {
        defaults.bool(forKey: askedKey)
    }

    static func markAsked(in defaults: UserDefaults = .standard) {
        defaults.set(true, forKey: askedKey)
    }

    /// The system prompt is shown only when the user has not decided yet and
    /// we have not already asked on this device. Never re-prompts after a denial.
    static func shouldAsk(status: UNAuthorizationStatus, hasAsked: Bool) -> Bool {
        status == .notDetermined && !hasAsked
    }
}
