package app.rosaryguide.core.data.notify

import app.rosaryguide.core.data.catalog.FeastCatalog
import app.rosaryguide.core.data.catalog.QuoteCatalog
import app.rosaryguide.core.model.CompletionQuote
import app.rosaryguide.core.model.Feast
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

enum class ReminderKind { Daily, Feast, Quote }

data class ScheduledReminder(
    val id: Int,
    val kind: ReminderKind,
    val triggerEpochMs: Long,
    val body: String,
    val dayKey: String,
    val title: String = "",
    val payload: ReminderPayload = ReminderPayload(),
)

/**
 * Builds the local reminder schedule, ported from iOS `NotificationService`.
 * Daily uses seven weekday triggers; feast alerts cover up to [FEAST_DAY_LIMIT]
 * upcoming days; quotes, when enabled, take whatever slots remain under [PENDING_LIMIT].
 */
object NotificationPlan {
    /** iOS keeps at most 64 pending local notifications per app. */
    const val PENDING_LIMIT = 64
    const val FEAST_DAY_LIMIT = 30
    /** @deprecated Alias for [FEAST_DAY_LIMIT], kept for existing call sites. */
    const val MAX_FEAST_DAYS = FEAST_DAY_LIMIT
    const val DAILY_WEEKDAY_COUNT = 7
    /** Used when reminder and feast alerts are also enabled: 64 − 7 − 30. */
    const val QUOTE_DAY_LIMIT_WHEN_ALL_ENABLED = PENDING_LIMIT - DAILY_WEEKDAY_COUNT - FEAST_DAY_LIMIT

    const val DAILY_ID_BASE = 100
    const val FEAST_ID_BASE = 200
    const val QUOTE_ID_BASE = 300
    const val REMIND_ME_ID_BASE = 500

    /** Default time for the Sunday quote (7:00 pm local). On until the user turns it off. */
    const val DEFAULT_QUOTE_MINUTES = 19 * 60

    /** UserDefaults / DataStore key for the calendar day that maps to the first quote in the rotation. */
    const val QUOTE_ANCHOR_KEY = "settings.notifications.quoteAnchorDay"

    data class Settings(
        val dailyEnabled: Boolean,
        val dailyMinutes: Int,
        val feastEnabled: Boolean,
        val feastMinutes: Int,
        val quotesEnabled: Boolean = true,
        val quoteMinutes: Int = DEFAULT_QUOTE_MINUTES,
    ) {
        val isEmpty: Boolean get() = !dailyEnabled && !feastEnabled && !quotesEnabled
    }

    fun build(
        settings: Settings,
        now: LocalDateTime,
        zone: ZoneId,
        quoteAnchor: QuoteAnchorPreferences = MapQuoteAnchorPreferences(),
        upcomingFeasts: (LocalDate) -> Map<LocalDate, List<Feast>> = { day ->
            defaultUpcoming(day)
        },
    ): List<ScheduledReminder> {
        val items = mutableListOf<ScheduledReminder>()
        if (settings.dailyEnabled) {
            for (offset in 0 until DAILY_WEEKDAY_COUNT) {
                val day = now.toLocalDate().plusDays(offset.toLong())
                val at = TimeOfDay.atDate(day, settings.dailyMinutes, zone)
                val trigger = if (at.isAfter(now)) at else TimeOfDay.atDate(day.plusDays(7), settings.dailyMinutes, zone)
                items += ScheduledReminder(
                    id = DAILY_ID_BASE + ((day.dayOfWeek.value) % 7),
                    kind = ReminderKind.Daily,
                    triggerEpochMs = trigger.atZone(zone).toInstant().toEpochMilli(),
                    body = ReminderCopy.dailyBody(day.dayOfWeek.value, day),
                    dayKey = trigger.toLocalDate().toString(),
                )
            }
        }
        if (settings.feastEnabled) {
            // iOS: group the next 60 feasts by day, drop days whose alert time has passed,
            // then keep the first 30 days.
            val byDay = upcomingFeasts(now.toLocalDate())
            var index = 0
            for ((day, feasts) in byDay.toSortedMap()) {
                if (index >= FEAST_DAY_LIMIT) break
                if (feasts.isEmpty()) continue
                val at = TimeOfDay.atDate(day, settings.feastMinutes, zone)
                if (!at.isAfter(now)) continue
                items += ScheduledReminder(
                    id = FEAST_ID_BASE + index,
                    kind = ReminderKind.Feast,
                    triggerEpochMs = at.atZone(zone).toInstant().toEpochMilli(),
                    body = ReminderCopy.feastBody(feasts),
                    dayKey = day.toString(),
                    payload = NotificationPayload.feastUserInfo(feasts, day),
                )
                index += 1
            }
        }
        if (settings.quotesEnabled) {
            val remaining = maxOf(0, PENDING_LIMIT - items.size)
            items += quoteReminders(
                minutes = settings.quoteMinutes,
                now = now,
                zone = zone,
                limit = remaining,
                quoteAnchor = quoteAnchor,
            )
        }
        return items
    }

    private fun defaultUpcoming(from: LocalDate): Map<LocalDate, List<Feast>> {
        return FeastCatalog.upcoming(from, limit = FEAST_DAY_LIMIT * 2)
            .groupBy { it.date }
            .mapValues { (_, dated) -> dated.map { it.feast } }
            .toSortedMap()
    }

