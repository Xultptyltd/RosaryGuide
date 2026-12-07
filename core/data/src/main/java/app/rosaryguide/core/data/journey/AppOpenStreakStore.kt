package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.sync.SyncedProgress
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Days the app was opened, stored on this device only. Not synced (that would
 * need a Firestore rules change). Current and best are derived from the stored
 * day keys the same way as the Rosary streak.
 *
 * Port of iOS `AppOpenStreakStore`. The iOS key is `settings.streaks.appOpenDays`.
 */
class AppOpenStreakStore(
    private val prefs: AppOpenStreakPreferences = InMemoryAppOpenStreakPreferences(),
) {
    private val _dayKeys = MutableStateFlow(prefs.load())
    val dayKeys: StateFlow<Set<String>> = _dayKeys.asStateFlow()

    fun stats(nowEpochMs: Long, zone: ZoneId): StreakStats =
        StreakStats.from(_dayKeys.value, nowEpochMs, zone)

    /** Records today's local calendar day on first launch or first foreground of that day. */
    fun recordOpen(nowEpochMs: Long, zone: ZoneId) {
        val key = SyncedProgress.dayKey(nowEpochMs, zone)
        if (key in _dayKeys.value) return
        val next = _dayKeys.value + key
        _dayKeys.value = next
        prefs.save(next)
    }

    fun clear() {
        if (_dayKeys.value.isEmpty()) return
        _dayKeys.value = emptySet()
        prefs.save(emptySet())
    }

    companion object {
        const val DAY_KEYS_KEY = "settings.streaks.appOpenDays"
    }
}

interface AppOpenStreakPreferences {
    fun load(): Set<String>
    fun save(days: Set<String>)
}

class InMemoryAppOpenStreakPreferences(
    initial: Set<String> = emptySet(),
) : AppOpenStreakPreferences {
    var stored: Set<String> = initial.toSet()
        private set

    override fun load(): Set<String> = stored
    override fun save(days: Set<String>) {
        stored = days.toSet()
    }
}
