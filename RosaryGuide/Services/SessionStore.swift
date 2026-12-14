import Foundation
import Observation

struct CompletedPrayerSession: Codable, Equatable, Hashable, Identifiable, Sendable {
    var id: UUID
    var sessionId: UUID?
    var mysterySet: MysterySetKind
    var startedAt: Date
    var completedAt: Date
    var duration: TimeInterval
    var intentionId: UUID?
    var intentionTitle: String?
    var intentionCategory: IntentionCategory? = nil
    var intentionSourceId: String? = nil
    /// All offered intentions. Nil on records saved before multi-intention; fall back to the single fields.
    var intentionIds: [UUID]? = nil
    var intentionTitles: [String]? = nil

    var allIntentionTitles: [String] {
        OfferedIntentions.titles(intentionTitles, legacy: intentionTitle)
    }
}

struct CompletedDecadeSession: Codable, Equatable, Hashable, Identifiable, Sendable {
    var id: UUID
    var sessionId: UUID
    var mysterySet: MysterySetKind
    var decadeNumber: Int
    var completedAt: Date
    var duration: TimeInterval
    var intentionId: UUID?
    var intentionTitle: String?
    var intentionIds: [UUID]? = nil
    var intentionTitles: [String]? = nil

    var allIntentionTitles: [String] {
        OfferedIntentions.titles(intentionTitles, legacy: intentionTitle)
    }
}

/// Display helpers for one or more offered intentions.
enum OfferedIntentions {
    static func titles(_ titles: [String]?, legacy: String?) -> [String] {
        let source = titles ?? legacy.map { [$0] } ?? []
        return source
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
    }

    /// "A", "A and B", "A, B and C".
    static func summary(_ titles: [String]) -> String? {
        switch titles.count {
        case 0: nil
        case 1: titles[0]
        default: titles.dropLast().joined(separator: ", ") + " and " + titles[titles.count - 1]
        }
    }

    /// "1 intention" / "N intentions"; nil when none were offered.
    static func countText(_ titles: [String]) -> String? {
        switch titles.count {
        case 0: nil
        case 1: "1 intention"
        default: "\(titles.count) intentions"
        }
    }
}

@Observable
final class SessionStore {
    /// Prayer history and progress are private: protected files, not UserDefaults (see ProtectedStore).
    @ObservationIgnored private let defaults: ProtectedStore
    private let milestoneKey = "session.earnedMilestones"
    private let milestoneOwnerKey = "session.milestoneOwner"
    private(set) var earnedMilestones: [String: JourneyMilestones.Award] = [:]
    private var milestoneOwner: String?

    private let key = "session.prayer"
    /// Legacy prayed days as local day-start timestamps (before calendar day keys).
    private let historyKey = "session.completedDays"
    /// Prayed days as local calendar day keys ("yyyy-MM-dd"), safe across time zones.
    private let historyDayKeysKey = "session.completedDayKeys"
    private let changedAtKey = "session.changedAt"
    private let historyResetKey = "session.historyResetAt"
    private let completedSetsKey = "session.completedSetsToday"
    private let completedSessionsKey = "session.completedPrayerSessions"
    private let completedDecadesKey = "session.completedDecades"
    private let prayerTimeKey = "session.prayerTimeByDay"

    /// How far back prayed-day history is kept (on device and in the account).
    static let historyWindowDays = 366

    var session: PrayerSession? {
        didSet {
            persist()
            if !isApplyingSynced {
                sessionChangedAt = Date().syncRounded
                // Advancing a bead is frequent; starting, finishing, discarding or changing the
                // intention is what other devices need to hear about promptly.
                let significant = oldValue?.startedAt != session?.startedAt
                    || oldValue?.intentionIds != session?.intentionIds
                    || oldValue?.intentionTitles != session?.intentionTitles
                onUserChange?(significant)
            }
        }
    }

    /// Calendar days ("yyyy-MM-dd") on which a rosary was finished. Stored as day keys so a
    /// time-zone change never shifts a prayed day onto its neighbour.
    private(set) var completedDayKeys: Set<String> = []

    /// Day-start timestamps (timeIntervalSince1970) of prayed days in the current time zone.
    var completedDayStarts: Set<TimeInterval> {
        Set(completedDayKeys.compactMap { SyncedProgress.date(forDayKey: $0)?.timeIntervalSince1970 })
    }

    /// Completed Rosary sessions with set and duration. This powers local Journey counters.
    /// Older app versions only stored `completedDayStarts`, so date-only history remains valid.
    private(set) var completedSessions: [CompletedPrayerSession] = []

    /// Completed decades that did not yet become a finished Rosary. Device-local for Journey partial prayer.
    private(set) var completedDecades: [CompletedDecadeSession] = []

    /// Active time spent inside the Rosary flow, keyed by yyyy-MM-dd. Local Journey ledger.
    private(set) var prayerTimeByDay: [String: TimeInterval] = [:]

    /// Mystery sets finished on `completedSetsDay` (yyyy-MM-dd). Device-only: synced progress
    /// records prayed days, not sets, and its Firestore rules allow no extra field.
    private(set) var completedSets: Set<MysterySetKind> = []
    private(set) var completedSetsDay: String = ""

    /// When the in-progress rosary was last started, advanced, finished or discarded.
    /// Used for last-write-wins between devices.
    private(set) var sessionChangedAt: Date {
        didSet { defaults.set(sessionChangedAt.timeIntervalSince1970, forKey: changedAtKey) }
    }

    /// Set by "Delete local data". Older history from another device is not merged back in.
    private(set) var historyResetAt: Date? {
        didSet {
            if let historyResetAt {
                defaults.set(historyResetAt.timeIntervalSince1970, forKey: historyResetKey)
            } else {
                defaults.removeObject(forKey: historyResetKey)
            }
        }
    }

    /// Called after the user changes progress or history (not when synced data is applied).
    /// The flag is false for bead-by-bead progress, which does not need an immediate upload.
    @ObservationIgnored var onUserChange: ((Bool) -> Void)?
    @ObservationIgnored private var isApplyingSynced = false

