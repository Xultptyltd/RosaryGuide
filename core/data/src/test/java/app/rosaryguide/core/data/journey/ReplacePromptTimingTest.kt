package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.session.InMemorySessionPreferences
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.model.MysterySetKind
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The "Start a new rosary?" prompt (PrayScreen). Intentional divergence from iOS until iOS ships
 * the same fix (user decision, 30 Nov 2026): the saved Rosary is replaced only once the new one
 * moves past its first step, and cancelling never adds time to it or changes its clock.
 */
class ReplacePromptTimingTest {
    private val zone = ZoneId.of("Australia/Perth")
    private var now = 1_800_000_000_000L
    private val prefs = InMemorySessionPreferences()
    private var store = SessionStore(prefs, zone) { now }

    /** A saved Rosary the user prayed for 5 minutes, then closed (clock paused, step 7). */
    private fun savedRosary(running: Boolean = false) {
        val timing = PrayerTiming(store) { now }
        store.start(MysterySetKind.Sorrowful, nowEpochMs = now)
        timing.reset()
        timing.startIfNeeded(canTime = true)
        repeat(5) { now += 60_000; timing.stepChange(canTime = true) }
        store.updateStep(7)
        if (running) timing.save(continueTiming = true) else timing.save(continueTiming = false)
        timing.persist()
        now += 3_600_000 // an hour later the user opens a new Rosary
        store = SessionStore(prefs, zone) { now }
    }

    @Test fun cancellingThePromptLeavesTheSavedRosaryUntouched() {
        savedRosary()
        val before = store.current!!
        val clockBefore = store.savedTimingClock
        // The prompt is up for 40 s: the screen cannot time, autosave and close run anyway.
        val timing = PrayerTiming(store) { now }
        timing.startIfNeeded(canTime = false)
        now += 10_000; timing.save(continueTiming = true)
        now += 30_000; timing.stepChange(canTime = false)
        timing.save(continueTiming = false) // Cancel = close
        assertEquals(before.activeDuration, store.current!!.activeDuration, 0.0)
        assertEquals(clockBefore, store.savedTimingClock)
        assertEquals(before, store.current)
    }

    @Test fun cancellingKeepsARunningSavedClockRunning() {
        savedRosary(running = true)
        val clockBefore = store.savedTimingClock
        assertTrue(clockBefore.isRunning)
        val timing = PrayerTiming(store) { now }
        timing.startIfNeeded(canTime = false)
        now += 20_000
        timing.save(continueTiming = false)
        assertEquals(clockBefore, store.savedTimingClock)
    }

    @Test fun backingOutOnTheFirstStepKeepsTheSavedRosaryResumable() {
        savedRosary()
        val before = store.current!!
        val timing = PrayerTiming(store) { now }
        // Replace confirmed: the new Rosary times on its first step without a session of its own.
        timing.detach()
        timing.startIfNeeded(canTime = true)
        repeat(3) { now += 10_000; timing.save(continueTiming = true) }
        timing.stepChange(canTime = true)
        timing.save(continueTiming = false) // closes before moving on
        timing.persist()
        assertEquals(before, store.current)
        assertNotNull(store.resumableSession())
        assertEquals(MysterySetKind.Sorrowful, store.resumableSession()!!.mysterySet)
    }

    @Test fun movingPastTheFirstStepReplacesItAndKeepsTheNewTime() {
        savedRosary()
        val timing = PrayerTiming(store) { now }
        timing.detach()
        timing.startIfNeeded(canTime = true)
        now += 30_000
        // Next: the step change banks 30 s, then the new session replaces the saved one.
        timing.stepChange(canTime = true)
        store.start(MysterySetKind.Joyful, nowEpochMs = now)
        timing.attach()
        store.updateStep(1)
        now += 20_000
        timing.stepChange(canTime = true)
        val replaced = store.current!!
        assertEquals(MysterySetKind.Joyful, replaced.mysterySet)
        assertEquals(50.0, replaced.activeDuration, 0.05)
        assertTrue(store.savedTimingClock.isRunning)
        assertFalse(timing.detached)
    }

    @Test fun onlyAnOpeningStepLaunchDefersTheReplacement() {
        assertTrue(ReplacePrompt.defersReplacement(0))
        // "Pray this decade" opens on the decade's mystery: confirming replaces straight away.
        val steps = app.rosaryguide.core.data.sequence.RosarySequenceBuilder.build(
            MysterySetKind.Joyful, app.rosaryguide.core.model.RosaryConfig(),
        )
        val decadeThree = steps.indexOfFirst {
            it.decadeNumber == 3 && it.kind == app.rosaryguide.core.model.RosaryStepKind.MysteryAnnouncement
        }
        assertTrue(decadeThree > 0)
        assertFalse(ReplacePrompt.defersReplacement(decadeThree))
    }
}
