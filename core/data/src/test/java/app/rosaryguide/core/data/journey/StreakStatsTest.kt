package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.session.InMemorySessionPreferences
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.data.sync.SyncedProgress
import app.rosaryguide.core.model.MysterySetKind
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ported from iOS `StreakStatsTests`, plus Android retention and partial-decade cases. */
class StreakStatsTest {
    private val zone: ZoneId = ZoneId.of("Australia/Perth")

    private fun date(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    private fun keys(vararg instants: Long): Set<String> =
        instants.map { SyncedProgress.dayKey(it, zone) }.toSet()

    private fun stats(dayKeys: Set<String>, now: Long, tz: ZoneId = zone): StreakStats =
        StreakStats.from(dayKeys, now, tz)

    @Test
    fun testEmptyIsZero() {
        assertEquals(StreakStats.empty, stats(emptySet(), date(2026, 12, 7)))
    }

    @Test
    fun testMultipleRosariesOnOneDayCountOnce() {
        val monday = date(2026, 12, 7, hour = 8)
        val later = date(2026, 12, 7, hour = 21)
        val dayKeys = keys(monday, later)
        assertEquals(1, dayKeys.size)
        val result = stats(dayKeys, later)
        assertEquals(1, result.current)
        assertEquals(1, result.best)
    }

    @Test
    fun testCurrentUsesTodayWhenTodayIsDone() {
        // Thu 3 – Mon 7 December 2026, today (Monday) is done.
        val days = (0 until 5).map {
            LocalDate.of(2026, 12, 3).plusDays(it.toLong()).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val result = stats(keys(*days.toLongArray()), date(2026, 12, 7, hour = 21))
        assertEquals(5, result.current)
        assertEquals(5, result.best)
    }

    @Test
    fun testCurrentStaysAliveUntilMidnightWhenTodayIsNotDone() {
        // Thu 3 – Sun 6 done; Monday 7 not yet. Current is still 4.
        val days = (0 until 4).map {
            LocalDate.of(2026, 12, 3).plusDays(it.toLong()).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val result = stats(keys(*days.toLongArray()), date(2026, 12, 7, hour = 21))
        assertEquals(4, result.current)
        assertEquals(4, result.best)
    }

    @Test
    fun testCurrentDropsAfterAMissedDay() {
        // Last rosary was Saturday 5; today is Monday 7. The run has ended.
        val result = stats(keys(date(2026, 12, 4), date(2026, 12, 5)), date(2026, 12, 7, hour = 9))
        assertEquals(0, result.current)
        assertEquals(2, result.best)
    }

    @Test
    fun testBestIsTheLongestHistoricalRunAndNeverLessThanCurrent() {
        val older = (0 until 3).map {
            LocalDate.of(2026, 11, 2).plusDays(it.toLong()).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val recent = listOf(date(2026, 12, 5), date(2026, 12, 6))
        val result = stats(keys(*(older + recent).toLongArray()), date(2026, 12, 7, hour = 10))
        assertEquals(2, result.current)
        assertEquals(3, result.best)
        assertTrue(result.best >= result.current)
    }

    @Test
    fun testBestEqualsCurrentWhenTheLiveRunIsTheLongest() {
        val days = (0 until 6).map {
            LocalDate.of(2026, 12, 1).plusDays(it.toLong()).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val result = stats(keys(*days.toLongArray()), date(2026, 12, 7, hour = 8))
        // 1–6 done, today (7) not done: current 6, best 6.
        assertEquals(6, result.current)
        assertEquals(6, result.best)
        assertTrue(result.best >= result.current)
    }

    @Test
    fun testTimeZoneTravelComparesDayKeysNotElapsedHours() {
        val perth = ZoneId.of("Australia/Perth")
        val la = ZoneId.of("America/Los_Angeles")
        val perthEvening = ZonedDateTime.of(2026, 12, 7, 21, 0, 0, 0, perth).toInstant().toEpochMilli()
        val key = SyncedProgress.dayKey(perthEvening, perth)
        assertEquals("2026-12-07", key)

        // A few hours later it is still 6 Dec in Los Angeles. Today there is not "2026-12-07",
        // and yesterday is the 5th, so the current run is no longer live — we do not keep it
        // alive by measuring 24-hour elapsed time from the completion.
        val laMorning = ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, la).toInstant().toEpochMilli()
        val result = StreakStats.from(setOf(key), laMorning, la)
        assertEquals("2026-12-06", SyncedProgress.dayKey(laMorning, la))
        assertEquals(0, result.current)
        assertEquals(1, result.best)
    }

    @Test
    fun testDSTDoesNotBreakConsecutiveCalendarDays() {
        // US spring-forward, 2026: 8 March 02:00 → 03:00. 7 March and 8 March are still
        // consecutive calendar days, even though the interval is not 24 hours.
        val newYork = ZoneId.of("America/New_York")
        val seventh = ZonedDateTime.of(2026, 3, 7, 12, 0, 0, 0, newYork).toInstant().toEpochMilli()
        val eighth = ZonedDateTime.of(2026, 3, 8, 12, 0, 0, 0, newYork).toInstant().toEpochMilli()
        val dayKeys = setOf(
            SyncedProgress.dayKey(seventh, newYork),
            SyncedProgress.dayKey(eighth, newYork),
        )
        val interval = eighth - seventh
        assertNotEquals(24L * 60 * 60 * 1000, interval)
        val result = StreakStats.from(dayKeys, eighth, newYork)
        assertEquals(2, result.current)
        assertEquals(2, result.best)
    }

    @Test
    fun testDayKeysUseTheLocalCalendarOfTheEvent() {
        // Midnight in Perth is still the evening of the 6th in UTC; the key is the local date.
        val midnight = date(2026, 12, 7, hour = 0)
        assertEquals("2026-12-07", SyncedProgress.dayKey(midnight, zone))
    }

    @Test
    fun testDisplayCopyMatchesIos() {
        assertEquals("None yet", StreakStats.empty.displayValue())
        assertEquals("none yet", StreakStats.empty.accessibilityValue())
        val one = StreakStats(current = 1, best = 1)
        assertEquals("1 day now · 1 day best", one.displayValue())
        assertEquals("1 day now, 1 day best", one.accessibilityValue())
        val many = StreakStats(current = 4, best = 12)
        assertEquals("4 days now · 12 days best", many.displayValue())
        assertEquals("4 days now, 12 days best", many.accessibilityValue())
    }

    @Test
    fun testInvalidDayKeysAreIgnoredInBest() {
        val result = stats(setOf("nope", "2026-12-06", "2026-12-07"), date(2026, 12, 7))
        assertEquals(2, result.current)
        assertEquals(2, result.best)
    }

    @Test
    fun testPartialDecadesDoNotCountTowardThePrayerStreak() {
        val now = date(2026, 12, 7, hour = 10)
        val store = SessionStore(
            prefs = InMemorySessionPreferences(),
            zone = zone,
            clock = { now },
        )
        store.start(MysterySetKind.Joyful, nowEpochMs = now)
        store.recordCompletedDecadeIfNeeded(1, now)
        assertTrue(store.completedDayKeys.value.isEmpty())
        assertEquals(1, store.completedDecades.size)
        assertEquals(StreakStats.empty, StreakStats.from(store.completedDayKeys.value, now, zone))
    }

    @Test
    fun testBestUsesOnlyTheRetained366DayWindow() {
        val today = LocalDate.of(2026, 12, 7)
        val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val cutoff = SyncedProgress.cutoffDayKey(now, zone)
        // A 10-day run that ends the day before the retained window.
        val oldEnd = LocalDate.parse(cutoff).minusDays(1)
        val oldRun = (0 until 10).map { oldEnd.minusDays(9L - it).toString() }.toSet()
        val recent = setOf("2026-12-05", "2026-12-06", "2026-12-07")
        val retained = (oldRun + recent).filter { it >= cutoff }.toSet()
        assertTrue(oldRun.none { it in retained })
        val ifKept = StreakStats.from(oldRun + recent, now, zone)
        assertEquals(10, ifKept.best)
        val result = StreakStats.from(retained, now, zone)
        assertEquals(3, result.current)
        assertEquals(3, result.best)
    }

    @Test
    fun testPruneHistoryDropsDaysOutsideTheWindowSoTheyDoNotAffectBest() {
        val today = LocalDate.of(2026, 12, 7)
        val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val cutoff = SyncedProgress.cutoffDayKey(now, zone)
        val oldEnd = LocalDate.parse(cutoff).minusDays(1)
        val oldRun = (0 until 10).map { oldEnd.minusDays(9L - it).toString() }.toSet()
        val recent = setOf("2026-12-05", "2026-12-06")
        val store = SessionStore(
            prefs = InMemorySessionPreferences(dayKeys = oldRun + recent),
            zone = zone,
            clock = { now },
        )
        // complete() prunes after recording today's start day.
        store.start(MysterySetKind.Joyful, nowEpochMs = now)
        store.complete(now)
        val keys = store.completedDayKeys.value
        assertFalse(oldRun.any { it in keys })
        assertTrue("2026-12-07" in keys)
        val result = StreakStats.from(keys, now, zone)
        assertEquals(3, result.current)
        assertEquals(3, result.best)
        assertTrue(result.best >= result.current)
    }

    @Test
    fun testCountsDistinctDaysInTheCurrentYearOnly() {
        val result = StreakStats.completedDaysThisYear(
            setOf("2025-12-31", "2026-01-01", "2026-06-15", "2026-12-07"),
            LocalDate.of(2026, 12, 7),
        )
        assertEquals(3, result)
    }

    @Test
    fun testIncludesTodayAndExcludesFutureDays() {
        val result = StreakStats.completedDaysThisYear(
            setOf("2026-12-06", "2026-12-07", "2026-12-08"),
            LocalDate.of(2026, 12, 7),
        )
        assertEquals(2, result)
    }

    @Test
    fun testYearBoundaryResetsOnNewYearsDay() {
        val keys = setOf("2025-12-31", "2026-01-01")
        assertEquals(1, StreakStats.completedDaysThisYear(keys, LocalDate.of(2025, 12, 31)))
        assertEquals(1, StreakStats.completedDaysThisYear(keys, LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun testInvalidKeysAreIgnoredForYearCount() {
        assertEquals(
            1,
            StreakStats.completedDaysThisYear(setOf("2026-12-07", "not-a-date", "2025-06-01"), LocalDate.of(2026, 12, 7)),
        )
    }

    @Test
    fun testSheetCopy() {
        assertEquals("0 weeks in a row", StreakStats.weeksInARowLabel(0))
        assertEquals("1 week in a row", StreakStats.weeksInARowLabel(1))
        assertEquals("4 weeks in a row", StreakStats.weeksInARowLabel(4))
        assertEquals("0 days praying this year", StreakStats.daysPrayingThisYearLabel(0))
        assertEquals("1 day praying this year", StreakStats.daysPrayingThisYearLabel(1))
        assertEquals("week in a row", StreakStats.weeksInARowPhrase(1))
        assertEquals("weeks in a row", StreakStats.weeksInARowPhrase(7))
        assertEquals("day prayed this year", StreakStats.daysPrayedThisYearPhrase(1))
        assertEquals("days prayed this year", StreakStats.daysPrayedThisYearPhrase(21))
        assertEquals("Best · 1 day", StreakStats.bestDaysLabel(1))
        assertEquals("Best · 4 days", StreakStats.bestDaysLabel(4))
        assertEquals("Prayer streak, none yet", StreakStats.empty.headerAccessibilityLabel())
        assertEquals("Prayer streak, 4 days", StreakStats(4, 12).headerAccessibilityLabel())
        assertEquals("Prayer streak, 1 day", StreakStats(1, 1).headerAccessibilityLabel())
    }
}