    var resumableSession: PrayerSession? {
        guard let session, session.isResumable else { return nil }
        guard session.stepIndex > 0 || session.activeDuration > 0 || !session.completedDecades.isEmpty else { return nil }
        return session
    }

    init(defaults legacyDefaults: UserDefaults = .standard) {
        let defaults = ProtectedStore.shared(for: legacyDefaults)
        self.defaults = defaults
        milestoneOwner = defaults.string(forKey: milestoneOwnerKey)
        if let data = defaults.data(forKey: milestoneKey),
           let awards = try? JSONDecoder().decode([String: JourneyMilestones.Award].self, from: data) {
            earnedMilestones = awards
        }
        sessionChangedAt = Date(timeIntervalSince1970: defaults.double(forKey: changedAtKey))
        let reset = defaults.double(forKey: historyResetKey)
        historyResetAt = reset > 0 ? Date(timeIntervalSince1970: reset) : nil
        isApplyingSynced = true
        session = Self.load(key: key, defaults: defaults)
        if let session, !session.isResumable {
            self.session = nil
        }
        isApplyingSynced = false
        completedDayKeys = Self.loadHistory(keysKey: historyDayKeysKey, legacyKey: historyKey, defaults: defaults)
        completedSessions = Self.loadCompletedSessions(key: completedSessionsKey, defaults: defaults)
        completedDecades = Self.loadCompletedDecades(key: completedDecadesKey, defaults: defaults)
        prayerTimeByDay = Self.loadPrayerTime(key: prayerTimeKey, defaults: defaults)
        pruneHistory()
        if let stored = defaults.dictionary(forKey: completedSetsKey),
           let day = stored["day"] as? String,
           let sets = stored["sets"] as? [String] {
            completedSetsDay = day
            completedSets = Set(sets.compactMap(MysterySetKind.init(rawValue:)))
        }
    }

    /// True when this mystery set was finished today on this device. Resets the next day.
    func completedToday(_ set: MysterySetKind, now: Date = .now) -> Bool {
        completedSetsDay == SyncedProgress.dayKey(for: now) && completedSets.contains(set)
    }

    /// `dayKey` is the day the Rosary is credited to (the day it started), not the clock
    /// at the Amen. A Rosary that crosses midnight would otherwise mark the new morning
    /// as already prayed while the history credits the evening before.
    private func recordCompletedSet(_ set: MysterySetKind, on dayKey: String) {
        if completedSetsDay != dayKey {
            completedSetsDay = dayKey
            completedSets = []
        }
        completedSets.insert(set)
        persistCompletedSets()
    }

    private func clearCompletedSets() {
        completedSets = []
        completedSetsDay = ""
        persistCompletedSets()
    }

    private func persistCompletedSets() {
        if completedSets.isEmpty {
            defaults.removeObject(forKey: completedSetsKey)
        } else {
            defaults.set(
                ["day": completedSetsDay, "sets": completedSets.map(\.rawValue).sorted()],
                forKey: completedSetsKey
            )
        }
    }

    func start(set: MysterySetKind, language: PrayerLanguage, intentionId: UUID? = nil, intentionTitle: String? = nil, intentionIds: [UUID]? = nil, intentionTitles: [String]? = nil, intentionCategory: IntentionCategory? = nil, intentionSourceId: String? = nil, rosaryConfig: RosaryConfig = .default, at now: Date = Date()) {
        session = PrayerSession(
            mysterySet: set,
            stepIndex: 0,
            startedAt: now,
            updatedAt: now,
            activeDuration: 0,
            includeSaintMichael: rosaryConfig.saintMichael,
            language: language,
            intentionId: intentionId,
            intentionTitle: intentionTitle,
            intentionIds: intentionIds,
            intentionTitles: intentionTitles,
            intentionCategory: intentionCategory,
            intentionSourceId: intentionSourceId,
            rosaryConfig: rosaryConfig
        )
    }

    /// Replaces the offered intentions (up to `PrayerSession.maxIntentions`).
    /// Category / source describe the first intention, as before.
    func updateIntentions(ids: [UUID], titles: [String], category: IntentionCategory? = nil, sourceId: String? = nil) {
        guard var current = session else { return }
        current.intentionIds = Array(ids.prefix(PrayerSession.maxIntentions))
        current.intentionTitles = Array(titles.prefix(PrayerSession.maxIntentions))
        current.intentionCategory = category
        current.intentionSourceId = sourceId
        current.updatedAt = Date()
        session = current
    }

    func updateIntention(id: UUID?, title: String?, category: IntentionCategory? = nil, sourceId: String? = nil) {
        guard var current = session else { return }
        current.intentionId = id
        current.intentionTitle = title
        current.intentionCategory = category
        current.intentionSourceId = sourceId
        current.updatedAt = Date()
        session = current
    }

    /// Rosary settings changed mid-Rosary: the session is now built with `config`.
    func updateRosaryConfig(_ config: RosaryConfig) {
        guard var current = session, current.rosaryConfig != config else { return }
        current.rosaryConfig = config
        current.includeSaintMichael = config.saintMichael
        current.updatedAt = Date()
        session = current
    }

    func updateStep(_ index: Int) {
        guard var current = session else { return }
        current.stepIndex = index
        current.updatedAt = Date()
        session = current
    }

    /// Persists the running clock's anchors so timing survives lock, background and relaunch.
    func updateTimingClock(_ clock: ActivePrayerClock) {
        guard var current = session else { return }
        guard current.timingRunningSince != clock.runningSince
            || current.timingLastInteraction != clock.lastInteraction else { return }
        current.timingRunningSince = clock.runningSince
        current.timingLastInteraction = clock.lastInteraction
        session = current
    }

    /// The persisted clock of the in-progress Rosary (paused when none).
    var savedTimingClock: ActivePrayerClock {
        ActivePrayerClock(runningSince: session?.timingRunningSince,
                          lastInteraction: session?.timingLastInteraction)
    }

    func addActivePrayerTime(_ duration: TimeInterval, at now: Date = Date()) {
        let clamped = max(0, duration)
        guard clamped > 0, var current = session else { return }
        current.activeDuration += clamped
        current.updatedAt = now
        recordPrayerTime(clamped, at: now)
        session = current
    }

