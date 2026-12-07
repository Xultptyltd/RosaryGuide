package app.rosaryguide.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import app.rosaryguide.core.data.SettingsKeys
import app.rosaryguide.core.data.notify.QuoteAnchorPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

class DataStoreQuoteAnchorPreferences(
    private val dataStore: DataStore<Preferences>,
) : QuoteAnchorPreferences {
    override fun getAnchorDay(): LocalDate? = runBlocking {
        dataStore.data.first()[SettingsKeys.QuoteAnchorDay]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }

    override fun setAnchorDay(day: LocalDate) {
        runBlocking {
            dataStore.edit { it[SettingsKeys.QuoteAnchorDay] = day.toString() }
        }
    }
}
