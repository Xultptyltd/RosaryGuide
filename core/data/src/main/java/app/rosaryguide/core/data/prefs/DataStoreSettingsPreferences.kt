package app.rosaryguide.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import app.rosaryguide.core.data.SettingsKeys
import app.rosaryguide.core.data.notify.NotificationPlan
import app.rosaryguide.core.data.notify.TimeOfDay
import app.rosaryguide.core.model.AppIconOption
import app.rosaryguide.core.model.AppearancePreference
import app.rosaryguide.core.model.PrayerLanguage
import app.rosaryguide.core.data.sync.wire
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private fun language(raw: String?): PrayerLanguage? = PrayerLanguage.entries.firstOrNull { it.wire == raw }

class DataStoreSettingsPreferences(
    private val dataStore: DataStore<Preferences>,
) : SettingsPreferences {
    override fun load(): UserSettings = runBlocking {
        val prefs = dataStore.data.first()
        UserSettings(
            appearance = AppearancePreference.entries.firstOrNull {
                it.name.equals(prefs[SettingsKeys.Appearance], ignoreCase = true) ||
                    it.title.equals(prefs[SettingsKeys.Appearance], ignoreCase = true)
            } ?: AppearancePreference.System,
            rosaryConfig = decodeRosaryConfig(prefs[SettingsKeys.RosaryConfig]),
            dailyReminderEnabled = prefs[SettingsKeys.DailyReminder] ?: true,
            dailyReminderMinutes = prefs[SettingsKeys.DailyReminderMinutes] ?: TimeOfDay.DEFAULT_REMINDER_MINUTES,
            feastAlertsEnabled = prefs[SettingsKeys.FeastAlerts] ?: true,
            feastAlertMinutes = prefs[SettingsKeys.FeastAlertMinutes] ?: TimeOfDay.DEFAULT_REMINDER_MINUTES,
            quoteAlertsEnabled = prefs[SettingsKeys.QuoteAlerts] ?: false,
            quoteAlertMinutes = prefs[SettingsKeys.QuoteAlertMinutes] ?: NotificationPlan.DEFAULT_QUOTE_MINUTES,
            appIcon = AppIconOption.fromStorage(prefs[SettingsKeys.AppIcon]),
            lastReviewPromptVersion = prefs[SettingsKeys.ReviewLastPromptedVersion],
            language = language(prefs[SettingsKeys.Language]) ?: PrayerLanguage.English,
            rosaryLanguage = language(prefs[SettingsKeys.RosaryLanguage])
                ?: language(prefs[SettingsKeys.Language]) ?: PrayerLanguage.English,
        )
    }

    override fun save(settings: UserSettings) {
        runBlocking {
            dataStore.edit { prefs ->
                prefs[SettingsKeys.Appearance] = settings.appearance.name.lowercase()
                prefs[SettingsKeys.RosaryConfig] = encodeRosaryConfig(settings.rosaryConfig)
                prefs[SettingsKeys.DailyReminder] = settings.dailyReminderEnabled
                prefs[SettingsKeys.DailyReminderMinutes] = settings.dailyReminderMinutes
                prefs[SettingsKeys.FeastAlerts] = settings.feastAlertsEnabled
                prefs[SettingsKeys.FeastAlertMinutes] = settings.feastAlertMinutes
                prefs[SettingsKeys.QuoteAlerts] = settings.quoteAlertsEnabled
                prefs[SettingsKeys.QuoteAlertMinutes] = settings.quoteAlertMinutes
                prefs[SettingsKeys.AppIcon] = settings.appIcon.storageName
                prefs[SettingsKeys.Language] = settings.language.wire
                prefs[SettingsKeys.RosaryLanguage] = settings.rosaryLanguage.wire
                val version = settings.lastReviewPromptVersion
                if (version == null) prefs.remove(SettingsKeys.ReviewLastPromptedVersion)
                else prefs[SettingsKeys.ReviewLastPromptedVersion] = version
            }
        }
    }
}