    func recordCompletedDecadeIfNeeded(_ decadeNumber: Int, completedAt: Date = Date()) {
        guard (1...5).contains(decadeNumber), var current = session else { return }
        guard !current.completedDecades.contains(decadeNumber) else { return }
        current.completedDecades.insert(decadeNumber)
        let duration = max(0, current.activeDuration - current.lastCompletedDecadeActiveDuration)
        current.lastCompletedDecadeActiveDuration = current.activeDuration
        current.updatedAt = completedAt
        let record = CompletedDecadeSession(
            id: UUID(),
            sessionId: current.id,
            mysterySet: current.mysterySet,
            decadeNumber: decadeNumber,
            completedAt: completedAt,
            duration: duration,
            intentionId: current.intentionId,
            intentionTitle: current.intentionTitle,
            intentionIds: current.intentionIds,
            intentionTitles: current.intentionTitles
        )
        completedDecades.append(record)
        completedDecades.sort { $0.completedAt > $1.completedAt }
        session = current
        pruneHistory()
        persistCompletedDecades()
    }

    func complete(at completedAt: Date = Date()) {
        let creditedDay = Self.creditedDayKey(startedAt: session?.startedAt, completedAt: completedAt)
        if let session {
            recordCompletedSet(session.mysterySet, on: creditedDay)
            removePartialDecades(for: session.id)
            recordCompletedSession(from: session, completedAt: completedAt)
        }
        completedDayKeys.insert(creditedDay)
        preserveMilestones()
        persistHistory()
        session = nil
        onUserChange?(true)
    }

    func prayed(on day: Date) -> Bool {
        completedDayKeys.contains(SyncedProgress.dayKey(for: day))
    }

    /// The day a finished Rosary counts for: the day it was started, so a Rosary prayed
    /// across midnight credits the evening it began.
    static func creditedDayKey(startedAt: Date?, completedAt: Date, calendar: Calendar = .current) -> String {
        SyncedProgress.dayKey(for: startedAt ?? completedAt, calendar: calendar)
    }

    /// Converts legacy day-start timestamps to day keys. Midday of the stored day is used,
    /// so a day saved in a time zone up to 12 hours away keeps its calendar date.
    static func migratedDayKeys(fromLegacyDayStarts starts: [Double], calendar: Calendar = .current) -> Set<String> {
        Set(starts.map { SyncedProgress.dayKey(for: Date(timeIntervalSince1970: $0 + 12 * 60 * 60), calendar: calendar) })
    }

    private func pruneHistory() {
        preserveMilestones()
        let pruned = Self.pruned(completedDayKeys)
        if pruned.count != completedDayKeys.count {
            completedDayKeys = pruned
            persistHistory()
        }
        let cutoff = Self.historyCutoff()
        let prunedSessions = completedSessions.filter { $0.completedAt >= cutoff }
        if prunedSessions.count != completedSessions.count {
            completedSessions = prunedSessions
            persistCompletedSessions()
        }
        let prunedDecades = completedDecades.filter { $0.completedAt >= cutoff }
        if prunedDecades.count != completedDecades.count {
            completedDecades = prunedDecades
            persistCompletedDecades()
        }
        let cutoffKey = SyncedProgress.dayKey(for: cutoff)
        let prunedPrayerTime = prayerTimeByDay.filter { $0.key >= cutoffKey }
        if prunedPrayerTime.count != prayerTimeByDay.count {
            prayerTimeByDay = prunedPrayerTime
            persistPrayerTime()
        }
    }

    private static func historyCutoff() -> Date {
        let cal = Calendar.current
        guard let cutoffDate = cal.date(byAdding: .day, value: -historyWindowDays, to: Date()) else { return .distantPast }
        return cal.startOfDay(for: cutoffDate)
    }

    private static func pruned(_ days: Set<String>) -> Set<String> {
        let cutoff = SyncedProgress.dayKey(for: historyCutoff())
        return days.filter { SyncedProgress.date(forDayKey: $0) != nil && $0 >= cutoff }
    }

    private func persistHistory() {
        defaults.set(completedDayKeys.sorted(), forKey: historyDayKeysKey)
        defaults.removeObject(forKey: historyKey)
    }

    /// Day keys, migrating the legacy timestamp list once.
    private static func loadHistory(keysKey: String, legacyKey: String, defaults: ProtectedStore) -> Set<String> {
        if let keys = defaults.stringArray(forKey: keysKey) {
            return Set(keys)
        }
        let legacy = defaults.array(forKey: legacyKey) as? [Double] ?? []
        let migrated = migratedDayKeys(fromLegacyDayStarts: legacy)
        defaults.set(migrated.sorted(), forKey: keysKey)
        defaults.removeObject(forKey: legacyKey)
        return migrated
    }

    private func recordCompletedSession(from session: PrayerSession, completedAt: Date) {
        let duration = max(0, session.activeDuration)
        let record = CompletedPrayerSession(
            id: UUID(),
            sessionId: session.id,
            mysterySet: session.mysterySet,
            startedAt: session.startedAt,
            completedAt: completedAt,
            duration: duration,
            intentionId: session.intentionId,
            intentionTitle: session.intentionTitle,
            intentionCategory: session.intentionCategory,
            intentionSourceId: session.intentionSourceId,
            intentionIds: session.intentionIds,
            intentionTitles: session.intentionTitles
        )
        completedSessions.append(record)
        completedSessions.sort { $0.completedAt > $1.completedAt }
        pruneHistory()
        persistCompletedSessions()
    }

    private func persistCompletedSessions() {
        if completedSessions.isEmpty {
            defaults.removeObject(forKey: completedSessionsKey)
        } else if let data = try? JSONEncoder().encode(completedSessions) {
            defaults.set(data, forKey: completedSessionsKey)
        }
    }

    private func persistCompletedDecades() {
        if completedDecades.isEmpty {
            defaults.removeObject(forKey: completedDecadesKey)
        } else if let data = try? JSONEncoder().encode(completedDecades) {
            defaults.set(data, forKey: completedDecadesKey)
        }
    }