    /**
     * A one-off feast reminder for the feast-detail “Remind me” action.
     * Uses the same copy and time-of-day as the regular feast-alert plan.
     * If that time has already passed, the reminder fires one minute from [now].
     */
    fun remindMeReminder(
        feast: Feast,
        date: LocalDate,
        minutes: Int,
        now: LocalDateTime,
        zone: ZoneId,
    ): ScheduledReminder {
        var at = TimeOfDay.atDate(date, minutes, zone)
        if (!at.isAfter(now)) {
            at = now.plusMinutes(1)
        }
        return ScheduledReminder(
            id = REMIND_ME_ID_BASE + (abs(feast.id.hashCode()) % 100),
            kind = ReminderKind.Feast,
            triggerEpochMs = at.atZone(zone).toInstant().toEpochMilli(),
            body = ReminderCopy.feastBody(listOf(feast)),
            dayKey = date.toString(),
            payload = NotificationPayload.feastUserInfo(listOf(feast), date),
        )
    }

    // MARK: Sunday quote

    /**
     * Upcoming Sunday fire dates (this Sunday if the time has not passed) for [limit] weeks.
     * [DayOfWeek.SUNDAY] is used regardless of the calendar's first day of week.
     */
    fun quoteFireDates(
        minutes: Int,
        now: LocalDateTime,
        limit: Int,
        zone: ZoneId,
    ): List<LocalDateTime> {
        if (limit <= 0) return emptyList()
        val today = now.toLocalDate()
        val dates = mutableListOf<LocalDateTime>()
        var offset = 0
        // Walk day by day far enough to collect `limit` Sundays after `now`.
        while (dates.size < limit && offset < (limit + 2) * 7) {
            val day = today.plusDays(offset.toLong())
            offset += 1
            if (day.dayOfWeek != DayOfWeek.SUNDAY) continue
            val fire = TimeOfDay.atDate(day, minutes, zone)
            if (fire.isAfter(now)) dates += fire
        }
        return dates
    }

    /**
     * The calendar day used as index 0 of the quote rotation. Stored so rescheduling
     * does not shuffle already-planned days. Created on the first schedule.
     */
    fun quoteAnchorDay(
        firstFire: LocalDateTime,
        prefs: QuoteAnchorPreferences,
    ): LocalDate {
        prefs.getAnchorDay()?.let { return it }
        val anchor = firstFire.toLocalDate()
        prefs.setAnchorDay(anchor)
        return anchor
    }

    /** Rotates through [QuoteCatalog.all] with no repeat until the pool is exhausted, then wraps. */
    fun quote(
        on: LocalDate,
        anchor: LocalDate,
        pool: List<CompletionQuote> = QuoteCatalog.all,
    ): CompletionQuote {
        check(pool.isNotEmpty())
        val days = java.time.temporal.ChronoUnit.DAYS.between(anchor, on).toInt()
        // One quote per Sunday: index by whole weeks from the Sunday anchor.
        val weeks = days / 7
        val index = ((weeks % pool.size) + pool.size) % pool.size
        return pool[index]
    }

    /** Planned quote notifications: fire date and quote, stable across reschedules. */
    fun quoteAssignments(
        minutes: Int,
        now: LocalDateTime,
        limit: Int,
        prefs: QuoteAnchorPreferences,
        zone: ZoneId,
    ): List<Pair<LocalDateTime, CompletionQuote>> {
        val fires = quoteFireDates(minutes, now, limit, zone)
        val first = fires.firstOrNull() ?: return emptyList()
        val anchor = quoteAnchorDay(first, prefs)
        return fires.map { fire -> fire to quote(on = fire.toLocalDate(), anchor = anchor) }
    }

    private fun quoteReminders(
        minutes: Int,
        now: LocalDateTime,
        zone: ZoneId,
        limit: Int,
        quoteAnchor: QuoteAnchorPreferences,
    ): List<ScheduledReminder> {
        return quoteAssignments(minutes, now, limit, quoteAnchor, zone).mapIndexed { index, (fire, item) ->
            ScheduledReminder(
                id = QUOTE_ID_BASE + index,
                kind = ReminderKind.Quote,
                triggerEpochMs = fire.atZone(zone).toInstant().toEpochMilli(),
                title = item.attribution,
                body = item.text,
                dayKey = fire.toLocalDate().toString(),
                payload = NotificationPayload.quoteUserInfo(item.id),
            )
        }
    }
}

/**
 * When pending notifications must be rebuilt, matching iOS `NotificationService.reschedule`:
 * launch, return to the foreground, a new calendar day, and a settings change.
 */
enum class NotificationRebuildTrigger { Launch, Foreground, NewDay, SettingsChange }

object NotificationRebuild {
    fun shouldRebuild(
        trigger: NotificationRebuildTrigger,
        previousDay: LocalDate? = null,
        currentDay: LocalDate? = null,
        previousSettings: NotificationPlan.Settings? = null,
        currentSettings: NotificationPlan.Settings? = null,
    ): Boolean = when (trigger) {
        NotificationRebuildTrigger.Launch, NotificationRebuildTrigger.Foreground -> true
        NotificationRebuildTrigger.NewDay -> previousDay != null && currentDay != null && previousDay != currentDay
        NotificationRebuildTrigger.SettingsChange -> previousSettings != currentSettings
    }
}
