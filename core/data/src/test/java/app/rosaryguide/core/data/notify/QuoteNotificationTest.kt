package app.rosaryguide.core.data.notify

import app.rosaryguide.core.data.catalog.QuoteCatalog
import app.rosaryguide.core.data.prefs.InMemorySettingsPreferences
import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.sync.SyncedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Mirrors iOS `QuoteNotificationTests` from b93d21b. */
class QuoteNotificationTest {
    private val zone: ZoneId = ZoneId.of("Australia/Perth")
    private val prefs = MapQuoteAnchorPreferences()

    private fun date(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): LocalDateTime =
        LocalDateTime.of(year, month, day, hour, minute)

    @Test
    fun defaultQuoteTimeIs7pmAndQuotesStartOff() {
        assertEquals(19 * 60, NotificationPlan.DEFAULT_QUOTE_MINUTES)
        val store = SettingsStore(InMemorySettingsPreferences())
        assertFalse(store.current.quoteAlertsEnabled)
        assertEquals(19 * 60, store.current.quoteAlertMinutes)
        assertFalse(store.current.notificationPlanSettings.quotesEnabled)
    }

    @Test
    fun rotationDoesNotRepeatUntilPoolIsExhausted() {
        val anchor = LocalDate.of(2026, 12, 7)
        val pool = QuoteCatalog.all
        assertTrue(pool.size >= 2)
        assertEquals(14, pool.size)
        val firstCycle = (0 until pool.size).map { offset ->
            NotificationPlan.quote(on = anchor.plusDays(offset.toLong()), anchor = anchor).id
        }
        assertEquals(pool.size, firstCycle.toSet().size)
        val next = anchor.plusDays(pool.size.toLong())
        assertEquals(firstCycle[0], NotificationPlan.quote(on = next, anchor = anchor).id)
    }

    @Test
    fun assignmentsAreStableAcrossReschedule() {
        val now = date(2026, 12, 7, hour = 12)
        val first = NotificationPlan.quoteAssignments(
            minutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            now = now,
            limit = 14,
            prefs = prefs,
            zone = zone,
        )
        val second = NotificationPlan.quoteAssignments(
            minutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            now = now,
            limit = 14,
            prefs = prefs,
            zone = zone,
        )
        assertEquals(first.map { it.second.id }, second.map { it.second.id })
        assertEquals(first.map { it.first }, second.map { it.first })
        assertEquals(14, first.size)
        // First fire is 7:00 pm today, since noon has already passed the morning but not 19:00.
        assertEquals(19, first[0].first.hour)
        assertEquals(7, first[0].first.dayOfMonth)
    }

    @Test
    fun quoteBudgetLeavesRoomForReminderAndFeasts() {
        assertEquals(64, NotificationPlan.PENDING_LIMIT)
        assertEquals(7, NotificationPlan.DAILY_WEEKDAY_COUNT)
        assertEquals(30, NotificationPlan.FEAST_DAY_LIMIT)
        assertEquals(27, NotificationPlan.QUOTE_DAY_LIMIT_WHEN_ALL_ENABLED)
        assertEquals(
            NotificationPlan.PENDING_LIMIT,
            NotificationPlan.DAILY_WEEKDAY_COUNT
                + NotificationPlan.FEAST_DAY_LIMIT
                + NotificationPlan.QUOTE_DAY_LIMIT_WHEN_ALL_ENABLED,
        )

        val now = date(2026, 12, 7, hour = 12)
        val assignments = NotificationPlan.quoteAssignments(
            minutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            now = now,
            limit = NotificationPlan.QUOTE_DAY_LIMIT_WHEN_ALL_ENABLED,
            prefs = prefs,
            zone = zone,
        )
        assertEquals(27, assignments.size)
    }

    @Test
    fun todaysQuoteIsSkippedOnceTheTimeHasPassed() {
        val now = date(2026, 12, 7, hour = 19, minute = 1)
        val fires = NotificationPlan.quoteFireDates(
            minutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            now = now,
            limit = 3,
            zone = zone,
        )
        assertEquals(3, fires.size)
        assertEquals(8, fires[0].dayOfMonth)
        assertEquals(19, fires[0].hour)
    }

    @Test
    fun titleIsAttributionAndBodyIsTheQuote() {
        val now = date(2026, 12, 7, hour = 12)
        val plan = NotificationPlan.build(
            NotificationPlan.Settings(
                dailyEnabled = false,
                dailyMinutes = TimeOfDay.DEFAULT_REMINDER_MINUTES,
                feastEnabled = false,
                feastMinutes = TimeOfDay.DEFAULT_REMINDER_MINUTES,
                quotesEnabled = true,
                quoteMinutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            ),
            now,
            zone,
            quoteAnchor = prefs,
        )
        val first = plan.first()
        val expected = NotificationPlan.quote(on = first.triggerAt(zone).toLocalDate(), anchor = LocalDate.of(2026, 12, 7))
        assertEquals(ReminderKind.Quote, first.kind)
        assertEquals(expected.attribution, first.title)
        assertEquals(expected.text, first.body)
        assertEquals(expected.id, first.payload.quoteId)
    }

    @Test
    fun quoteSettingsAreNotSynced() {
        val names = SyncedPreferences.Field.entries.map { it.key }.toSet()
        assertFalse(names.contains("quoteAlertsEnabled"))
        assertFalse(names.contains("quoteAlertMinutes"))
        val encoded = SyncedPreferences().firestoreData().keys
        assertFalse(encoded.contains("quoteAlertsEnabled"))
        assertFalse(encoded.contains("quoteAlertMinutes"))
    }

    private fun ScheduledReminder.triggerAt(zone: ZoneId): LocalDateTime =
        java.time.Instant.ofEpochMilli(triggerEpochMs).atZone(zone).toLocalDateTime()
}
