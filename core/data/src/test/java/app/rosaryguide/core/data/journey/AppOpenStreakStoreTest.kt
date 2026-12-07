package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.sync.AccountSync
import app.rosaryguide.core.data.sync.FakeAccountRemote
import app.rosaryguide.core.data.prefs.InMemorySettingsPreferences
import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.session.InMemorySessionPreferences
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.data.sync.InMemoryKeyValueStore
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ported from iOS `AppOpenStreakStoreTests`. */
class AppOpenStreakStoreTest {
    private val zone: ZoneId = ZoneId.of("Australia/Perth")

    private fun date(year: Int, month: Int, day: Int, hour: Int = 9): Long =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun testRecordsOncePerLocalDay() {
        val store = AppOpenStreakStore()
        val morning = date(2026, 12, 7, hour = 8)
        val evening = date(2026, 12, 7, hour = 21)
        store.recordOpen(morning, zone)
        store.recordOpen(evening, zone)
        assertEquals(1, store.dayKeys.value.size)
        assertEquals(1, store.stats(evening, zone).current)
        assertEquals(1, store.stats(evening, zone).best)
    }

    @Test
    fun testConsecutiveOpensBuildACurrentStreak() {
        val store = AppOpenStreakStore()
        for (offset in 0 until 5) {
            store.recordOpen(date(2026, 12, 3 + offset), zone)
        }
        val stats = store.stats(date(2026, 12, 7, hour = 18), zone)
        assertEquals(5, stats.current)
        assertEquals(5, stats.best)
    }

    @Test
    fun testAMissedDayEndsCurrentButKeepsBest() {
        val store = AppOpenStreakStore()
        store.recordOpen(date(2026, 12, 3), zone)
        store.recordOpen(date(2026, 12, 4), zone)
        store.recordOpen(date(2026, 12, 5), zone)
        // Skip the 6th; open again on the 7th.
        store.recordOpen(date(2026, 12, 7), zone)
        val stats = store.stats(date(2026, 12, 7, hour = 10), zone)
        assertEquals(1, stats.current)
        assertEquals(3, stats.best)
    }

    @Test
    fun testClearRemovesStoredDays() {
        val prefs = InMemoryAppOpenStreakPreferences()
        val store = AppOpenStreakStore(prefs)
        store.recordOpen(date(2026, 12, 7), zone)
        store.clear()
        assertTrue(store.dayKeys.value.isEmpty())
        assertEquals(StreakStats.empty, store.stats(date(2026, 12, 7), zone))
        val reloaded = AppOpenStreakStore(prefs)
        assertTrue(reloaded.dayKeys.value.isEmpty())
    }

    @Test
    fun testPersistedDaysReload() {
        val prefs = InMemoryAppOpenStreakPreferences()
        val first = AppOpenStreakStore(prefs)
        first.recordOpen(date(2026, 12, 6), zone)
        first.recordOpen(date(2026, 12, 7), zone)
        val second = AppOpenStreakStore(prefs)
        assertEquals(first.dayKeys.value, second.dayKeys.value)
        assertEquals(2, second.stats(date(2026, 12, 7), zone).current)
    }

    @Test
    fun testClearAppHistoryPathClearsAppOpenDays() {
        val store = AppOpenStreakStore()
        store.recordOpen(date(2026, 12, 7), zone)
        store.clear()
        assertTrue(store.dayKeys.value.isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testAccountDeletionClearsAppOpenDays() {
        val appOpen = AppOpenStreakStore()
        appOpen.recordOpen(date(2026, 12, 7), zone)
        assertEquals(1, appOpen.dayKeys.value.size)
        val scope = TestScope()
        val sync = AccountSync(
            settings = SettingsStore(InMemorySettingsPreferences()),
            session = SessionStore(InMemorySessionPreferences()),
            store = InMemoryKeyValueStore(),
            remote = FakeAccountRemote(),
            scope = scope,
            clock = { date(2026, 12, 7) },
            zone = zone,
            appOpenStreaks = appOpen,
        )
        sync.finishAccountDeletion(null)
        assertTrue(appOpen.dayKeys.value.isEmpty())
        // A second clear is a no-op.
        sync.finishAccountDeletion(null)
        assertTrue(appOpen.dayKeys.value.isEmpty())
    }
}
