import Foundation
import UserNotifications

/// Local notifications: the daily Rosary reminder, feast-day alerts, and optional quotes.
/// Everything is scheduled on the device; nothing goes through a server.
enum NotificationService {
    static let dailyPrefix = "rosary.daily."
    static let feastPrefix = "rosary.feast."
    static let quotePrefix = "rosary.quote."

    /// iOS keeps at most 64 pending local notifications per app.
    /// The daily reminder uses 7 (one repeating trigger per weekday). Feasts use up to 30.
    /// Sunday quotes, when enabled, take whatever slots remain (27 Sundays, about
    /// half a year, when reminder and feasts are also on). A weekly fire is cheap,
    /// so those remaining slots are all used for upcoming Sundays.
    static let pendingLimit = 64
    static let feastDayLimit = 30
    static let dailyWeekdayCount = 7
    /// Used when reminder and feast alerts are also enabled: 64 − 7 − 30.
    static let quoteDayLimitWhenAllEnabled = pendingLimit - dailyWeekdayCount - feastDayLimit

    /// Default time for the Sunday quote (7:00 pm local). On until the user turns it off.
    static let defaultQuoteMinutes = 19 * 60

    /// UserDefaults key for the calendar day that maps to the first quote in the rotation.
    static let quoteAnchorKey = "settings.notifications.quoteAnchorDay"

    /// Keys written into a notification's `userInfo` so a tap can be routed.
    enum UserInfoKey {
        static let type = "type"
        static let feastId = "feastId"
        static let feastIds = "feastIds"
        static let feastDate = "feastDate"
        static let quoteId = "quoteId"
    }

    enum PayloadType {
        static let feast = "feast"
        static let quote = "quote"
    }

    /// What should be scheduled, taken from SettingsStore.
    struct Plan: Equatable, Sendable {
        var dailyEnabled: Bool
        var dailyMinutes: Int
        var feastsEnabled: Bool
        var feastMinutes: Int = SyncedPreferences.defaultFeastAlertMinutes
        var quotesEnabled: Bool = true
        var quoteMinutes: Int = NotificationService.defaultQuoteMinutes

        var isEmpty: Bool { !dailyEnabled && !feastsEnabled && !quotesEnabled }
    }

