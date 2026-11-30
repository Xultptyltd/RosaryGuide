package app.rosaryguide.android

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.rosaryguide.core.data.auth.AuthStore
import app.rosaryguide.core.data.prefs.AppPreferences
import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.android.di.FakeAccountRemote
import app.rosaryguide.android.di.FakeAuthBackend
import app.rosaryguide.core.data.auth.AuthBackend
import app.rosaryguide.core.data.sync.AccountRemote
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Compose UI flows, with Hilt fakes for Auth and Firestore.
 * These tests never reach a real network.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class KeyFlowsInstrumentedTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var sessionStore: SessionStore
    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var authStore: AuthStore
    @Inject lateinit var dataStore: DataStore<Preferences>
    @Inject lateinit var authBackend: AuthBackend
    @Inject lateinit var accountRemote: AccountRemote

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        hiltRule.inject()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        listOf(
            "settings put global animator_duration_scale 0",
            "settings put global transition_animation_scale 0",
            "settings put global window_animation_scale 0",
            "pm grant app.rosaryguide.android android.permission.POST_NOTIFICATIONS",
        ).forEach { automation.executeShellCommand(it).close() }
        resetAppState()
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun onboardingContinueAsGuestReachesToday() {
        launch(
            "skip_splash" to true,
            "force_onboarding" to true,
            "clock_date" to CLOCK_DATE,
        )
        waitFor("Continue")
        clickText("Continue")
        compose.waitForIdle()
        clickText("Continue")
        compose.waitForIdle()
        waitFor("Begin")
        clickText("Begin")
        waitFor("Continue as guest")
        compose.onNodeWithText("Continue with Google").assertExists()
        clickText("Continue as guest")
        waitFor("Pray today's mysteries", timeoutMs = 20_000)
        compose.onNodeWithText("Pray today's mysteries").assertIsDisplayed()
    }

    @Test
    fun tabBarNavigatesToEachRootTab() {
        launchTabs()
        waitFor("Pray today's mysteries")
        clickTab("Learn")
        waitFor("Begin walkthrough")
        compose.onNodeWithText("Introduction to the Rosary").assertExists()
        clickTab("Feasts")
        waitFor("Feasts")
        clickTab("Profile")
        waitFor("What’s on your heart?")
        clickTab("Today")
        waitFor("Pray today's mysteries")
        compose.onNodeWithText("Pray today's mysteries").assertExists()
    }

    @Test
    fun startingARosaryAdvancesThroughBeadsAndMysteries() {
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "open_pray" to true,
            "force_fresh_pray" to true,
            "clock_date" to CLOCK_DATE,
        )
        waitUntil("Continue", "Next", "Amen")
        var sawDecadeOrMystery = false
        var advanced = 0
        for (step in 0 until 80) {
            compose.waitForIdle()
            if (showsText("First decade") || showsText("The Annunciation") || showsText("Second decade")) {
                sawDecadeOrMystery = true
            }
            if (advanced >= 3 && sawDecadeOrMystery) break
            when {
                showsText("Finish") -> break
                showsText("Next") -> clickFirst("Next")
                showsText("Continue") -> clickFirst("Continue")
                showsText("Amen") -> clickFirst("Amen")
                hasDescription("Scroll to continue") -> {
                    // Long prayers hide Next behind the scroll-to-end control.
                    compose.onNodeWithContentDescription("Scroll to continue").performClick()
                    compose.waitForIdle()
                    Thread.sleep(400)
                    waitUntil("Next", "Continue", "Amen", "Finish", timeoutMs = 8_000)
                    continue
                }
                else -> {
                    waitUntilAdvanceControl()
                    when {
                        showsText("Finish") -> break
                        showsText("Next") -> clickFirst("Next")
                        showsText("Continue") -> clickFirst("Continue")
                        showsText("Amen") -> clickFirst("Amen")
                        hasDescription("Scroll to continue") -> {
                            compose.onNodeWithContentDescription("Scroll to continue").performClick()
                            compose.waitForIdle()
                            Thread.sleep(400)
                            continue
                        }
                        else -> error("Rosary walk lost Next/Continue at iteration $step")
                    }
                }
            }
            advanced += 1
            // PrayScreen debounce uses wall-clock 300ms between advances.
            Thread.sleep(350)
        }
        check(advanced >= 3) { "Expected to advance through several beads, only moved $advanced times" }
        check(sawDecadeOrMystery) {
            "Expected a decade or mystery title after advancing $advanced steps"
        }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()
        // Leaving mid-rosary keeps a resumable session, so Today shows
        // "Continue — …" rather than "Pray today's mysteries".
        compose.waitUntil(20_000) {
            showsText("Today's mysteries") ||
                showsText("Pray today's mysteries") ||
                compose.onAllNodesWithText("Continue", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun openingLearnShowsTheWalkthrough() {
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "start_tab" to "learn",
            "clock_date" to CLOCK_DATE,
        )
        waitFor("Begin walkthrough")
        clickText("Begin walkthrough")
        waitFor("What is the Rosary?")
        clickText("Continue")
        waitFor("A moment to reflect")
        compose.onNodeWithContentDescription("Close guide").performClick()
        waitFor("Begin walkthrough")
        compose.onNodeWithText("Introduction to the Rosary").assertExists()
    }

    @Test
    fun guestProfileAndSettingsShowCreateAccountAndHideDelete() {
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "start_tab" to "profile",
            "clock_date" to CLOCK_DATE,
        )
        waitFor("What’s on your heart?")
        compose.onAllNodesWithText("Create account").onFirst().performScrollTo()
        compose.onAllNodesWithText("Create account").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Sign in or create an account to keep your intentions and history safe across devices")
            .assertExists()
        compose.onNodeWithText("Delete account").assertDoesNotExist()

        // As on iOS 26, the gear rides with the large title, so scroll back up first.
        compose.onNodeWithText("What’s on your heart?").performScrollTo()
        compose.waitUntil(15_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Settings"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Settings").performClick()
        waitFor("Color theme")
        // Settings is stacked over Profile, so both guest banners remain in the tree.
        compose.onAllNodesWithText("Create account").onLast().performScrollTo()
        compose.onAllNodesWithText("Create account").onLast().assertIsDisplayed()
        compose.onNodeWithText("Delete account").assertDoesNotExist()
        compose.onNodeWithText("Sign out").assertDoesNotExist()

        compose.onAllNodesWithText("Create account").onLast().performClick()
        compose.waitForIdle()
        waitFor("Continue as guest")
        compose.onNodeWithText("Continue with Google").assertExists()
    }

    @Test
    fun feastDetailOpensAndReturnsOnBack() {
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "start_tab" to "feasts",
            "clock_date" to "2026-11-21",
        )
        waitFor("Presentation of Mary")
        compose.onAllNodesWithText("Presentation of Mary").onFirst().performClick()
        compose.waitForIdle()
        waitFor("Mary is offered in the Temple; a feast of consecration.")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Pray this Rosary")
        compose.onNodeWithText("Pray this Rosary").assertExists()
    }

    @Test
    fun themeTogglePersistsAcrossActivityRecreate() {
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "open_settings" to true,
            "clock_date" to CLOCK_DATE,
        )
        waitFor("Color theme")
        clickText("Color theme")
        waitFor("Dark")
        clickText("Dark")
        compose.waitForIdle()
        compose.onNode(hasText("Color theme") and hasText("Dark")).assertExists()

        val current = scenario ?: error("Activity was not launched")
        current.recreate()
        compose.waitForIdle()
        waitFor("Color theme")
        compose.onNode(hasText("Color theme") and hasText("Dark")).assertIsDisplayed()
    }

    @Test
    fun addingAnIntentionPersistsAcrossRecreate() {
        val title = "For peace in our home"
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "start_tab" to "profile",
            "clock_date" to CLOCK_DATE,
        )
        waitFor("Add intention")
        clickText("Add intention")
        waitFor("For my family")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(title)
        clickText("Save")
        waitFor(title)
        compose.onNodeWithText(title).assertExists()

        val current = scenario ?: error("Activity was not launched")
        current.recreate()
        compose.waitForIdle()
        waitFor(title, timeoutMs = 20_000)
        compose.onNodeWithText(title).assertIsDisplayed()
    }

    /** A saved Sorrowful Rosary at step 7, then the Rosary is opened fresh (Monday = Joyful). */
    /** A saved Sorrowful Rosary at step 7 with an intention and 5 min prayed; its clock optionally still running. */
    private fun openPrayOverSavedRosary(running: Boolean = false): app.rosaryguide.core.data.session.PrayerSession {
        val intention = sessionStore.addIntention("For my family")
        sessionStore.start(
            app.rosaryguide.core.model.MysterySetKind.Sorrowful,
            intentionIds = listOf(intention.id),
            intentionTitles = listOf(intention.title),
        )
        sessionStore.updateStep(7)
        sessionStore.addActivePrayerTime(300.0, System.currentTimeMillis())
        if (running) {
            val timing = app.rosaryguide.core.data.journey.PrayerTiming(sessionStore)
            timing.startIfNeeded(canTime = true)
            timing.save(continueTiming = true)
            org.junit.Assert.assertTrue(sessionStore.savedTimingClock.isRunning)
        }
        val saved = sessionStore.current!!
        savedClock = sessionStore.savedTimingClock
        savedStamps = sessionStore.syncStamps
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "open_pray" to true,
            "clock_date" to CLOCK_DATE,
        )
        waitFor("Start a new rosary?")
        return saved
    }

    private var savedClock: app.rosaryguide.core.data.journey.ActivePrayerClock? = null
    private var savedStamps: app.rosaryguide.core.data.session.SessionSyncStamps? = null

    /** Time, clock, step and intentions as they were, and no session write (so nothing for sync to send). */
    private fun assertSavedRosaryUntouched(saved: app.rosaryguide.core.data.session.PrayerSession) {
        org.junit.Assert.assertEquals(saved, sessionStore.current)
        org.junit.Assert.assertEquals(savedClock, sessionStore.savedTimingClock)
        org.junit.Assert.assertEquals(savedStamps, sessionStore.syncStamps)
        org.junit.Assert.assertEquals(saved, sessionStore.resumableSession())
    }

    // Replace prompt fixes (user decision, 30 Nov 2026; intentional divergence until iOS ships).
    @Test
    fun replacePromptCancelLeavesSavedRosaryUntouched() {
        val saved = openPrayOverSavedRosary()
        Thread.sleep(1_500)
        clickText("Cancel")
        compose.waitForIdle()
        assertSavedRosaryUntouched(saved)
    }

    @Test
    fun replacePromptCancelKeepsARunningSavedClockRunning() {
        val saved = openPrayOverSavedRosary(running = true)
        Thread.sleep(1_500)
        clickText("Cancel")
        compose.waitForIdle()
        assertSavedRosaryUntouched(saved)
        org.junit.Assert.assertTrue(sessionStore.savedTimingClock.isRunning)
    }

    @Test
    fun replaceThenCloseOnFirstStepKeepsSavedRosary() {
        val saved = openPrayOverSavedRosary(running = true)
        clickText("Replace saved place")
        waitUntilAdvanceControl()
        Thread.sleep(1_500)
        compose.onAllNodesWithContentDescription("Close").onFirst().performClick()
        compose.waitForIdle()
        assertSavedRosaryUntouched(saved)
    }

    @Test
    fun replaceThenLanguageChangeOnFirstStepIsNotWrittenToSavedRosary() {
        val saved = openPrayOverSavedRosary()
        clickText("Replace saved place")
        waitUntilAdvanceControl()
        clickFirst("Lat")
        compose.waitForIdle()
        Thread.sleep(500)
        compose.onAllNodesWithContentDescription("Close").onFirst().performClick()
        compose.waitForIdle()
        assertSavedRosaryUntouched(saved)
    }

    @Test
    fun replaceThenNextReplacesSavedRosary() {
        openPrayOverSavedRosary()
        clickText("Replace saved place")
        waitUntilAdvanceControl()
        // Next on the opening Sign of the Cross only opens Choose intentions (on by default): that replaces it.
        clickFirst("Next")
        waitFor("Offer this Rosary for")
        compose.waitUntil(5_000) {
            sessionStore.current?.mysterySet == app.rosaryguide.core.model.MysterySetKind.Joyful
        }
        val replaced = sessionStore.current!!
        org.junit.Assert.assertEquals(0, replaced.stepIndex)
        org.junit.Assert.assertTrue(replaced.intentionIds.isEmpty())
        org.junit.Assert.assertTrue(sessionStore.savedTimingClock.isRunning)
    }

    @Test
    fun prayThisDecadeReplacesSavedRosaryOnConfirm() {
        sessionStore.start(app.rosaryguide.core.model.MysterySetKind.Sorrowful)
        sessionStore.updateStep(7)
        launch(
            "skip_splash" to true,
            "force_tabs" to true,
            "clock_date" to CLOCK_DATE,
            "open_mystery_detail_sheet" to true,
        )
        clickFirstWhenShown("Pray this decade")
        waitFor("Start a new rosary?")
        clickText("Replace saved place")
        compose.waitUntil(5_000) {
            sessionStore.current?.mysterySet == app.rosaryguide.core.model.MysterySetKind.Joyful
        }
        // Closing straight away keeps the new Rosary, at the decade it opened on.
        compose.onAllNodesWithContentDescription("Close").onFirst().performClick()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(app.rosaryguide.core.model.MysterySetKind.Joyful, sessionStore.current?.mysterySet)
        org.junit.Assert.assertTrue(sessionStore.current!!.stepIndex > 0)
    }

    private fun clickFirstWhenShown(text: String) {
        waitFor(text)
        clickFirst(text)
    }

    private fun launchTabs() = launch(
        "skip_splash" to true,
        "force_tabs" to true,
        "clock_date" to CLOCK_DATE,
    )

    private fun resetAppState() {
        runBlocking {
            dataStore.edit { it.clear() }
        }
        settingsStore.resetLocalPreferences()
        sessionStore.discard()
        sessionStore.clearHistoryAndData()
        runBlocking {
            appPreferences.setOnboardingCompleted(false)
            appPreferences.setAskedForNotifications(false)
            appPreferences.setAuth("none", null)
        }
        (authBackend as? FakeAuthBackend)?.reset()
        (accountRemote as? FakeAccountRemote)?.reset()
        authStore.signOut()
        compose.waitForIdle()
    }

    private fun launch(vararg extras: Pair<String, Any>) {
        scenario?.close()
        scenario = null
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            extras.forEach { (key, value) ->
                when (value) {
                    is Boolean -> putExtra(key, value)
                    is String -> putExtra(key, value)
                    is Int -> putExtra(key, value)
                    else -> putExtra(key, value.toString())
                }
            }
        }
        scenario = ActivityScenario.launch(intent)
    }

    private fun showsText(text: String): Boolean =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String, timeoutMs: Long = 15_000) {
        compose.waitUntil(timeoutMs) { showsText(text) }
    }

    private fun waitUntil(vararg texts: String, timeoutMs: Long = 20_000) {
        compose.waitUntil(timeoutMs) { texts.any { showsText(it) } }
    }

    private fun hasDescription(label: String): Boolean =
        compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()

    private fun waitUntilAdvanceControl(timeoutMs: Long = 8_000) {
        compose.waitUntil(timeoutMs) {
            showsText("Next") || showsText("Continue") || showsText("Amen") ||
                showsText("Finish") || hasDescription("Scroll to continue")
        }
    }

    private fun clickText(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun clickFirst(text: String) {
        compose.onAllNodesWithText(text).onFirst().performClick()
        compose.waitForIdle()
    }

    private fun clickTab(name: String) {
        val byDescription = compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes()
        if (byDescription.isNotEmpty()) {
            compose.onNodeWithContentDescription(name).performClick()
        } else {
            compose.onAllNodes(hasText(name) and hasClickAction()).onFirst().performClick()
        }
        compose.waitForIdle()
    }

    companion object {
        // Monday: Joyful mysteries. Presentation of Mary is 21 Nov.
        private const val CLOCK_DATE = "2026-11-16"
    }
}