    private func recordPrayerTime(_ duration: TimeInterval, at date: Date) {
        let key = SyncedProgress.dayKey(for: date)
        prayerTimeByDay[key, default: 0] += max(0, duration)
        persistPrayerTime()
    }

    private func persistPrayerTime() {
        if prayerTimeByDay.isEmpty {
            defaults.removeObject(forKey: prayerTimeKey)
        } else {
            defaults.set(prayerTimeByDay, forKey: prayerTimeKey)
        }
    }

    private func removePartialDecades(for sessionId: UUID) {
        let before = completedDecades.count
        completedDecades.removeAll { $0.sessionId == sessionId }
        if completedDecades.count != before {
            persistCompletedDecades()
        }
    }

    private static func loadCompletedSessions(key: String, defaults: ProtectedStore) -> [CompletedPrayerSession] {
        guard let data = defaults.data(forKey: key),
              let sessions = try? JSONDecoder().decode([CompletedPrayerSession].self, from: data) else {
            return []
        }
        return sessions.sorted { $0.completedAt > $1.completedAt }
    }

    private static func loadCompletedDecades(key: String, defaults: ProtectedStore) -> [CompletedDecadeSession] {
        guard let data = defaults.data(forKey: key),
              let decades = try? JSONDecoder().decode([CompletedDecadeSession].self, from: data) else {
            return []
        }
        return decades.sorted { $0.completedAt > $1.completedAt }
    }

    private static func loadPrayerTime(key: String, defaults: ProtectedStore) -> [String: TimeInterval] {
        defaults.dictionary(forKey: key) as? [String: TimeInterval] ?? [:]
    }

    /// Clears the in-progress rosary and prayer history (Settings wipe). When signed in,
    /// the reset also reaches the account so other devices don't merge old days back.
    /// Anything "Clear app history" would remove: prayed days, records, milestones or a rosary in progress.
    var hasLocalHistory: Bool {
        !completedDayKeys.isEmpty || !completedSessions.isEmpty || !completedDecades.isEmpty
            || !prayerTimeByDay.isEmpty || !earnedMilestones.isEmpty || session != nil
    }

    func clearHistoryAndData() {
        clearMilestones()
        completedDayKeys = []
        completedSessions = []
        completedDecades = []
        prayerTimeByDay = [:]
        persistHistory()
        persistCompletedSessions()
        persistCompletedDecades()
        persistPrayerTime()
        clearCompletedSets()
        historyResetAt = Date().syncRounded
        session = nil
        onUserChange?(true)
    }

    /// Completed milestones survive history pruning. The archive contains no intention titles.
    var journeyMilestones: JourneyMilestones {
        #if DEBUG
        if DebugHooks.has("-RGDebugSampleMilestones") {
            let today = Calendar.current.startOfDay(for: Date())
            let dates = (0..<12).compactMap { Calendar.current.date(byAdding: .day, value: -$0, to: today) }
            return JourneyMilestones(rosaryDates: dates, prayerDates: dates,
                                     mysteryDates: [MysterySetKind.joyful.rawValue: today],
                                     offeringDates: [IntentionCategory.personal.rawValue: today])
        }
        #endif
        let calendar = Calendar.current
        let recordedDays = Set(completedSessions.map { calendar.startOfDay(for: $0.completedAt).timeIntervalSince1970 })
        let legacy = completedDayStarts.subtracting(recordedDays).map { Date(timeIntervalSince1970: $0) }
        let rosaryDates = completedSessions.map(\.completedAt) + legacy
        var mysteryDates: [String: Date] = [:]
        var offeringDates: [String: Date] = [:]
        for record in completedSessions {
            let key = record.mysterySet.rawValue
            mysteryDates[key] = min(mysteryDates[key] ?? record.completedAt, record.completedAt)
            if PapalIntention.isPapal(record.intentionSourceId) {
                offeringDates["papal"] = min(offeringDates["papal"] ?? record.completedAt, record.completedAt)
            }
            if let category = record.intentionCategory {
                offeringDates[category.rawValue] = min(offeringDates[category.rawValue] ?? record.completedAt, record.completedAt)
            }
        }
        return JourneyMilestones(rosaryDates: rosaryDates,
                                 prayerDates: rosaryDates + completedDecades.map(\.completedAt),
                                 mysteryDates: mysteryDates, offeringDates: offeringDates, awards: earnedMilestones)
    }

    private func preserveMilestones() {
        let calculated = journeyMilestones
        var updated = earnedMilestones
        for item in calculated.items {
            guard let date = item.earnedAt else { continue }
            if updated[item.id] == nil || date < updated[item.id]!.date {
                updated[item.id] = JourneyMilestones.Award(date: date, detail: item.description)
            }
        }
        guard updated != earnedMilestones else { return }
        earnedMilestones = updated
        persistMilestones()
    }

    private func persistMilestones() {
        guard let data = try? JSONEncoder().encode(earnedMilestones) else { return }
        defaults.set(data, forKey: milestoneKey)
        if let milestoneOwner { defaults.set(data, forKey: "\(milestoneKey).\(milestoneOwner)") }
    }

    private func clearMilestones() {
        earnedMilestones = [:]
        defaults.removeObject(forKey: milestoneKey)
        if let milestoneOwner { defaults.removeObject(forKey: "\(milestoneKey).\(milestoneOwner)") }
    }

    private struct LocalJourneyArchive: Codable {
        var sessions: [CompletedPrayerSession]
        var decades: [CompletedDecadeSession]
        var prayerTime: [String: TimeInterval]
        var resetAt: Date?
    }