    static func authorizationStatus() async -> UNAuthorizationStatus {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    /// Shows the system permission prompt only if the user hasn't decided yet.
    /// Returns true when notifications are allowed. Records `askedForNotifications`
    /// on this device so Home will not ask again.
    static func requestPermission(defaults: UserDefaults = .standard) async -> Bool {
        switch await authorizationStatus() {
        case .authorized, .provisional, .ephemeral:
            return true
        case .notDetermined:
            NotificationPrompt.markAsked(in: defaults)
            let granted = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
            return granted ?? false
        default:
            return false
        }
    }

    /// First arrival at Home after onboarding or sign-in: ask once if the
    /// system status is still undecided, then schedule the default plan if granted.
    static func askOnHomeArrival(plan: Plan, defaults: UserDefaults = .standard) async {
        let status = await authorizationStatus()
        guard NotificationPrompt.shouldAsk(status: status, hasAsked: NotificationPrompt.hasAsked(in: defaults)) else {
            return
        }
        if await requestPermission(defaults: defaults) {
            await reschedule(plan)
        }
    }

    /// Replaces every pending Rosary Guide notification with what the plan asks for.
    /// Safe to call often (launch, foreground, settings change). Rebuilding feast
    /// requests also backfills `feastId` on notifications that were scheduled before
    /// the deep link existed.
    static func reschedule(_ plan: Plan, now: Date = .now, defaults: UserDefaults = .standard) async {
        let center = UNUserNotificationCenter.current()
        let ours = await center.pendingNotificationRequests()
            .map(\.identifier)
            .filter { $0.hasPrefix(dailyPrefix) || $0.hasPrefix(feastPrefix) || $0.hasPrefix(quotePrefix) }
        center.removePendingNotificationRequests(withIdentifiers: ours)

        guard !plan.isEmpty else { return }
        switch await authorizationStatus() {
        case .authorized, .provisional, .ephemeral: break
        default: return
        }

        var requests: [UNNotificationRequest] = []
        if plan.dailyEnabled {
            requests += dailyRequests(minutes: plan.dailyMinutes, now: now)
        }
        if plan.feastsEnabled {
            requests += feastRequests(minutes: plan.feastMinutes, now: now)
        }
        if plan.quotesEnabled {
            let remaining = max(0, pendingLimit - requests.count)
            requests += quoteRequests(minutes: plan.quoteMinutes, now: now, limit: remaining, defaults: defaults)
        }
        for request in requests {
            try? await center.add(request)
        }
    }

    // MARK: - Daily reminder

    /// One repeating trigger per weekday so reminders keep coming even if the app
    /// isn't opened. Every weekday has a fixed set (Sundays are always Glorious).
    private static func dailyRequests(minutes: Int, now: Date) -> [UNNotificationRequest] {
        let calendar = Calendar.current
        let hour = max(0, min(23, minutes / 60))
        let minute = max(0, min(59, minutes % 60))
        let today = calendar.startOfDay(for: now)

        return (1...7).compactMap { weekday in
            // Next date (today included) that falls on this weekday, for the mystery set.
            let offset = (weekday - calendar.component(.weekday, from: today) + 7) % 7
            guard let day = calendar.date(byAdding: .day, value: offset, to: today) else { return nil }
            let content = UNMutableNotificationContent()
            // One line in the body; the lock screen already heads it with the app name.
            content.body = dailyBody(weekday: weekday, day: day)
            content.sound = .default
            content.threadIdentifier = "rosary.daily"

            var components = DateComponents()
            components.weekday = weekday
            components.hour = hour
            components.minute = minute
            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
            return UNNotificationRequest(identifier: "\(dailyPrefix)\(weekday)", content: content, trigger: trigger)
        }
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

    /// yyyy-MM-dd of the feast day, for `userInfo` and for resolving a tap.
    static func feastDateString(_ date: Date, calendar: Calendar = LiturgicalCalendar.gregorian) -> String {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }

    static func feastDate(from string: String, calendar: Calendar = LiturgicalCalendar.gregorian) -> Date? {
        let bits = string.split(separator: "-").compactMap { Int($0) }
        guard bits.count == 3 else { return nil }
        return calendar.date(from: DateComponents(year: bits[0], month: bits[1], day: bits[2]))
    }

    /// Payload for a day's feast-day alert. The highest-rank feast is `feastId` (the page a tap opens).
    static func feastUserInfo(feasts: [Feast], day: Date, calendar: Calendar = LiturgicalCalendar.gregorian) -> [String: Any] {
        let ranked = feasts.sorted {
            $0.rank.precedence != $1.rank.precedence
                ? $0.rank.precedence > $1.rank.precedence
                : $0.id < $1.id
        }
        var info: [String: Any] = [
            UserInfoKey.type: PayloadType.feast,
            UserInfoKey.feastDate: feastDateString(day, calendar: calendar)
        ]
        if let primary = ranked.first {
            info[UserInfoKey.feastId] = primary.id
        }
        info[UserInfoKey.feastIds] = ranked.map(\.id)
        return info
    }

    /// One alert at the chosen time (default 9:00 am) on each upcoming feast day in the
    /// app's own feast calendar.
    private static func feastRequests(minutes: Int, now: Date) -> [UNNotificationRequest] {
        let calendar = Calendar.current
        let hour = max(0, min(23, minutes / 60))
        let minute = max(0, min(59, minutes % 60))
        let upcoming = FeastCatalog.upcoming(from: now, limit: feastDayLimit * 2, calendar: calendar)
        let byDay = Dictionary(grouping: upcoming) { calendar.startOfDay(for: $0.date) }

        return byDay.keys.sorted()
            .compactMap { day -> UNNotificationRequest? in
                guard
                    let fireDate = calendar.date(bySettingHour: hour, minute: minute, second: 0, of: day),
                    fireDate > now,
                    let feasts = byDay[day], !feasts.isEmpty
                else { return nil }

                let content = UNMutableNotificationContent()
                content.body = feastBody(feasts.map(\.feast))
                content.sound = .default
                content.threadIdentifier = "rosary.feast"
                content.userInfo = feastUserInfo(feasts: feasts.map(\.feast), day: day, calendar: calendar)

                let components = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: fireDate)
                let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
                let id = calendar.dateComponents([.year, .month, .day], from: day)
                return UNNotificationRequest(
                    identifier: "\(feastPrefix)\(id.year ?? 0)-\(id.month ?? 0)-\(id.day ?? 0)",
                    content: content,
                    trigger: trigger
                )
            }
            .prefix(feastDayLimit)
            .map { $0 }
    }

    // MARK: - Sunday quote

    /// Upcoming Sunday fire dates (this Sunday if the time has not passed) for `limit` weeks.
    /// Gregorian `weekday` is 1 for Sunday, independent of the calendar's firstWeekday.
    static func quoteFireDates(minutes: Int, now: Date, limit: Int, calendar: Calendar = .current) -> [Date] {
        guard limit > 0 else { return [] }
        let hour = max(0, min(23, minutes / 60))
        let minute = max(0, min(59, minutes % 60))
        let today = calendar.startOfDay(for: now)
        var dates: [Date] = []
        var offset = 0
        // Walk day by day far enough to collect `limit` Sundays after `now`.
        while dates.count < limit, offset < (limit + 2) * 7 {
            defer { offset += 1 }
            guard
                let day = calendar.date(byAdding: .day, value: offset, to: today),
                calendar.component(.weekday, from: day) == 1,
                let fire = calendar.date(bySettingHour: hour, minute: minute, second: 0, of: day),
                fire > now
            else { continue }
            dates.append(fire)
        }
        return dates
    }

    /// The calendar day used as index 0 of the quote rotation. Stored so rescheduling
    /// does not shuffle already-planned days. Created on the first schedule.
    static func quoteAnchorDay(firstFire: Date, defaults: UserDefaults, calendar: Calendar = .current) -> Date {
        if let stored = defaults.object(forKey: quoteAnchorKey) as? Date {
            return calendar.startOfDay(for: stored)
        }
        let anchor = calendar.startOfDay(for: firstFire)
        defaults.set(anchor, forKey: quoteAnchorKey)
        return anchor
    }

    /// Rotates through `QuoteCatalog.all` with no repeat until the pool is exhausted, then wraps.
    static func quote(on day: Date, anchor: Date, calendar: Calendar = .current, pool: [CompletionQuote] = QuoteCatalog.all) -> CompletionQuote {
        precondition(!pool.isEmpty)
        let start = calendar.startOfDay(for: anchor)
        let target = calendar.startOfDay(for: day)
        let days = calendar.dateComponents([.day], from: start, to: target).day ?? 0
        // One quote per Sunday: index by whole weeks from the Sunday anchor.
        let weeks = days / 7
        let index = ((weeks % pool.count) + pool.count) % pool.count
        return pool[index]
    }

    /// Planned quote notifications: fire date and quote, stable across reschedules.
    static func quoteAssignments(
        minutes: Int,
        now: Date,
        limit: Int,
        defaults: UserDefaults,
        calendar: Calendar = .current
    ) -> [(date: Date, quote: CompletionQuote)] {
        let fires = quoteFireDates(minutes: minutes, now: now, limit: limit, calendar: calendar)
        guard let first = fires.first else { return [] }
        let anchor = quoteAnchorDay(firstFire: first, defaults: defaults, calendar: calendar)
        return fires.map { fire in
            (date: fire, quote: quote(on: fire, anchor: anchor, calendar: calendar))
        }
    }

    static func quoteUserInfo(quote: CompletionQuote) -> [String: Any] {
        [
            UserInfoKey.type: PayloadType.quote,
            UserInfoKey.quoteId: quote.id
        ]
    }

    private static func quoteRequests(
        minutes: Int,
        now: Date,
        limit: Int,
        defaults: UserDefaults
    ) -> [UNNotificationRequest] {
        let calendar = Calendar.current
        return quoteAssignments(minutes: minutes, now: now, limit: limit, defaults: defaults, calendar: calendar).map { item in
            let content = UNMutableNotificationContent()
            content.title = item.quote.attribution
            content.body = item.quote.text
            content.sound = .default
            content.threadIdentifier = "rosary.quote"
            content.userInfo = quoteUserInfo(quote: item.quote)

            let components = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: item.date)
            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
            let id = feastDateString(item.date, calendar: calendar)
            return UNNotificationRequest(identifier: "\(quotePrefix)\(id)", content: content, trigger: trigger)
        }
    }
}

