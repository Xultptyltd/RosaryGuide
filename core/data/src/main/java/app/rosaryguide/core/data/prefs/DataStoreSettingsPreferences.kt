package app.rosaryguide.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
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
        val prefs = dataStore.edit { resolveAppearanceDefault(it) }
        UserSettings(
            appearance = AppearancePreference.entries.first {
                it.name.equals(prefs[SettingsKeys.Appearance], ignoreCase = true) ||
                    it.title.equals(prefs[SettingsKeys.Appearance], ignoreCase = true)
            },
            rosaryConfig = decodeRosaryConfig(prefs[SettingsKeys.RosaryConfig]),
            dailyReminderEnabled = prefs[SettingsKeys.DailyReminder] ?: true,
            dailyReminderMinutes = prefs[SettingsKeys.DailyReminderMinutes] ?: TimeOfDay.DEFAULT_REMINDER_MINUTES,
            feastAlertsEnabled = prefs[SettingsKeys.FeastAlerts] ?: true,
            feastAlertMinutes = prefs[SettingsKeys.FeastAlertMinutes] ?: TimeOfDay.DEFAULT_REMINDER_MINUTES,
            quoteAlertsEnabled = prefs[SettingsKeys.QuoteAlerts] ?: true,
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

/**
 * iOS `SettingsStore.initialAppearance` (f902221). A fresh install starts in Dark. A saved
 * choice (System, Light or Dark) is always kept. "No saved value" alone cannot tell a fresh
 * install from an existing user who never opened Color theme, because the old System default
 * was never written. So, once per device, a missing value on a device that already has app
 * data keeps System (recorded locally, not as a user change), and only a device with no app
 * data gets Dark. This runs inside a DataStore edit, straight on the stored preferences, so
 * nothing tells account sync about it and a signed-in account's synced appearance still wins
 * the merge.
 */
internal fun resolveAppearanceDefault(prefs: MutablePreferences) {
    if (savedAppearance(prefs) != null) return
    val resolvedBefore = prefs[SettingsKeys.AppearanceDefaultResolved] ?: false
    val priorUse = hasPriorUseData(prefs.asMap().keys.map { it.name })
    val resolved = decideAppearanceDefault(saved = null, resolvedBefore = resolvedBefore, priorUse = priorUse)
    prefs[SettingsKeys.AppearanceDefaultResolved] = true
    prefs[SettingsKeys.Appearance] = resolved.name.lowercase()
}

private fun savedAppearance(prefs: Preferences): AppearancePreference? =
    AppearancePreference.entries.firstOrNull {
        it.name.equals(prefs[SettingsKeys.Appearance], ignoreCase = true) ||
            it.title.equals(prefs[SettingsKeys.Appearance], ignoreCase = true)
    }

/** True when this device already ran the app before: onboarding done, prayer progress, app opens, intentions, or any saved setting. */
internal fun hasPriorUseData(keys: Collection<String>): Boolean {
    val exact = setOf("onboarding.completed")
    val prefixes = listOf("session.", "offer.", "settings.", "rosary.", "sync.", "review.")
    return keys.any { key ->
        if (key == SettingsKeys.AppearanceDefaultResolved.name) return@any false
        key in exact || prefixes.any { key.startsWith(it) }
    }
}

/** Pure decision: the appearance to use when nothing valid is saved. */
internal fun decideAppearanceDefault(
    saved: AppearancePreference?,
    resolvedBefore: Boolean,
    priorUse: Boolean,
): AppearancePreference {
    if (saved != null) return saved
    if (resolvedBefore) return AppearancePreference.Dark
    return if (priorUse) AppearancePreference.System else AppearancePreference.Dark
}