    /// Switch before applying another account's prayer record. First sign-in adopts device awards.
    func activateMilestoneOwner(_ uid: String) {
        guard milestoneOwner != uid else { return }
        let previous = milestoneOwner
        persistMilestones()
        if let previous {
            let archive = LocalJourneyArchive(sessions: completedSessions, decades: completedDecades,
                                              prayerTime: prayerTimeByDay, resetAt: historyResetAt)
            if let data = try? JSONEncoder().encode(archive) {
                defaults.set(data, forKey: "session.localJourney.\(previous)")
            }
        }
        let archiveKey = "\(milestoneKey).\(uid)"
        if let data = defaults.data(forKey: archiveKey),
           let awards = try? JSONDecoder().decode([String: JourneyMilestones.Award].self, from: data) {
            earnedMilestones = awards
        } else if previous != nil {
            earnedMilestones = [:]
        }
        if let data = defaults.data(forKey: "session.localJourney.\(uid)"),
           let archive = try? JSONDecoder().decode(LocalJourneyArchive.self, from: data) {
            completedSessions = archive.sessions
            completedDecades = archive.decades
            prayerTimeByDay = archive.prayerTime
            historyResetAt = archive.resetAt
        } else if previous != nil {
            completedSessions = []
            completedDecades = []
            prayerTimeByDay = [:]
            historyResetAt = nil
        }
        milestoneOwner = uid
        defaults.set(uid, forKey: milestoneOwnerKey)
        persistMilestones()
        persistCompletedSessions()
        persistCompletedDecades()
        persistPrayerTime()
    }

    // MARK: - Sync

    /// Progress as it is stored in the account.
    var syncedProgress: SyncedProgress {
        SyncedProgress(
            completedDays: completedDayKeys,
            session: session,
            sessionChangedAt: sessionChangedAt,
            historyResetAt: historyResetAt,
            rosaries: completedSessions
        )
    }

    /// Replaces local progress with synced progress without reporting a user change.
    func applySynced(_ progress: SyncedProgress) {
        isApplyingSynced = true
        defer { isApplyingSynced = false }
        if let reset = progress.historyResetAt, reset > (historyResetAt ?? .distantPast) {
            clearMilestones()
            completedSessions.removeAll { $0.completedAt <= reset }
            completedDecades.removeAll { $0.completedAt <= reset }
        }
        completedDayKeys = Self.pruned(progress.completedDays)
        if let rosaries = progress.rosaries {
            // Union by id; this device's record wins a duplicate. Nil (an older copy) adds nothing.
            let known = Set(completedSessions.map(\.id))
            completedSessions += rosaries.filter { !known.contains($0.id) }
            if let reset = progress.historyResetAt {
                completedSessions.removeAll { $0.completedAt <= reset }
            }
            completedSessions.sort { $0.completedAt > $1.completedAt }
        }
        completedSessions = completedSessions.filter {
            completedDayKeys.contains(SyncedProgress.dayKey(for: $0.completedAt))
                || completedDayKeys.contains(SyncedProgress.dayKey(for: $0.startedAt))
        }
        persistHistory()
        persistCompletedSessions()
        persistCompletedDecades()
        persistPrayerTime()
        // Another account's data, or history wiped elsewhere: the device-only set flags
        // no longer apply. Match the credited day, not "today", so an overnight Rosary
        // kept on the evening it started is not cleared by its own sync echo.
        let setDay = completedSetsDay.isEmpty ? SyncedProgress.dayKey(for: Date()) : completedSetsDay
        if !completedDayKeys.contains(setDay) {
            clearCompletedSets()
        }
        preserveMilestones()
        historyResetAt = progress.historyResetAt
        sessionChangedAt = progress.sessionChangedAt
        if var incoming = progress.session, incoming.isResumable {
            // Intentions and Rosary settings come from sync (older account documents are
            // filled in by `SyncedProgress.fillingSessionFields`). The account schema has no
            // intention-category or source field, and no local id, so keep those for the
            // same in-progress Rosary.
            if let local = session,
               incoming.startedAt.syncRounded == local.startedAt.syncRounded,
               incoming.mysterySet == local.mysterySet,
               incoming.intentionId == local.intentionId {
                incoming.id = local.id
                // The account never stores active time or finished decades, so an echo of this
                // Rosary must not reset them (that cut a signed-in Rosary's duration short).
                incoming.activeDuration = max(incoming.activeDuration, local.activeDuration)
                incoming.completedDecades.formUnion(local.completedDecades)
                incoming.lastCompletedDecadeActiveDuration = max(incoming.lastCompletedDecadeActiveDuration,
                                                                  local.lastCompletedDecadeActiveDuration)
                // Never let a shorter account copy drop local intentions.
                if local.intentionIds.count > incoming.intentionIds.count,
                   Array(local.intentionIds.prefix(incoming.intentionIds.count)) == incoming.intentionIds {
                    incoming.intentionIds = local.intentionIds
                    incoming.intentionTitles = local.intentionTitles
                }
                incoming.timingRunningSince = incoming.timingRunningSince ?? local.timingRunningSince
                incoming.timingLastInteraction = incoming.timingLastInteraction ?? local.timingLastInteraction
                incoming.intentionCategory = incoming.intentionCategory ?? local.intentionCategory
                incoming.intentionSourceId = incoming.intentionSourceId ?? local.intentionSourceId
            }
            session = incoming
        } else {
            session = nil
        }
    }

    /// Delete account: wipe everything, including sync timestamps.
    func clearForAccountDeletion() {
        if let milestoneOwner { defaults.removeObject(forKey: "session.localJourney.\(milestoneOwner)") }
        clearMilestones()
        milestoneOwner = nil
        defaults.removeObject(forKey: milestoneOwnerKey)
        isApplyingSynced = true
        defer { isApplyingSynced = false }
        completedDayKeys = []
        completedSessions = []
        completedDecades = []
        prayerTimeByDay = [:]
        persistHistory()
        persistCompletedSessions()
        persistCompletedDecades()
        persistPrayerTime()
        clearCompletedSets()
        session = nil
        sessionChangedAt = .syncNever
        historyResetAt = nil
    }

    private func persist() {
        if let session, let data = try? JSONEncoder().encode(session) {
            defaults.set(data, forKey: key)
        } else {
            defaults.removeObject(forKey: key)
        }
    }

    private static func load(key: String, defaults: ProtectedStore) -> PrayerSession? {
        guard let data = defaults.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(PrayerSession.self, from: data)
    }
}

