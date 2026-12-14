package app.rosaryguide.core.data.session

import app.rosaryguide.core.data.config.RosaryJson
import app.rosaryguide.core.data.journey.ActivePrayerClock
import app.rosaryguide.core.data.journey.CompletedDecadeSession
import app.rosaryguide.core.data.journey.JourneyAward
import app.rosaryguide.core.data.journey.JourneyDuration
import app.rosaryguide.core.data.journey.JourneyMilestones
import app.rosaryguide.core.data.journey.JourneyState
import app.rosaryguide.core.data.journey.PrayerRhythm
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.PrayerLanguage
import app.rosaryguide.core.model.RosaryConfig
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import app.rosaryguide.core.data.sync.IntentionMerge
import app.rosaryguide.core.data.sync.SyncIds
import app.rosaryguide.core.data.sync.SyncedProgress

interface SessionPreferences {
    fun loadSession(): PrayerSession?
    fun saveSession(session: PrayerSession?)
    fun loadCompletedSessions(): List<CompletedPrayerSession>
    fun saveCompletedSessions(sessions: List<CompletedPrayerSession>)
    fun loadCompletedDayKeys(): Set<String>
    fun saveCompletedDayKeys(keys: Set<String>)
    fun loadIntentions(): List<OfferIntention>
    fun saveIntentions(intentions: List<OfferIntention>)
    fun loadJourneyState(): JourneyState
    fun saveJourneyState(state: JourneyState)
    fun loadSyncStamps(): SessionSyncStamps = SessionSyncStamps()
    fun saveSyncStamps(stamps: SessionSyncStamps) {}
    /** Device-only: mystery sets finished on one credited day (iOS `session.completedSetsToday`). */
    fun loadCompletedSets(): CompletedSetsToday = CompletedSetsToday()
    fun saveCompletedSets(value: CompletedSetsToday) {}
}

/** Mystery sets finished on [day] ("yyyy-MM-dd"). Device-only, never synced. */
@kotlinx.serialization.Serializable
data class CompletedSetsToday(
    val day: String = "",
    val sets: Set<MysterySetKind> = emptySet(),
)

/** Sync times kept with local progress (iOS `session.changedAt` / `session.historyResetAt`). */
@kotlinx.serialization.Serializable
data class SessionSyncStamps(
    /** When the in-progress Rosary was last started, advanced, finished or discarded. */
    val sessionChangedAt: Long = 0L,
    /** Set by "Clear app history"; older days from another device are not merged back. */
    val historyResetAt: Long? = null,
)

/** Device-only Journey record kept per account when accounts switch (iOS `LocalJourneyArchive`). */
@kotlinx.serialization.Serializable
data class LocalJourneyArchive(
    val sessions: List<CompletedPrayerSession> = emptyList(),
    val journey: JourneyState = JourneyState(),
    val historyResetAt: Long? = null,
)

/** Told about user changes, never about data applied from sync. */
interface SessionSyncListener {
    /** [significant] is false for bead-by-bead progress, which need not upload at once. */
    fun progressChanged(significant: Boolean)
    fun intentionsChanged(previous: List<OfferIntention>, current: List<OfferIntention>)
    fun hideIntentionTextChanged(hidden: Boolean)
}

