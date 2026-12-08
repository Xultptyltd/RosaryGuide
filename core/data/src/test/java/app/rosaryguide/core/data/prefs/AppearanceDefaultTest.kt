package app.rosaryguide.core.data.prefs

import app.rosaryguide.core.data.sync.SyncedPreferences
import app.rosaryguide.core.model.AppearancePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS `AppearanceDefaultTests` (f902221): fresh installs start in Dark, synced appearance wins. */
class AppearanceDefaultTest {
    @Test
    fun freshInstallDefaultsToDark() {
        assertEquals(
            AppearancePreference.Dark,
            decideAppearanceDefault(saved = null, resolvedBefore = false, priorUse = false),
        )
        assertFalse(hasPriorUseData(emptyList()))
    }

    @Test
    fun existingSavedValuesAreKept() {
        for (saved in AppearancePreference.entries) {
            assertEquals(saved, decideAppearanceDefault(saved, resolvedBefore = false, priorUse = false))
            assertEquals(saved, decideAppearanceDefault(saved, resolvedBefore = true, priorUse = true))
        }
    }

    @Test
    fun existingUserWithoutSavedAppearanceKeepsSystem() {
        assertTrue(hasPriorUseData(listOf("onboarding.completed")))
        assertTrue(hasPriorUseData(listOf("session.completedPrayerSessions")))
        assertTrue(hasPriorUseData(listOf("settings.streaks.appOpenDays")))
        assertTrue(hasPriorUseData(listOf("session.offerIntentions")))
        assertTrue(hasPriorUseData(listOf("settings.rosaryConfig")))
        assertEquals(
            AppearancePreference.System,
            decideAppearanceDefault(saved = null, resolvedBefore = false, priorUse = true),
        )
    }

    @Test
    fun resolvedBeforeButValueGoneIsDark() {
        // Only the resolved flag is stored: that is not prior use.
        assertFalse(hasPriorUseData(listOf("settings.appearance.defaultResolved")))
        assertEquals(
            AppearancePreference.Dark,
            decideAppearanceDefault(saved = null, resolvedBefore = true, priorUse = false),
        )
    }

    @Test
    fun unrelatedKeysAreNotPriorUse() {
        assertFalse(hasPriorUseData(listOf("auth.provider", "appearance")))
    }

    @Test
    fun syncedAppearanceWinsOverFreshInstallDarkDefault() {
        val local = SyncedPreferences(appearance = AppearancePreference.Dark) // no change time
        val remote = SyncedPreferences(appearance = AppearancePreference.Light, updatedAt = 1_790_000_000_000L)
        val merged = SyncedPreferences.merge(local = local, remote = remote, now = 1_800_000_000_000L)
        assertEquals(AppearancePreference.Light, merged.appearance)
    }

    @Test
    fun syncedSystemWinsOverFreshInstallDarkDefault() {
        val local = SyncedPreferences(appearance = AppearancePreference.Dark)
        val remote = SyncedPreferences(appearance = AppearancePreference.System, updatedAt = 1_790_000_000_000L)
        val merged = SyncedPreferences.merge(local = local, remote = remote, now = 1_800_000_000_000L)
        assertEquals(AppearancePreference.System, merged.appearance)
    }
}
