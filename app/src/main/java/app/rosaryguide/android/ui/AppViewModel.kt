package app.rosaryguide.android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rosaryguide.core.data.auth.AuthStore
import app.rosaryguide.core.data.sync.AccountDeletion
import app.rosaryguide.feature.settings.DeleteAccountResult
import app.rosaryguide.android.icons.AppIconController
import app.rosaryguide.android.review.AppReviewPrompter
import app.rosaryguide.core.data.journey.AppOpenStreakStore
import app.rosaryguide.core.data.prefs.AppPreferences
import app.rosaryguide.core.data.catalog.QuotePreferences
import app.rosaryguide.core.data.prefs.SessionFlags
import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.model.AppIconOption
import app.rosaryguide.core.model.DatedFeast
import java.time.ZoneId
import app.rosaryguide.notifications.ReminderScheduler
import android.app.Activity
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@HiltViewModel
class AppViewModel @Inject constructor(
    private val preferences: AppPreferences,
    val auth: AuthStore,
    private val accountDeletion: AccountDeletion,
    private val accountSync: app.rosaryguide.core.data.sync.AccountSync,
    val sessionStore: SessionStore,
    val quotePreferences: QuotePreferences,
    val settingsStore: SettingsStore,
    val appOpenStreakStore: AppOpenStreakStore,
    private val reminderScheduler: ReminderScheduler,
    private val appIconController: AppIconController,
    private val reviewPrompter: AppReviewPrompter,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {
    val flags: StateFlow<SessionFlags> = preferences.flags.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SessionFlags(),
    )

    private companion object {
        const val SIGN_OUT_AUTH_TIMEOUT_MS = 5_000L
    }

    /** While "Account deleted" is showing; its own Done returns to onboarding. */
    private var deletingAccount = false

    init {
        // iOS: a restored session skips onboarding; losing the account (sign-out, expiry)
        // returns to it. See LaunchGate.onboardingAfterUserChange.
        viewModelScope.launch {
            var previous: String? = null
            auth.state.map { it.userId }.distinctUntilChanged().collect { userId ->
                val next = app.rosaryguide.core.data.launch.LaunchGate.onboardingAfterUserChange(
                    previousUserId = previous,
                    userId = userId,
                    interactiveSignIns = auth.interactiveSignIns,
                )
                previous = userId
                if (next == true || (next == false && !deletingAccount)) preferences.setOnboardingCompleted(next)
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferences.setOnboardingCompleted(true) }
    }

    fun markAskedForNotifications() {
        viewModelScope.launch { preferences.setAskedForNotifications(true) }
    }

    /** [onResult] runs with true once Firebase has the Google account (false on cancel or failure). */
    fun signInWithGoogle(onResult: (Boolean) -> Unit = {}) {
        auth.signInWithGoogle { signedIn ->
            if (signedIn) {
                viewModelScope.launch {
                    preferences.setAuth("google", auth.state.value.userId)
                    preferences.setOnboardingCompleted(true)
                }
            }
            onResult(signedIn)
        }
    }

    fun deleteAccount(onResult: (DeleteAccountResult) -> Unit) {
        deletingAccount = true
        viewModelScope.launch {
            val result = when (val outcome = accountDeletion.run()) {
                AccountDeletion.Outcome.Deleted -> DeleteAccountResult.Deleted
                AccountDeletion.Outcome.Cancelled -> DeleteAccountResult.Cancelled
                is AccountDeletion.Outcome.Failed -> DeleteAccountResult.Failed(outcome.message)
            }
            if (result == DeleteAccountResult.Deleted) {
                preferences.setAuth("none", null)
                // iOS 10575f7: also drop caches/temp files and anything already in the shade.
                withContext(Dispatchers.IO) { appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
                runCatching { NotificationManagerCompat.from(appContext).cancelAll() }
                reminderScheduler.reschedule(settingsStore.current)
            } else {
                deletingAccount = false
            }
            onResult(result)
        }
    }

    /** After "Account deleted": back to onboarding, like sign-out. */
    fun finishAccountDeletion() {
        deletingAccount = false
        viewModelScope.launch { preferences.setOnboardingCompleted(false) }
    }

    fun continueAsGuest() {
        auth.continueAsGuest()
        viewModelScope.launch {
            preferences.setAuth("guest", null)
            preferences.setOnboardingCompleted(true)
        }
    }

    fun rescheduleReminders() {
        reminderScheduler.reschedule(settingsStore.current)
    }

    fun setAppIcon(option: AppIconOption) {
        appIconController.pending = null
        settingsStore.setAppIcon(option)
        appIconController.apply(option)
    }

    fun clearAppHistory() {
        sessionStore.clearHistoryAndData()
        appOpenStreakStore.clear()
        settingsStore.resetLocalPreferences()
        reminderScheduler.reschedule(settingsStore.current)
    }

    /** iOS `AppOpenStreakStore.recordOpen` on scene `.active` (first launch and each foreground). */
    fun recordAppOpen(nowEpochMs: Long = System.currentTimeMillis(), zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) {
        appOpenStreakStore.recordOpen(nowEpochMs, zone)
    }

    /**
     * Sign out from Settings, as iOS `signOutAndClearLocalCopy` (5b1ea84): offline edits get up to
     * 3 s to upload, then sign out, then remove that account's intentions, prayer history and
     * synced copies from this device (the cloud copy stays; guest data and settings stay). Back
     * to onboarding, as before.
     */
    fun signOut() {
        viewModelScope.launch {
            val uid = auth.userId
            val uploaded = accountSync.prepareSignOut()
            auth.signOut()
            // The auth-state listener stops syncing (keeping data) when the account goes; wait
            // for the signed-out state, then clear this account's local copy.
            if (uid != null) {
                withTimeoutOrNull(SIGN_OUT_AUTH_TIMEOUT_MS) { auth.state.first { it.userId == null } }
                accountSync.clearLocalCopyAfterSignOut(uid, clearFirestoreCache = uploaded)
            }
            preferences.setOnboardingCompleted(false)
            preferences.setAuth("guest", null)
        }
    }

    fun scheduleFeastReminder(item: DatedFeast, zone: ZoneId = ZoneId.systemDefault()) {
        reminderScheduler.scheduleRemindMe(item.feast, item.date, settingsStore.current, zone)
    }

    fun maybeRequestReview(activity: Activity, versionName: String) {
        val count = sessionStore.completedSessions.value.size
        reviewPrompter.maybePrompt(activity, count, versionName)
    }
}