class InMemorySessionPreferences(
    session: PrayerSession? = null,
    completed: List<CompletedPrayerSession> = emptyList(),
    dayKeys: Set<String> = emptySet(),
    intentions: List<OfferIntention> = emptyList(),
    journey: JourneyState = JourneyState(),
) : SessionPreferences {
    private var sessionJson: String? = session?.toJson()
    private var completedJson: String = RosaryJson.encodeToString(
        ListSerializer(CompletedPrayerSession.serializer()),
        completed,
    )
    private var dayKeys: Set<String> = dayKeys
    private var intentionsJson: String = RosaryJson.encodeToString(
        ListSerializer(OfferIntention.serializer()),
        intentions,
    )
    private var journeyState: JourneyState = journey
    private var stamps: SessionSyncStamps = SessionSyncStamps()
    private var completedSets: CompletedSetsToday = CompletedSetsToday()

    override fun loadSession(): PrayerSession? = sessionJson?.let { decodePrayerSession(it) }
    override fun saveSession(session: PrayerSession?) {
        sessionJson = session?.toJson()
    }
    override fun loadCompletedSessions(): List<CompletedPrayerSession> =
        if (completedJson.isBlank()) emptyList()
        else RosaryJson.decodeFromString(ListSerializer(CompletedPrayerSession.serializer()), completedJson)
    override fun saveCompletedSessions(sessions: List<CompletedPrayerSession>) {
        completedJson = RosaryJson.encodeToString(ListSerializer(CompletedPrayerSession.serializer()), sessions)
    }
    override fun loadCompletedDayKeys(): Set<String> = dayKeys
    override fun saveCompletedDayKeys(keys: Set<String>) { dayKeys = keys }
    override fun loadIntentions(): List<OfferIntention> =
        if (intentionsJson.isBlank()) emptyList()
        else RosaryJson.decodeFromString(ListSerializer(OfferIntention.serializer()), intentionsJson)
    override fun saveIntentions(intentions: List<OfferIntention>) {
        intentionsJson = RosaryJson.encodeToString(ListSerializer(OfferIntention.serializer()), intentions)
    }
    override fun loadJourneyState(): JourneyState = journeyState
    override fun saveJourneyState(state: JourneyState) { journeyState = state }
    override fun loadSyncStamps(): SessionSyncStamps = stamps
    override fun saveSyncStamps(stamps: SessionSyncStamps) { this.stamps = stamps }
    override fun loadCompletedSets(): CompletedSetsToday = completedSets
    override fun saveCompletedSets(value: CompletedSetsToday) { completedSets = value }
}

/**
 * In-progress Rosary plus completed history, prayer clock, journey awards and
 * intention CRUD, ported from the persistence surface of iOS `SessionStore`
 * (account sync is M5).
 */
