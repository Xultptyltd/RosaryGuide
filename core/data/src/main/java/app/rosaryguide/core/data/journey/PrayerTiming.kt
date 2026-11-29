package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.session.SessionStore

/**
 * The prayer flow's timing, ported from iOS `PrayView` (startActivePrayerTimerIfNeeded,
 * saveActivePrayerTime, saveActivePrayerTimeForStepChange, creditActivePrayerTime,
 * flushPendingActivePrayerTimeIfNeeded).
 *
 * Timing runs only while a prayer step is on screen and the app is in the foreground; it
 * stops on the Complete screen. Every step change banks the time so far and gives the step
 * a fresh 10-minute idle allowance. Locking or backgrounding banks the time and keeps the
 * clock running (its anchors are saved on the session, so a relaunch carries on timing);
 * leaving the Rosary pauses it. Time counted before a session exists is held and added
 * when the session starts.
 */
class PrayerTiming(
    private val store: SessionStore,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    var clock: ActivePrayerClock = ActivePrayerClock()
        private set

    /** Seconds counted while there was no session yet. */
    var pending: Double = 0.0
        private set

    /**
     * True while a new Rosary has not replaced the saved one yet (replace prompt confirmed,
     * still on its first step). Time is held in [pending] and the saved session is not touched.
     */
    var detached: Boolean = false
        private set

    /** A new Rosary: forget anything held from before. */
    fun reset() {
        pending = 0.0
    }

    /** A new Rosary that has not replaced the saved one yet: fresh clock, nothing written. */
    fun detach() {
        detached = true
        pending = 0.0
        clock = ActivePrayerClock()
    }

    /** The new Rosary's session now exists: hand it the held time and the clock. */
    fun attach() {
        if (!detached) return
        detached = false
        flushPending()
        store.updateTimingClock(clock)
    }

    /** Resume: carry on the persisted clock (lock, background or a relaunch mid-Rosary). */
    fun adoptSavedClock() {
        pending = 0.0
        clock = store.savedTimingClock
    }

    /** iOS `startActivePrayerTimerIfNeeded`. */
    fun startIfNeeded(canTime: Boolean) {
        if (clock.isRunning || !canTime) return
        clock = clock.resume(now())
        if (!detached) store.updateTimingClock(clock)
    }

    /** iOS `saveActivePrayerTime(continueTiming:)`: autosave and backgrounding keep it running. */
    fun save(continueTiming: Boolean) {
        if (!clock.isRunning) return
        val (next, credited) = clock.take(now(), keepRunning = continueTiming)
        clock = next
        credit(credited)
    }

    /** iOS `saveActivePrayerTimeForStepChange`; also used on returning to the foreground. */
    fun stepChange(canTime: Boolean) {
        if (clock.isRunning) {
            val (next, credited) = clock.step(now())
            clock = next
            credit(credited)
        } else {
            startIfNeeded(canTime)
        }
    }

    /** Persists the current anchors on the session. */
    fun persist() {
        if (detached) return
        store.updateTimingClock(clock)
    }

    /** iOS `flushPendingActivePrayerTimeIfNeeded`. */
    fun flushPending() {
        if (detached || pending <= 0 || store.current == null) return
        store.addActivePrayerTime(pending, now())
        pending = 0.0
    }

    private fun credit(duration: Double) {
        if (detached) {
            pending += duration
            return
        }
        if (store.current != null) {
            store.addActivePrayerTime(duration + pending, now())
            pending = 0.0
        } else {
            pending += duration
        }
        store.updateTimingClock(clock)
    }

    companion object {
        /** iOS autosaves the running clock every 10 seconds while the Rosary is open. */
        const val AUTOSAVE_INTERVAL_MS = 10_000L
    }
}
