package app.rosaryguide.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import app.rosaryguide.core.data.SettingsKeys
import app.rosaryguide.core.data.journey.AppOpenStreakPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Device-only persistence for [app.rosaryguide.core.data.journey.AppOpenStreakStore],
 * under the iOS key `settings.streaks.appOpenDays`.
 */
class DataStoreAppOpenStreakPreferences(
    private val dataStore: DataStore<Preferences>,
) : AppOpenStreakPreferences {
    override fun load(): Set<String> = runBlocking {
        dataStore.data.first()[SettingsKeys.AppOpenDays] ?: emptySet()
    }

    override fun save(days: Set<String>) {
        runBlocking {
            dataStore.edit { prefs ->
                if (days.isEmpty()) prefs.remove(SettingsKeys.AppOpenDays)
                else prefs[SettingsKeys.AppOpenDays] = days
            }
        }
    }
}