class SessionStore(
    private val prefs: SessionPreferences = InMemorySessionPreferences(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val _session = MutableStateFlow(
        prefs.loadSession()?.normalized()?.takeIf { it.isResumable(clock(), zone) },
    )
    val session: StateFlow<PrayerSession?> = _session.asStateFlow()

    private val _completedSessions = MutableStateFlow(prefs.loadCompletedSessions())
    val completedSessions: StateFlow<List<CompletedPrayerSession>> = _completedSessions.asStateFlow()

    private val _completedDayKeys = MutableStateFlow(prefs.loadCompletedDayKeys())
    val completedDayKeys: StateFlow<Set<String>> = _completedDayKeys.asStateFlow()

    private val _intentions = MutableStateFlow(prefs.loadIntentions())
    val intentions: StateFlow<List<OfferIntention>> = _intentions.asStateFlow()

    private val _journey = MutableStateFlow(prefs.loadJourneyState())
    val journey: StateFlow<JourneyState> = _journey.asStateFlow()

    private var completedSets: CompletedSetsToday = prefs.loadCompletedSets()

    private var stamps: SessionSyncStamps = prefs.loadSyncStamps()
    val syncStamps: SessionSyncStamps get() = stamps

    init {
        if (prefs.loadSession() != null && _session.value == null) prefs.saveSession(null)
        pruneHistory()
    }


    /** Account sync; told about user changes only. */
    var syncListener: SessionSyncListener? = null

    val current: PrayerSession? get() = _session.value
    val completed: List<CompletedPrayerSession> get() = _completedSessions.value
    val completedDecades: List<CompletedDecadeSession> get() = _journey.value.completedDecades
    val prayerTimeByDay: Map<String, Double> get() = _journey.value.prayerTimeByDay
    val hideIntentionText: Boolean get() = _journey.value.hideIntentionText
    val activeIntentions: List<OfferIntention> get() = _intentions.value.filter { !it.isArchived }
    val archivedIntentions: List<OfferIntention> get() = _intentions.value.filter { it.isArchived }

    fun start(
        set: MysterySetKind,
        language: PrayerLanguage = PrayerLanguage.English,
        intentionIds: List<String> = emptyList(),
        intentionTitles: List<String> = emptyList(),
        intentionCategory: IntentionCategory? = null,
        intentionSourceId: String? = null,
        config: RosaryConfig = RosaryConfig.default,
        nowEpochMs: Long = clock(),
    ): PrayerSession {
        val started = PrayerSession.create(
            mysterySet = set,
            stepIndex = 0,
            startedAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
            includeSaintMichael = config.saintMichael,
            language = language,
            intentionIds = intentionIds,
            intentionTitles = intentionTitles,
            intentionCategory = intentionCategory,
            intentionSourceId = intentionSourceId,
            rosaryConfig = config,
        )
        publishSession(started)
        return started
    }

    /** iOS `updateStep`: the place only; time is credited separately ([addActivePrayerTime]). */
    fun updateStep(index: Int, nowEpochMs: Long = clock()) {
        val current = _session.value ?: return
        publishSession(current.copy(stepIndex = index, updatedAtEpochMs = nowEpochMs))
    }

    /** Persists the running clock's anchors so timing survives lock, background and relaunch. */
    fun updateTimingClock(clock: ActivePrayerClock) {
        val current = _session.value ?: return
        if (current.timingRunningSinceEpochMs == clock.runningSinceEpochMs &&
            current.timingLastInteractionEpochMs == clock.lastInteractionEpochMs
        ) return
        publishSession(
            current.copy(
                timingRunningSinceEpochMs = clock.runningSinceEpochMs,
                timingLastInteractionEpochMs = clock.lastInteractionEpochMs,
            ),
        )
    }

    /** The persisted clock of the in-progress Rosary (paused when none). */
    val savedTimingClock: ActivePrayerClock
        get() = ActivePrayerClock.of(
            _session.value?.timingRunningSinceEpochMs,
            _session.value?.timingLastInteractionEpochMs,
        )

    /**
     * Active prayer time: added to the Rosary and to the day it was prayed on
     * (iOS `addActivePrayerTime` / `recordPrayerTime`).
     */
    fun addActivePrayerTime(duration: Double, nowEpochMs: Long = clock()) {
        val clamped = maxOf(0.0, duration)
        val current = _session.value
        if (clamped <= 0 || current == null) return
        val key = SyncedProgress.dayKey(nowEpochMs, zone)
        val times = _journey.value.prayerTimeByDay.toMutableMap()
        times[key] = (times[key] ?: 0.0) + clamped
        publishJourney(_journey.value.copy(prayerTimeByDay = times))
        publishSession(
            current.copy(activeDuration = current.activeDuration + clamped, updatedAtEpochMs = nowEpochMs),
        )
    }

    /** A Rosary worth offering to resume: on the day (or overnight) and past its first moments. */
    fun resumableSession(nowEpochMs: Long = clock()): PrayerSession? {
        val s = _session.value ?: return null
        if (!s.isResumable(nowEpochMs, zone)) return null
        if (s.stepIndex <= 0 && s.activeDuration <= 0 && s.completedDecades.isEmpty()) return null
        return s
    }

    /** True when this mystery set was finished today on this device. Resets the next day. */
    fun completedToday(set: MysterySetKind, nowEpochMs: Long = clock()): Boolean =
        completedSets.day == SyncedProgress.dayKey(nowEpochMs, zone) && set in completedSets.sets

    /** Sets finished on the credited day [completedSetsDay]; device-only. */
    val completedSetsToday: CompletedSetsToday get() = completedSets

    private fun recordCompletedSet(set: MysterySetKind, dayKey: String) {
        val base = if (completedSets.day != dayKey) CompletedSetsToday(day = dayKey) else completedSets
        completedSets = base.copy(sets = base.sets + set)
        prefs.saveCompletedSets(completedSets)
    }

    private fun clearCompletedSets() {
        completedSets = CompletedSetsToday()
        prefs.saveCompletedSets(completedSets)
    }

    fun updateIntentions(
        ids: List<String>,
        titles: List<String>,
        category: IntentionCategory? = null,
        sourceId: String? = null,
        nowEpochMs: Long = clock(),
    ) {
        val current = _session.value ?: return
        publishSession(
            current.copy(
                intentionIds = ids,
                intentionTitles = titles,
                intentionId = ids.firstOrNull(),
                intentionTitle = titles.firstOrNull(),
                intentionCategory = category,
                intentionSourceId = sourceId,
                updatedAtEpochMs = nowEpochMs,
            ).normalized(),
        )
    }

    fun updateRosaryConfig(config: RosaryConfig, nowEpochMs: Long = clock()) {
        val current = _session.value ?: return
        if (current.rosaryConfig == config) return
        publishSession(
            current.copy(rosaryConfig = config, includeSaintMichael = config.saintMichael, updatedAtEpochMs = nowEpochMs),
        )
    }

    /** Resume: the prayer language now in Settings, and the first intention's category / source. */
    fun updateSession(transform: (PrayerSession) -> PrayerSession) {
        val current = _session.value ?: return
        val next = transform(current)
        if (next != current) publishSession(next)
    }

    /**
     * A decade finished inside a Rosary (iOS `recordCompletedDecadeIfNeeded`). Its time is
     * the active time since the last finished decade. A later finished Rosary removes these.
     */
    fun recordCompletedDecadeIfNeeded(decade: Int, nowEpochMs: Long = clock()) {
        val current = _session.value ?: return
        if (decade !in 1..5 || decade in current.completedDecades) return
        val duration = maxOf(0.0, current.activeDuration - current.lastCompletedDecadeActiveDuration)
        val record = CompletedDecadeSession(
            id = SyncIds.newId(),
            sessionId = current.id,
            decade = decade,
            mysterySet = current.mysterySet.name,
            startedAtEpochMs = current.startedAtEpochMs,
            completedAtEpochMs = nowEpochMs,
            duration = duration,
            intentionTitles = current.allIntentionTitles,
        )
        publishJourney(
            _journey.value.copy(
                completedDecades = (_journey.value.completedDecades + record).sortedByDescending { it.completedAtEpochMs },
            ),
        )
        publishSession(
            current.copy(
                completedDecades = current.completedDecades + decade,
                lastCompletedDecadeActiveDuration = current.activeDuration,
                updatedAtEpochMs = nowEpochMs,
            ),
        )
        pruneHistory(nowEpochMs)
    }

    fun removePartialDecades(sessionId: String) {
        publishJourney(
            _journey.value.copy(
                completedDecades = _journey.value.completedDecades.filter { it.sessionId != sessionId },
            ),
        )
    }


    fun clearHistoryAndData() {
        clearCompletedSets()
        publishSession(null)
        _completedSessions.value = emptyList()
        _completedDayKeys.value = emptySet()
        prefs.saveCompletedSessions(emptyList())
        prefs.saveCompletedDayKeys(emptySet())
        publishJourney(app.rosaryguide.core.data.journey.JourneyState(hideIntentionText = _journey.value.hideIntentionText))
        saveStamps(stamps.copy(historyResetAt = clock()))
        syncListener?.progressChanged(true)
        publishIntentions(emptyList())
    }

    /**
     * Finishes the Rosary (iOS `complete`). The time is the active time already credited;
     * the day is the day it was started, so a Rosary across midnight counts for the evening.
     */
    fun complete(nowEpochMs: Long = clock()): CompletedPrayerSession? {
        val current = _session.value
        val creditedDay = SyncedProgress.dayKey(current?.startedAtEpochMs ?: nowEpochMs, zone)
        var record: CompletedPrayerSession? = null
        if (current != null) {
            recordCompletedSet(current.mysterySet, creditedDay)
            removePartialDecades(current.id)
            record = CompletedPrayerSession(
                id = SyncIds.newId(),
                sessionId = current.id,
                mysterySet = current.mysterySet,
                startedAtEpochMs = current.startedAtEpochMs,
                completedAtEpochMs = nowEpochMs,
                duration = maxOf(0.0, current.activeDuration),
                intentionId = current.intentionId,
                intentionTitle = current.intentionTitle,
                intentionCategory = current.intentionCategory,
                intentionSourceId = current.intentionSourceId,
                intentionIds = current.intentionIds,
                intentionTitles = current.intentionTitles,
            )
            _completedSessions.value = (_completedSessions.value + record).sortedByDescending { it.completedAtEpochMs }
            prefs.saveCompletedSessions(_completedSessions.value)
            pruneHistory(nowEpochMs)
        }
        _completedDayKeys.value = _completedDayKeys.value + creditedDay
        prefs.saveCompletedDayKeys(_completedDayKeys.value)
        preserveMilestones()
        publishSession(null)
        return record
    }

    fun discard() {
        publishSession(null)
    }

    fun addIntention(
        title: String,
        note: String? = null,
        category: IntentionCategory = IntentionCategory.Personal,
        accent: IntentionAccent = category.defaultAccent,
        emoji: String? = "🙏",
        pin: Boolean = false,
        sourceId: String? = null,
        expiresAtEpochMs: Long? = null,
        suggestOn: List<String> = emptyList(),
    ): OfferIntention {
        val trimmed = title.trim()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val cleanEmoji = emoji?.trim()?.takeIf { it.isNotEmpty() } ?: "🙏"
        val intention = OfferIntention(
            id = SyncIds.newId(),
            title = trimmed.ifEmpty { "Untitled intention" },
            note = cleanNote,
            category = category,
            accent = accent,
            emoji = cleanEmoji,
            sourceId = sourceId,
            isPinned = pin,
            createdAtEpochMs = clock(),
            expiresAtEpochMs = expiresAtEpochMs,
            suggestOn = suggestOn,
        )
        publishIntentions(listOf(intention) + _intentions.value)
        return _intentions.value.firstOrNull { it.id == intention.id } ?: intention
    }

    fun updateIntention(updated: OfferIntention) {
        publishIntentions(_intentions.value.map { if (it.id == updated.id) updated else it })
    }

    /**
     * A Rosary was offered for this intention (iOS `OfferStore.recordCarry`): counted once per
     * finished Rosary, skipping an expired intention.
     */
    fun recordCarry(id: String, nowEpochMs: Long = clock()) {
        val target = _intentions.value.firstOrNull { it.id == id } ?: return
        if (target.expiresAtEpochMs != null && target.expiresAtEpochMs < nowEpochMs) return
        publishIntentions(
            _intentions.value.map {
                if (it.id == id) it.copy(timesCarried = it.timesCarried + 1, lastCarriedAtEpochMs = nowEpochMs) else it
            },
        )
    }

    fun setPinned(id: String, pinned: Boolean) {
        publishIntentions(_intentions.value.map { if (it.id == id) it.copy(isPinned = pinned) else it })
    }

    fun archiveIntention(id: String, nowEpochMs: Long = clock()) {
        publishIntentions(
            _intentions.value.map {
                if (it.id == id) it.copy(archivedAtEpochMs = nowEpochMs, isPinned = false) else it
            },
        )
    }

    fun unarchiveIntention(id: String) {
        publishIntentions(
            _intentions.value.map {
                if (it.id == id) it.copy(archivedAtEpochMs = null) else it
            },
        )
    }

    fun removeIntention(id: String) {
        publishIntentions(_intentions.value.filterNot { it.id == id })
    }

    fun setHideIntentionText(hidden: Boolean) {
        val changed = _journey.value.hideIntentionText != hidden
        publishJourney(_journey.value.copy(hideIntentionText = hidden))
        if (changed) syncListener?.hideIntentionTextChanged(hidden)
    }

    fun prayedDayStarts(): Set<Long> =
        _completedDayKeys.value.mapNotNull { key ->
            runCatching { LocalDate.parse(key).atStartOfDay(zone).toEpochSecond() }.getOrNull()
        }.toSet()

    fun rhythm(nowEpochMs: Long = clock(), firstWeekday: Int = 2, locale: java.util.Locale = java.util.Locale.forLanguageTag("en-AU")): PrayerRhythm =
        PrayerRhythm.from(
            prayedDayStarts = prayedDayStarts(),
            now = Instant.ofEpochMilli(nowEpochMs),
            zone = zone,
            firstWeekday = firstWeekday,
            locale = locale,
        )

    /**
     * Milestones from the retained record (iOS `journeyMilestones`): Rosaries by the time they
     * were finished, plus prayed days saved before per-Rosary records; separate decades count
     * as prayer days. Earned awards survive pruning.
     */
    fun journeyMilestones(): JourneyMilestones {
        val sessions = _completedSessions.value
        val recordedDays = sessions.map { SyncedProgress.dayKey(it.completedAtEpochMs, zone) }.toSet()
        val legacy = _completedDayKeys.value
            .filter { it !in recordedDays }
            .mapNotNull { key -> runCatching { LocalDate.parse(key).atStartOfDay(zone).toInstant().toEpochMilli() }.getOrNull() }
        val rosaryDates = sessions.map { it.completedAtEpochMs } + legacy
        val mysteryDates = mutableMapOf<String, Long>()
        val offeringDates = mutableMapOf<String, Long>()
        fun earliest(map: MutableMap<String, Long>, key: String, value: Long) {
            map[key] = minOf(map[key] ?: value, value)
        }
        for (record in sessions) {
            earliest(mysteryDates, record.mysterySet.name.lowercase(), record.completedAtEpochMs)
            if (record.intentionSourceId?.startsWith("pope-") == true) {
                earliest(offeringDates, "papal", record.completedAtEpochMs)
            }
            record.intentionCategory?.let { earliest(offeringDates, it.name.lowercase(), record.completedAtEpochMs) }
        }
        return JourneyMilestones.from(
            rosaryDatesEpochMs = rosaryDates,
            prayerDatesEpochMs = rosaryDates + _journey.value.completedDecades.map { it.completedAtEpochMs },
            mysteryDatesEpochMs = mysteryDates,
            offeringDatesEpochMs = offeringDates,
            awards = _journey.value.awards,
            zone = zone,
        )
    }

    /** Keeps each earned milestone at its earliest date (iOS `preserveMilestones`). */
    private fun preserveMilestones() {
        val awards = _journey.value.awards.toMutableMap()
        var changed = false
        for (item in journeyMilestones().items) {
            val earned = item.earnedAtEpochMs ?: continue
            val saved = awards[item.id]
            if (saved == null || earned < saved.dateEpochMs) {
                awards[item.id] = JourneyAward(dateEpochMs = earned, detail = item.description)
                changed = true
            }
        }
        if (changed) publishJourney(_journey.value.copy(awards = awards))
    }

    /**
     * Keeps [SyncedProgress.HISTORY_WINDOW_DAYS] of prayed days, Rosaries, decades and prayer
     * time (iOS `pruneHistory`), after saving any milestone they earned.
     */
    private fun pruneHistory(nowEpochMs: Long = clock()) {
        preserveMilestones()
        val cutoffKey = SyncedProgress.cutoffDayKey(nowEpochMs, zone)
        val cutoff = LocalDate.parse(cutoffKey).atStartOfDay(zone).toInstant().toEpochMilli()
        val days = _completedDayKeys.value.filter { key ->
            runCatching { LocalDate.parse(key) }.isSuccess && key >= cutoffKey
        }.toSet()
        if (days.size != _completedDayKeys.value.size) {
            _completedDayKeys.value = days
            prefs.saveCompletedDayKeys(days)
        }
        val sessions = _completedSessions.value.filter { it.completedAtEpochMs >= cutoff }
        if (sessions.size != _completedSessions.value.size) {
            _completedSessions.value = sessions
            prefs.saveCompletedSessions(sessions)
        }
        val journey = _journey.value
        val decades = journey.completedDecades.filter { it.completedAtEpochMs >= cutoff }
        val times = journey.prayerTimeByDay.filterKeys { it >= cutoffKey }
        if (decades.size != journey.completedDecades.size || times.size != journey.prayerTimeByDay.size) {
            publishJourney(journey.copy(completedDecades = decades, prayerTimeByDay = times))
        }
    }

    private fun publishJourney(state: JourneyState) {
        _journey.value = state
        prefs.saveJourneyState(state)
    }

    private fun publishSession(session: PrayerSession?, fromSync: Boolean = false) {
        val previous = _session.value
        _session.value = session
        prefs.saveSession(session)
        if (fromSync) return
        saveStamps(stamps.copy(sessionChangedAt = clock()))
        // Advancing a bead is frequent; starting, finishing, discarding or changing the
        // intention is what other devices need to hear about promptly.
        val significant = previous?.startedAtEpochMs != session?.startedAtEpochMs ||
            previous?.intentionIds != session?.intentionIds ||
            previous?.intentionTitles != session?.intentionTitles
        syncListener?.progressChanged(significant)
    }

    private fun publishIntentions(next: List<OfferIntention>) {
        val previous = _intentions.value
        val stamped = IntentionMerge.stampingEdits(next, previous, clock())
        _intentions.value = stamped
        prefs.saveIntentions(stamped)
        syncListener?.intentionsChanged(previous, stamped)
    }

    private fun saveStamps(next: SessionSyncStamps) {
        stamps = next
        prefs.saveSyncStamps(next)
    }

    // MARK: - Account sync (iOS SessionStore "Sync")

    /** Progress as it is stored in the account. */
    fun syncedProgress(): SyncedProgress = SyncedProgress(
        completedDays = _completedDayKeys.value,
        session = _session.value,
        sessionChangedAt = stamps.sessionChangedAt,
        historyResetAt = stamps.historyResetAt,
        rosaries = _completedSessions.value,
    )

    /** Replaces local progress with synced progress without reporting a user change. */
    fun applySynced(progress: SyncedProgress, nowEpochMs: Long = clock()) {
        val reset = progress.historyResetAt
        var sessions = _completedSessions.value
        var journey = _journey.value
        if (reset != null && reset > (stamps.historyResetAt ?: Long.MIN_VALUE)) {
            sessions = sessions.filter { it.completedAtEpochMs > reset }
            journey = journey.copy(
                completedDecades = journey.completedDecades.filter { it.completedAtEpochMs > reset },
                awards = emptyMap(),
            )
        }
        val cutoff = SyncedProgress.cutoffDayKey(nowEpochMs, zone)
        val days = progress.completedDays.filter { it >= cutoff }.toSet()
        progress.rosaries?.let { rosaries ->
            // Union by id; this device's record wins a duplicate. Null adds nothing.
            val known = sessions.map { SyncIds.canonical(it.id) }.toSet()
            sessions = sessions + rosaries.filter { SyncIds.canonical(it.id) !in known }
            if (reset != null) sessions = sessions.filter { it.completedAtEpochMs > reset }
            sessions = sessions.sortedByDescending { it.completedAtEpochMs }
        }
        sessions = sessions.filter {
            SyncedProgress.dayKey(it.completedAtEpochMs, zone) in days ||
                SyncedProgress.dayKey(it.startedAtEpochMs, zone) in days
        }
        _completedDayKeys.value = days
        prefs.saveCompletedDayKeys(days)
        _completedSessions.value = sessions
        prefs.saveCompletedSessions(sessions)
        publishJourney(journey)
        // Another account's data, or history wiped elsewhere: the device-only set flags no
        // longer apply. Match the credited day, not "today", so an overnight Rosary kept on the
        // evening it started is not cleared by its own sync echo.
        val setDay = completedSets.day.ifEmpty { SyncedProgress.dayKey(nowEpochMs, zone) }
        if (setDay !in days) clearCompletedSets()
        preserveMilestones()
        saveStamps(SessionSyncStamps(sessionChangedAt = progress.sessionChangedAt, historyResetAt = progress.historyResetAt))

        val incoming = progress.session?.takeIf { it.isResumable(nowEpochMs, zone) }
        if (incoming == null) {
            publishSession(null, fromSync = true)
            return
        }
        val local = _session.value
        var next = incoming
        if (local != null &&
            incoming.startedAtEpochMs == local.startedAtEpochMs &&
            incoming.mysterySet == local.mysterySet &&
            incoming.intentionId?.let(SyncIds::canonical) == local.intentionId?.let(SyncIds::canonical)
        ) {
            // The account never stores active time, finished decades, category or source,
            // so an echo of this Rosary keeps them.
            next = next.copy(
                id = local.id,
                activeDuration = maxOf(incoming.activeDuration, local.activeDuration),
                completedDecades = incoming.completedDecades + local.completedDecades,
                lastCompletedDecadeActiveDuration = maxOf(
                    incoming.lastCompletedDecadeActiveDuration,
                    local.lastCompletedDecadeActiveDuration,
                ),
                timingRunningSinceEpochMs = incoming.timingRunningSinceEpochMs ?: local.timingRunningSinceEpochMs,
                timingLastInteractionEpochMs = incoming.timingLastInteractionEpochMs ?: local.timingLastInteractionEpochMs,
                intentionCategory = incoming.intentionCategory ?: local.intentionCategory,
                intentionSourceId = incoming.intentionSourceId ?: local.intentionSourceId,
            )
            val localIds = local.intentionIds.map(SyncIds::canonical)
            if (localIds.size > next.intentionIds.size && localIds.take(next.intentionIds.size) == next.intentionIds) {
                next = next.copy(intentionIds = local.intentionIds, intentionTitles = local.intentionTitles)
            }
        }
        if (next != local) publishSession(next, fromSync = true)
    }

    /** Replaces the intention list from sync or an account switch, without reporting a change. */
    fun replaceIntentionsFromSync(values: List<OfferIntention>) {
        _intentions.value = values
        prefs.saveIntentions(values)
    }

    /** Upper-cases ids so they address the same account documents as iOS (`UUID.uuidString`). */
    fun canonicalizeIds() {
        val intentions = _intentions.value
        val fixed = intentions.map { it.copy(id = SyncIds.canonical(it.id)) }
        if (fixed != intentions) replaceIntentionsFromSync(fixed)
        val sessions = _completedSessions.value
        val fixedSessions = sessions.map { r ->
            r.copy(
                id = SyncIds.canonical(r.id),
                intentionId = r.intentionId?.let(SyncIds::canonical),
                intentionIds = r.intentionIds?.map(SyncIds::canonical),
            )
        }
        if (fixedSessions != sessions) {
            _completedSessions.value = fixedSessions
            prefs.saveCompletedSessions(fixedSessions)
        }
        _session.value?.let { s ->
            val fixedSession = s.copy(
                intentionIds = s.intentionIds.map(SyncIds::canonical),
                intentionId = s.intentionId?.let(SyncIds::canonical),
            )
            if (fixedSession != s) publishSession(fixedSession, fromSync = true)
        }
    }

    /** This device's Journey record, kept for the account that owned it when accounts switch. */
    fun localJourneyArchive(): LocalJourneyArchive =
        LocalJourneyArchive(sessions = _completedSessions.value, journey = _journey.value, historyResetAt = stamps.historyResetAt)

    /** Swaps in another account's Journey record (or a fresh one), keeping the eye toggle. */
    fun restoreLocalJourney(archive: LocalJourneyArchive?) {
        val value = archive ?: LocalJourneyArchive(journey = JourneyState(hideIntentionText = _journey.value.hideIntentionText))
        _completedSessions.value = value.sessions
        prefs.saveCompletedSessions(value.sessions)
        publishJourney(value.journey.copy(hideIntentionText = _journey.value.hideIntentionText))
        saveStamps(stamps.copy(historyResetAt = value.historyResetAt))
    }

    /** Applies the synced eye toggle without reporting a change. */
    fun applySyncedHideIntentionText(hidden: Boolean) {
        if (_journey.value.hideIntentionText != hidden) publishJourney(_journey.value.copy(hideIntentionText = hidden))
    }

    /**
     * Sign out from Settings (iOS `session.clearForAccountDeletion()`): progress, history,
     * intentions, the in-progress Rosary and sync times leave this device. The eye toggle is a
     * display setting and stays as it is.
     */
    fun clearForSignOut() {
        clearCompletedSets()
        _completedSessions.value = emptyList()
        _completedDayKeys.value = emptySet()
        prefs.saveCompletedSessions(emptyList())
        prefs.saveCompletedDayKeys(emptySet())
        publishJourney(JourneyState(hideIntentionText = _journey.value.hideIntentionText))
        replaceIntentionsFromSync(emptyList())
        publishSession(null, fromSync = true)
        saveStamps(SessionSyncStamps())
    }

    /** Delete account: wipe progress, history, intentions and sync times on this device. */
    fun clearForAccountDeletion() {
        clearCompletedSets()
        _completedSessions.value = emptyList()
        _completedDayKeys.value = emptySet()
        prefs.saveCompletedSessions(emptyList())
        prefs.saveCompletedDayKeys(emptySet())
        publishJourney(JourneyState())
        replaceIntentionsFromSync(emptyList())
        publishSession(null, fromSync = true)
        saveStamps(SessionSyncStamps())
    }
}

fun decodeCompletedSessions(json: String): List<CompletedPrayerSession> =
    RosaryJson.decodeFromString(ListSerializer(CompletedPrayerSession.serializer()), json)
