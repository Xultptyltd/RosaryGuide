package app.rosaryguide.android

import android.app.Application
import app.rosaryguide.android.di.AppScope
import app.rosaryguide.core.data.auth.AuthStore
import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.sync.AccountSync
import app.rosaryguide.notifications.ReminderEnvironment
import app.rosaryguide.notifications.ReminderScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RosaryGuideAppEntryPoint {
    fun settingsStore(): SettingsStore
    fun reminderScheduler(): ReminderScheduler
    fun authStore(): AuthStore
    fun accountSync(): AccountSync
    @AppScope fun appScope(): CoroutineScope
}

/**
 * Shared application start-up, without @Inject fields, so instrumented tests can
 * use a [dagger.hilt.android.testing.CustomTestApplication] subclass.
 *
 * A Hilt test application does not have a component until [dagger.hilt.android.testing.HiltAndroidRule]
 * runs, so [startAppServices] is skipped in [onCreate] there and called from the test after inject.
 */
open class RosaryGuideAppBase : Application() {
    private var started = false

    override fun onCreate() {
        super.onCreate()
        if (isHiltTestApplication()) return
        // Before any Firestore or Auth call so their requests carry App Check tokens.
        AppCheckInstaller.install(this)
        startAppServices()
    }

    fun startAppServices() {
        if (started) return
        started = true
        val entry = EntryPointAccessors.fromApplication(this, RosaryGuideAppEntryPoint::class.java)
        val settingsStore = entry.settingsStore()
        val reminderScheduler = entry.reminderScheduler()
        val authStore = entry.authStore()
        val accountSync = entry.accountSync()
        val appScope = entry.appScope()
        ReminderEnvironment.reschedule = {
            reminderScheduler.reschedule(settingsStore.current)
        }
        reminderScheduler.ensureChannel()
        reminderScheduler.reschedule(settingsStore.current)
        // Signing in turns sync on for that account; signing out keeps the data on this device
        // and stops syncing (iOS `.onChange(of: auth.userID)`).
        appScope.launch {
            authStore.state.map { it.userId }.distinctUntilChanged().collect { accountSync.configureSync(it) }
        }
    }

    /**
     * Detects the generated CustomTestApplication without referencing Hilt test types
     * that are not on the production classpath.
     */
    private fun isHiltTestApplication(): Boolean =
        javaClass.interfaces.any {
            it.name == "dagger.hilt.android.internal.testing.TestApplicationComponentManagerHolder"
        }
}

@HiltAndroidApp
class RosaryGuideApplication : RosaryGuideAppBase()