/// Active time inside the Rosary flow, worked out from wall-clock timestamps rather than a
/// ticking counter. The clock keeps running through screen lock, backgrounding and a relaunch
/// (its anchors are persisted on the session); time is credited from those timestamps whenever
/// the view checkpoints (step changes, autosave, finishing). Rule: each gap after the last
/// step tap counts in full up to `idleLimit` (10 minutes); anything beyond that is treated as
/// an abandoned or paused Rosary and not counted. Leaving the Rosary flow pauses the clock.
struct ActivePrayerClock: Equatable {
    static let idleLimit: TimeInterval = 10 * 60

    private(set) var runningSince: Date?
    private(set) var lastInteraction: Date?

    init(runningSince: Date? = nil, lastInteraction: Date? = nil) {
        self.runningSince = runningSince
        self.lastInteraction = runningSince == nil ? nil : (lastInteraction ?? runningSince)
    }

    var isRunning: Bool { runningSince != nil }

    /// Starts timing (if paused). Coming back to the prayer counts as an interaction.
    mutating func resume(at now: Date) {
        guard runningSince == nil else { return }
        runningSince = now
        lastInteraction = now
    }

    /// A step change or other deliberate action: the idle allowance starts again.
    mutating func touch(at now: Date) {
        guard runningSince != nil else { return }
        lastInteraction = now
    }

    /// A step change: banks the time so far (an over-long gap only up to the cap) and times on
    /// from `now` with a fresh idle allowance. A paused clock stays paused (the view resumes it).
    mutating func step(at now: Date) -> TimeInterval {
        guard isRunning else { return 0 }
        let credited = take(at: now, keepRunning: false)
        resume(at: now)
        return credited
    }

    /// Active seconds since the last take. Keeps running from `now` when `keepRunning`,
    /// otherwise pauses. Never negative, even if the clock moved backwards.
    mutating func take(at now: Date, keepRunning: Bool) -> TimeInterval {
        guard let start = runningSince else { return 0 }
        let idleEnd = (lastInteraction ?? start).addingTimeInterval(Self.idleLimit)
        let end = min(now, idleEnd)
        let credited = max(0, end.timeIntervalSince(start))
        if keepRunning {
            // Never move the anchor past the idle allowance, so an abandoned gap stays capped.
            runningSince = max(min(now, idleEnd), start)
        } else {
            runningSince = nil
            lastInteraction = nil
        }
        return credited.isFinite ? credited : 0
    }
}

/// The prayer flow's timing: start, bank, autosave, and the deferred "replace saved
/// rosary" window. Time counted while `isDetached` (or before a session exists) is
/// held in `pending` and written when the new session starts.
struct PrayerTiming {
    var clock = ActivePrayerClock()
    var pending: TimeInterval = 0
    /// True while a confirmed fresh start is still on its first step: the saved
    /// session is not written, and time is held in `pending`.
    var isDetached = false

    /// A new Rosary that replaces immediately: drop any held time.
    mutating func reset() {
        pending = 0
    }

    /// A new Rosary that has not replaced the saved one yet: fresh clock, nothing written.
    mutating func detach() {
        isDetached = true
        pending = 0
        clock = ActivePrayerClock()
    }

    /// The new Rosary's session now exists: hand it the held time and the clock.
    mutating func attach(to store: SessionStore) {
        guard isDetached else { return }
        isDetached = false
        flushPending(to: store)
        store.updateTimingClock(clock)
    }

    /// Resume: carry on the persisted clock (lock, background or a relaunch mid-Rosary).
    mutating func adoptSavedClock(from store: SessionStore) {
        pending = 0
        isDetached = false
        clock = store.savedTimingClock
    }

    /// Starts timing when a prayer step is on screen and the app is active.
    mutating func startIfNeeded(canTime: Bool, store: SessionStore, at now: Date = Date()) {
        guard !clock.isRunning, canTime else { return }
        clock.resume(at: now)
        if !isDetached { store.updateTimingClock(clock) }
    }

    /// Autosave and backgrounding keep the clock running; leaving the flow pauses it.
    mutating func save(continueTiming: Bool, store: SessionStore, at now: Date = Date()) {
        guard clock.isRunning else { return }
        credit(clock.take(at: now, keepRunning: continueTiming), store: store)
    }

    /// A step change banks the time so far and keeps the clock running with a fresh idle
    /// allowance; if it was paused, it starts (when `canTime`).
    mutating func stepChange(canTime: Bool, store: SessionStore, at now: Date = Date()) {
        if clock.isRunning {
            credit(clock.step(at: now), store: store)
        } else {
            startIfNeeded(canTime: canTime, store: store, at: now)
        }
    }

    /// Persists the current anchors on the session. No-op while detached, so a
    /// still-saved Rosary is not paused or rewritten.
    mutating func persist(to store: SessionStore) {
        guard !isDetached else { return }
        store.updateTimingClock(clock)
    }

    /// Writes held time once the new session exists.
    mutating func flushPending(to store: SessionStore, at now: Date = Date()) {
        guard !isDetached, pending > 0, store.session != nil else { return }
        store.addActivePrayerTime(pending, at: now)
        pending = 0
    }

    private mutating func credit(_ duration: TimeInterval, store: SessionStore) {
        if isDetached {
            pending += duration
            return
        }
        if store.session != nil {
            store.addActivePrayerTime(duration + pending)
            pending = 0
        } else {
            pending += duration
        }
        store.updateTimingClock(clock)
    }
}


/// When a confirmed fresh start writes the new session (local store and account sync).
enum ReplaceSavedRosary {
    /// Confirming a replace defers the write while the new Rosary is still on
    /// its opening step (index 0). Starting already past that step replaces now.
    static func shouldDeferReplacement(atIndex index: Int) -> Bool {
        index == 0
    }

    /// Any actual sequence advance off the current step also commits.
    static func shouldCommitOnMove(from: Int, to: Int) -> Bool {
        to != from
    }
}

/// Duration display rules for the Rhythm screen. Records saved before active timing could
/// hold zero or wall-clock spans (hours or days); those show no duration instead of nonsense.
enum JourneyDuration {
    /// Longest single Rosary or decade shown as a duration.
    static let longestPlausible: TimeInterval = 3 * 60 * 60
    /// Most prayer time a single day contributes to totals.
    static let longestDay: TimeInterval = 12 * 60 * 60

