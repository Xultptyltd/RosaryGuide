package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.session.InMemorySessionPreferences
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.data.sync.SyncedProgress
import app.rosaryguide.core.model.MysterySetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Port of iOS `RosaryTimingScenarioTests`, driving the Android [PrayerTiming] the way the
 * prayer screen does (taps, 10 s autosave, lock / background, close, relaunch).
 */
class RosaryTimingScenarioTest {
    private val perth = ZoneId.of("Australia/Perth")

    private class Flow(start: Long, val zone: ZoneId) {
        var now: Long = start
        val prefs = InMemorySessionPreferences()
        var store = SessionStore(prefs, zone) { now }
        var timing = PrayerTiming(store) { now }
        var onCompleteScreen = false

        val recorded: Double get() = store.current?.activeDuration ?: 0.0
        val dayTotal: Double get() = store.prayerTimeByDay.values.sum()
        val firstDuration: Double get() = store.completed.firstOrNull()?.duration ?: 0.0

        fun open() {
            onCompleteScreen = false
            store.start(MysterySetKind.Joyful, nowEpochMs = now)
            timing.reset()
            timing.startIfNeeded(canTime = true)
        }

        fun resumeSaved() {
            onCompleteScreen = false
            timing.adoptSavedClock()
            tap()
        }

        fun read(seconds: Double) {
            var left = seconds
            while (left >= 10) {
                now += 10_000
                left -= 10
                timing.save(continueTiming = true)
            }
            now += (left * 1000).toLong()
        }

        fun tap() {
            if (onCompleteScreen) return
            timing.stepChange(canTime = true)
        }

        fun pray(seconds: Double, steps: Int) {
            repeat(steps) {
                read(seconds / steps)
                tap()
            }
        }

        fun leaveApp(seconds: Double) {
            timing.save(continueTiming = true)
            now += (seconds * 1000).toLong()
        }

        fun returnToApp() = tap()

        fun killAndRelaunch(after: Double) {
            leaveApp(after)
            store = SessionStore(prefs, zone) { now }
            timing = PrayerTiming(store) { now }
            resumeSaved()
        }

        fun close() {
            timing.save(continueTiming = false)
            timing.persist()
        }

        fun finishDecade(n: Int) {
            tap()
            store.recordCompletedDecadeIfNeeded(n, now)
        }

        fun complete() {
            close()
            onCompleteScreen = true
            store.complete(now)
        }
    }