/// A destination opened from a notification tap. Parsing is pure so it can be unit-tested
/// and ported (Android: same `userInfo` / extras keys).
enum NotificationRoute: Equatable, Sendable {
    case feast(id: String, date: Date?)

    /// Reads the feast id and optional day from a notification payload.
    /// Returns nil when the payload has no feast id (legacy notifications scheduled
    /// before this key existed, or a non-feast notification).
    static func from(userInfo: [AnyHashable: Any], calendar: Calendar = LiturgicalCalendar.gregorian) -> NotificationRoute? {
        let feastId = (userInfo[NotificationService.UserInfoKey.feastId] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard let feastId, !feastId.isEmpty else { return nil }
        let date: Date?
        if let raw = userInfo[NotificationService.UserInfoKey.feastDate] as? String {
            date = NotificationService.feastDate(from: raw, calendar: calendar)
        } else {
            date = nil
        }
        return .feast(id: feastId, date: date)
    }

    /// Resolves this route to a dated feast for navigation, even if Home has not loaded.
    func datedFeast(from now: Date = .now, calendar: Calendar = .current) -> DatedFeast? {
        switch self {
        case .feast(let id, let date):
            return FeastCatalog.datedOccurrence(id: id, on: date, from: now, calendar: calendar)
        }
    }
}

/// Device-only permission prompt bookkeeping. Not synced; authorization is per iPhone.
enum NotificationPrompt {
    static let askedKey = "settings.notifications.askedForNotifications"
    /// Wait until the Home transition (splash or sign-in cover) has settled.
    static let homeArrivalDelay: Duration = .seconds(1)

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