    static func reliable(_ duration: TimeInterval?) -> TimeInterval? {
        guard let duration, duration.isFinite, duration >= 1, duration <= longestPlausible else { return nil }
        return duration
    }

    static func dayTotal(_ duration: TimeInterval) -> TimeInterval {
        guard duration.isFinite else { return 0 }
        return min(max(0, duration), longestDay)
    }

    /// "Under a minute", "1 min", "18 mins", "1 hr", "1 hr 5 mins".
    static func text(_ duration: TimeInterval) -> String {
        let minutes = Int((duration / 60).rounded())
        if minutes < 1 { return "Under a minute" }
        if minutes < 60 { return minutes == 1 ? "1 min" : "\(minutes) mins" }
        let hours = minutes / 60
        let rest = minutes % 60
        let hourText = hours == 1 ? "1 hr" : "\(hours) hrs"
        guard rest > 0 else { return hourText }
        return "\(hourText) \(rest == 1 ? "1 min" : "\(rest) mins")"
    }
}

/// One prayer on a calendar day in the Rhythm screen.
struct JourneyDayEntry: Identifiable, Equatable {
    enum Kind: Equatable {
        case rosary
        case decade(Int)
        /// A day saved before per-Rosary records: prayed, but no set, time or intentions.
        case recordedDay
    }

    let id: String
    let kind: Kind
    let mysterySet: MysterySetKind?
    let startedAt: Date?
    let completedAt: Date?
    /// Nil when this prayer has no trustworthy duration.
    let duration: TimeInterval?
    let intentionTitles: [String]
}

/// What was prayed on one calendar day, oldest first. A finished Rosary belongs to the day it
/// was started (as on the calendar); a separate decade to the day it was prayed. A prayed day
/// with no Rosary record (saved before per-Rosary history) shows as a recorded day.
enum JourneyDayDetail {
    static func entries(
        dayKey: String,
        sessions: [CompletedPrayerSession],
        decades: [CompletedDecadeSession],
        prayedDayKeys: Set<String>,
        calendar: Calendar = .current
    ) -> [JourneyDayEntry] {
        var result: [JourneyDayEntry] = []
        for session in sessions where SessionStore.creditedDayKey(startedAt: session.startedAt, completedAt: session.completedAt, calendar: calendar) == dayKey {
            result.append(JourneyDayEntry(
                id: "rosary-\(session.id.uuidString)", kind: .rosary, mysterySet: session.mysterySet,
                startedAt: session.startedAt, completedAt: session.completedAt,
                duration: JourneyDuration.reliable(session.duration), intentionTitles: session.allIntentionTitles))
        }
        // Decades of a finished Rosary are part of that Rosary (its duration covers them);
        // only decades of a Rosary that was never finished stand on their own.
        let finishedSessionIds = Set(sessions.compactMap(\.sessionId))
        for decade in decades where !finishedSessionIds.contains(decade.sessionId)
            && SyncedProgress.dayKey(for: decade.completedAt, calendar: calendar) == dayKey {
            result.append(JourneyDayEntry(
                id: "decade-\(decade.id.uuidString)", kind: .decade(decade.decadeNumber), mysterySet: decade.mysterySet,
                startedAt: nil, completedAt: decade.completedAt,
                duration: JourneyDuration.reliable(decade.duration), intentionTitles: decade.allIntentionTitles))
        }
        let hasRosary = result.contains { $0.kind == .rosary }
        if prayedDayKeys.contains(dayKey), !hasRosary {
            result.append(JourneyDayEntry(id: "day-\(dayKey)", kind: .recordedDay, mysterySet: nil,
                                          startedAt: nil, completedAt: nil, duration: nil, intentionTitles: []))
        }
        return result.sorted { lhs, rhs in
            switch (lhs.completedAt, rhs.completedAt) {
            case let (l?, r?): return l != r ? l < r : lhs.id < rhs.id
            case (nil, _?): return true
            case (_?, nil): return false
            case (nil, nil): return lhs.id < rhs.id
            }
        }
    }

    /// Sum of the durations that are known; nil when none are.
    static func totalDuration(_ entries: [JourneyDayEntry]) -> TimeInterval? {
        let known = entries.compactMap(\.duration)
        return known.isEmpty ? nil : known.reduce(0, +)
    }

    /// Locale-aware abbreviated heading, e.g. "Wed, 11 Nov 2026" in en-AU.
    static func heading(_ date: Date, locale: Locale = .current) -> String {
        date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated).year().locale(locale))
    }
}

/// Milestones calculated from the retained prayer record, independent of the visible month.
struct JourneyMilestones {
    enum Category: String, CaseIterable, Identifiable {
        case rosaries = "Rosaries"
        case feasts = "Marian feast days"
        case days = "Days in prayer"
        case mysteries = "Mystery sets"
        case offerings = "Prayer for others"
        var id: String { rawValue }
    }

    struct Award: Codable, Equatable {
        let date: Date
        let detail: String
    }

    struct Item: Identifiable {
        let id: String
        let category: Category
        let title: String
        let description: String
        let symbol: String
        let count: Int
        let target: Int
        let earnedAt: Date?
        var completed: Bool { earnedAt != nil }
        var progress: Double { min(1, Double(count) / Double(target)) }
        var progressText: String { "\(min(count, target)) of \(target)" }
    }

    let items: [Item]
    var earnedCount: Int { items.filter(\.completed).count }
    /// Introductory prayer first, then broader practice and date-specific observances.
    static let categoryOrder: [Category] = [.rosaries, .offerings, .mysteries, .days, .feasts]

    var orderedCategories: [Category] {
        Self.categoryOrder.filter { !isCategoryCompleted($0) }
            + Self.categoryOrder.filter { isCategoryCompleted($0) }
    }

    func isCategoryCompleted(_ category: Category) -> Bool {
        let categoryItems = items.filter { $0.category == category }
        return !categoryItems.isEmpty && categoryItems.allSatisfy(\.completed)
    }