    private val t0 = 1_800_000_000_000L

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 11, day, hour, minute).atZone(perth).toInstant().toEpochMilli()

    private fun near(expected: Double, actual: Double, accuracy: Double = 0.001) =
        assertEquals(expected, actual, accuracy)

    @Test fun steadyTwentyFiveMinuteRosary() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(1_500.0, 80)
        flow.complete()
        near(1_500.0, flow.firstDuration)
        near(1_500.0, flow.dayTotal)
    }

    @Test fun threeMinuteLockMidStepCountsInFull() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(300.0, 15)
        flow.read(30.0)
        flow.leaveApp(180.0)
        flow.returnToApp()
        flow.read(30.0)
        flow.tap()
        near(540.0, flow.recorded)
    }

    @Test fun fifteenMinuteLockIsCappedAtTenAndTimingCarriesOnAfterReturning() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(300.0, 15)
        flow.read(30.0)
        flow.leaveApp(900.0)
        flow.returnToApp()
        flow.read(120.0)
        flow.tap()
        near(300.0 + 600 + 120, flow.recorded)
    }

    @Test fun anotherAppAndBackCounts() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.read(60.0)
        flow.leaveApp(240.0)
        flow.returnToApp()
        flow.pray(60.0, 3)
        near(360.0, flow.recorded)
    }

    @Test fun killedAndRelaunchedMidRosaryCarriesOn() {
        val flow = Flow(at(10, 12), perth)
        flow.open()
        flow.pray(600.0, 30)
        flow.read(20.0)
        flow.killAndRelaunch(120.0)
        near(740.0, flow.recorded)
        flow.pray(600.0, 30)
        flow.complete()
        near(1_340.0, flow.firstDuration)
    }

    @Test fun closedThenResumedAfterMidnightContinues() {
        val flow = Flow(at(10, 22, 30), perth)
        flow.open()
        flow.pray(600.0, 30)
        flow.close()
        assertFalse("Closing pauses the saved clock", flow.store.savedTimingClock.isRunning)
        flow.now = at(11, 2, 0)
        assertTrue(flow.store.current!!.isResumable(flow.now, perth))
        flow.resumeSaved()
        flow.pray(600.0, 30)
        flow.complete()
        near(1_200.0, flow.firstDuration)
        assertTrue("Credited to the evening it began", "2026-11-10" in flow.store.completedDayKeys.value)
    }

    @Test fun savedRosaryNotResumableNextMorning() {
        val flow = Flow(at(10, 21, 0), perth)
        flow.open()
        flow.pray(600.0, 30)
        flow.close()
        assertFalse(flow.store.current!!.isResumable(at(11, 7, 0), perth))
    }

    @Test fun longReadingOnOneStep() {
        val nine = Flow(t0, perth)
        nine.open(); nine.read(540.0); nine.tap()
        near(540.0, nine.recorded)
        val eleven = Flow(t0, perth)
        eleven.open(); eleven.read(660.0); eleven.tap()
        near(600.0, eleven.recorded)
    }

    @Test fun rapidTaps() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(6.0, 20)
        near(6.0, flow.recorded)
    }

    @Test fun goingBackStepsKeepsTiming() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(120.0, 6)
        flow.pray(60.0, 3)
        flow.pray(120.0, 6)
        near(300.0, flow.recorded)
    }

    @Test fun decadeDurations() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(120.0, 7)
        for (decade in 1..5) {
            flow.pray(290.0, 12)
            flow.read(10.0)
            flow.finishDecade(decade)
        }
        val durations = flow.store.completedDecades.sortedBy { it.decade }.map { it.duration ?: -1.0 }
        assertEquals(5, durations.size)
        // Android times in whole milliseconds; iOS in fractions of one.
        near(420.0, durations[0], 0.05)
        durations.drop(1).forEach { near(300.0, it, 0.05) }
        assertTrue("Decades do not mark the day as a prayed day", flow.store.completedDayKeys.value.isEmpty())
    }

    @Test fun closedWithoutFinishingThenStartedFresh() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(300.0, 15)
        flow.close()
        flow.now += 3_600_000
        flow.open()
        near(0.0, flow.recorded)
        flow.pray(1_200.0, 60)
        flow.complete()
        assertEquals(1, flow.store.completed.size)
        near(1_200.0, flow.firstDuration)
        near(1_500.0, flow.dayTotal)
    }

    @Test fun completeScreenIdleIsNotCounted() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(1_500.0, 80)
        flow.complete()
        flow.read(1_200.0)
        flow.leaveApp(600.0)
        flow.returnToApp()
        flow.read(300.0)
        flow.close()
        near(1_500.0, flow.firstDuration)
        near(1_500.0, flow.dayTotal)
    }

    @Test fun crossingMidnight() {
        val flow = Flow(at(10, 23, 50), perth)
        flow.open()
        flow.pray(1_200.0, 60)
        flow.complete()
        near(1_200.0, flow.firstDuration)
        assertTrue("2026-11-10" in flow.store.completedDayKeys.value)
        assertFalse("2026-11-11" in flow.store.completedDayKeys.value)
        near(600.0, flow.store.prayerTimeByDay["2026-11-10"] ?: 0.0, 10.0)
        near(600.0, flow.store.prayerTimeByDay["2026-11-11"] ?: 0.0, 10.0)
        near(1_200.0, flow.dayTotal)
    }

    @Test fun timeZoneChangeMidRosaryDoesNotChangeTheDuration() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(600.0, 30)
        flow.pray(900.0, 50)
        flow.complete()
        near(1_500.0, flow.firstDuration)
        val start = 1_793_976_000_000L // 22:40 in Perth, 01:40 next day in Sydney
        assertNotEquals(
            SyncedProgress.dayKey(start, perth),
            SyncedProgress.dayKey(start, ZoneId.of("Australia/Sydney")),
        )
    }

    @Test fun deviceClockJumpingBackwardsCreditsNothingThenCarriesOn() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(300.0, 15)
        flow.now -= 3_600_000
        flow.tap()
        near(300.0, flow.recorded)
        flow.pray(120.0, 6)
        near(420.0, flow.recorded)
    }

    @Test fun deviceClockJumpingForwardIsCapped() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.pray(300.0, 15)
        flow.now += 7_200_000
        flow.tap()
        near(900.0, flow.recorded)
    }

    @Test fun autosaveAloneDoesNotDoubleCount() {
        val flow = Flow(t0, perth)
        flow.open()
        flow.read(300.0)
        near(300.0, flow.recorded)
        flow.tap()
        flow.tap()
        near(300.0, flow.recorded)
        near(300.0, flow.dayTotal)
    }

    @Test fun syncedCopyOfTheSameRosaryNeitherInflatesNorResets() {
        val flow = Flow(at(10, 12), perth)
        flow.open()
        flow.pray(600.0, 30)
        val echo = flow.store.current!!.copy(
            id = "OTHER",
            activeDuration = 0.0,
            timingRunningSinceEpochMs = null,
            timingLastInteractionEpochMs = null,
        )
        flow.store.applySynced(SyncedProgress(completedDays = emptySet(), session = echo, sessionChangedAt = flow.now), flow.now)
        near(600.0, flow.recorded)
        assertTrue("The local clock survives the echo", flow.store.savedTimingClock.isRunning)
        flow.pray(600.0, 30)
        flow.complete()
        near(1_200.0, flow.firstDuration)
        near(1_200.0, flow.dayTotal)
    }

    @Test fun pendingTimeBeforeTheSessionIsAddedWhenItStarts() {
        var now = t0
        val store = SessionStore(InMemorySessionPreferences(), perth) { now }
        val timing = PrayerTiming(store) { now }
        timing.startIfNeeded(canTime = true)
        now += 30_000
        timing.stepChange(canTime = true)
        near(30.0, timing.pending)
        store.start(MysterySetKind.Joyful, nowEpochMs = now)
        timing.flushPending()
        near(30.0, store.current!!.activeDuration)
    }

    @Test fun finishedSetFollowsTheCreditedDayAcrossMidnight() {
        var now = LocalDateTime.of(2026, 10, 14, 23, 50).atZone(perth).toInstant().toEpochMilli()
        val started = now
        val store = SessionStore(InMemorySessionPreferences(), perth) { now }
        store.start(MysterySetKind.Joyful, nowEpochMs = started)
        val finished = LocalDateTime.of(2026, 10, 15, 0, 10).atZone(perth).toInstant().toEpochMilli()
        now = finished
        store.complete(finished)
        assertTrue("2026-10-14" in store.completedDayKeys.value)
        assertFalse("2026-10-15" in store.completedDayKeys.value)
        assertTrue(store.completedToday(MysterySetKind.Joyful, started))
        assertFalse("The new morning is not already prayed", store.completedToday(MysterySetKind.Joyful, finished))
        store.applySynced(store.syncedProgress(), finished)
        assertTrue("The account echo must not clear the credited day", store.completedToday(MysterySetKind.Joyful, started))
    }
}
