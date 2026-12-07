package app.rosaryguide.core.data.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Pending notifications are rebuilt on launch, foreground, a new day and a
 * settings change, matching iOS `NotificationService.reschedule`.
 */
class NotificationRebuildTest {
    private val zone = ZoneId.of("Australia/Perth")
    private val off = NotificationPlan.Settings(
        dailyEnabled = false,
        dailyMinutes = TimeOfDay.DEFAULT_REMINDER_MINUTES,
        feastEnabled = false,
        feastMinutes = TimeOfDay.DEFAULT_REMINDER_MINUTES,
        quotesEnabled = false,
    )
    private val quotesOn = off.copy(quotesEnabled = true, quoteMinutes = NotificationPlan.DEFAULT_QUOTE_MINUTES)

    @Test
    fun launchAndForegroundAlwaysRebuild() {
        assertTrue(NotificationRebuild.shouldRebuild(NotificationRebuildTrigger.Launch))
        assertTrue(NotificationRebuild.shouldRebuild(NotificationRebuildTrigger.Foreground))
    }

    @Test
    fun newDayRebuildsAndSameDayDoesNot() {
        val mon = LocalDate.of(2026, 12, 7)
        val tue = LocalDate.of(2026, 12, 8)
        assertTrue(
            NotificationRebuild.shouldRebuild(
                NotificationRebuildTrigger.NewDay,
                previousDay = mon,
                currentDay = tue,
            ),
        )
        assertFalse(
            NotificationRebuild.shouldRebuild(
                NotificationRebuildTrigger.NewDay,
                previousDay = mon,
                currentDay = mon,
            ),
        )
    }

    @Test
    fun settingsChangeRebuildsAndUnchangedDoesNot() {
        assertTrue(
            NotificationRebuild.shouldRebuild(
                NotificationRebuildTrigger.SettingsChange,
                previousSettings = off,
                currentSettings = quotesOn,
            ),
        )
        assertFalse(
            NotificationRebuild.shouldRebuild(
                NotificationRebuildTrigger.SettingsChange,
                previousSettings = quotesOn,
                currentSettings = quotesOn,
            ),
        )
    }

    @Test
    fun newDayDropsAPastQuoteAndKeepsTheAnchor() {
        val prefs = MapQuoteAnchorPreferences()
        val mondayNoon = LocalDateTime.of(2026, 12, 7, 12, 0)
        val first = NotificationPlan.quoteAssignments(
            minutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            now = mondayNoon,
            limit = 3,
            prefs = prefs,
            zone = zone,
        )
        assertEquals(13, first[0].first.dayOfMonth)
        val afterSunday = LocalDateTime.of(2026, 12, 13, 19, 1)
        val second = NotificationPlan.quoteAssignments(
            minutes = NotificationPlan.DEFAULT_QUOTE_MINUTES,
            now = afterSunday,
            limit = 3,
            prefs = prefs,
            zone = zone,
        )
        assertEquals(20, second[0].first.dayOfMonth)
        assertEquals(first[1].second.id, second[0].second.id)
        assertEquals(LocalDate.of(2026, 12, 13), prefs.getAnchorDay())
    }
}