    var preview: [Item] {
        let remaining = items.enumerated().filter { !$0.element.completed }
        func easier(_ lhs: (offset: Int, element: Item), _ rhs: (offset: Int, element: Item)) -> Bool {
            // Feast milestones need a calendar opportunity, rather than only another prayer.
            if (lhs.element.category == .feasts) != (rhs.element.category == .feasts) {
                return lhs.element.category != .feasts
            }
            let left = max(0, lhs.element.target - lhs.element.count)
            let right = max(0, rhs.element.target - rhs.element.count)
            if left != right { return left < right }
            let leftCategory = Self.categoryOrder.firstIndex(of: lhs.element.category)!
            let rightCategory = Self.categoryOrder.firstIndex(of: rhs.element.category)!
            if leftCategory != rightCategory { return leftCategory < rightCategory }
            return lhs.offset < rhs.offset
        }
        let stages: [Range<Double>] = [0..<1.0 / 3, 1.0 / 3..<2.0 / 3, 2.0 / 3..<1]
        let staged = stages.compactMap { stage in
            remaining.filter { $0.element.count > 0 && stage.contains($0.element.progress) }
                .sorted(by: easier).first?.element
        }
        if staged.count == 3 { return staged }
        return remaining.sorted(by: easier).prefix(3).map(\.element)
    }

    init(rosaryDates: [Date], prayerDates: [Date], mysteryDates: [String: Date], offeringDates: [String: Date] = [:], awards: [String: Award] = [:], calendar: Calendar = .current) {
        var result: [Item] = []
        func append(category: Category, dates: [Date], targets: [Int], unit: String, symbol: String, description: String) {
            let ordered = dates.sorted()
            for target in targets {
                let title = target == 1 ? "First \(unit)" : "\(target) \(unit == "Rosary" ? "Rosaries" : "decades")"
                result.append(Item(id: "\(category.id)-\(target)", category: category, title: title,
                                   description: description, symbol: symbol, count: ordered.count, target: target,
                                   earnedAt: ordered.count >= target ? ordered[target - 1] : nil))
            }
        }
        append(category: .rosaries, dates: rosaryDates, targets: [1, 10, 50, 100], unit: "Rosary", symbol: "circle.dotted", description: "Completed Rosaries recorded in your journey.")
        let days = Set(prayerDates.map { calendar.startOfDay(for: $0) }).sorted()
        for target in [7, 30, 54] {
            result.append(Item(id: "days-\(target)", category: .days, title: "\(target) days in prayer",
                               description: "Days with a Rosary or a separate decade. They do not need to be consecutive.",
                               symbol: "calendar", count: days.count, target: target,
                               earnedAt: days.count >= target ? days[target - 1] : nil))
        }
        // Resolve the app's dated feast calendar once per recorded year, including transfers.
        let years = Set(prayerDates.map { LiturgicalCalendar.year(of: $0) })
        var marianDayNames: [Date: String] = [:]
        var rosaryFeastDays: Set<Date> = []
        for year in years {
            for feast in FeastCatalog.dated(in: year, calendar: calendar) where feast.feast.isMarian {
                let day = calendar.startOfDay(for: feast.date)
                marianDayNames[day] = feast.feast.name.english
                if feast.feast.id == "rosary" { rosaryFeastDays.insert(day) }
            }
        }
        var firstPrayerByFeastDay: [Date: Date] = [:]
        for date in prayerDates {
            let day = calendar.startOfDay(for: date)
            guard marianDayNames[day] != nil else { continue }
            firstPrayerByFeastDay[day] = min(firstPrayerByFeastDay[day] ?? date, date)
        }
        let feastPrayers = firstPrayerByFeastDay.values.sorted()
        let firstFeastPrayer = feastPrayers.first
        let firstFeastName = firstFeastPrayer.flatMap { marianDayNames[calendar.startOfDay(for: $0)] }
        result.append(Item(id: "marian-feasts-1", category: .feasts, title: "Prayer on a Marian feast",
                           description: firstFeastName.map { "Reached on \($0)." } ?? "Pray a Rosary or a decade on a Marian feast day.",
                           symbol: "leaf", count: feastPrayers.count, target: 1, earnedAt: firstFeastPrayer))
        let feastRosary = rosaryDates.filter { rosaryFeastDays.contains(calendar.startOfDay(for: $0)) }.min()
        result.append(Item(id: "our-lady-of-the-rosary", category: .feasts, title: "Our Lady of the Rosary",
                           description: "Complete a Rosary on the feast of Our Lady of the Rosary.",
                           symbol: "leaf", count: feastRosary == nil ? 0 : 1, target: 1, earnedAt: feastRosary))
        let sets = ["joyful", "luminous", "sorrowful", "glorious"].compactMap { mysteryDates[$0] }
        result.append(Item(id: "all-mysteries", category: .mysteries, title: "All four mystery sets",
                           description: "Complete a Rosary with each of the Joyful, Luminous, Sorrowful and Glorious Mysteries.",
                           symbol: "sparkles", count: sets.count, target: 4,
                           earnedAt: sets.count == 4 ? sets.max() : nil))
        for (category, id, title, detail, symbol) in [
            ("someone", "rosary-for-another", "A Rosary for someone else", "Complete a Rosary offered for a Someone else intention.", "person.2"),
            ("world", "rosary-for-church", "A Rosary for the Church", "Complete a Rosary offered for a Church & world intention.", "building"),
            ("papal", "rosary-for-pope", "A Rosary for the Pope’s intention", "Complete a Rosary offered for the Holy Father’s monthly intention.", "cross")
        ] {
            let date = offeringDates[category]
            result.append(Item(id: id, category: .offerings, title: title, description: detail,
                               symbol: symbol, count: date == nil ? 0 : 1, target: 1, earnedAt: date))
        }
        items = result.map { item in
            // A saved 100-day award proves the new 54-day threshold was already reached.
            let savedAward = awards[item.id] ?? (item.id == "days-54" ? awards["days-100"] : nil)
            guard let award = savedAward, item.earnedAt == nil || award.date <= item.earnedAt! else { return item }
            return Item(id: item.id, category: item.category, title: item.title, description: award.detail,
                        symbol: item.symbol, count: max(item.count, item.target), target: item.target, earnedAt: award.date)
        }
    }
}
