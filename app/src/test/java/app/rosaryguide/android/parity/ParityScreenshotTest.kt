package app.rosaryguide.android.parity

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import android.app.Application
import android.content.res.Configuration
import app.rosaryguide.feature.settings.CustomiseRosaryScreen
import app.rosaryguide.feature.profile.IntentionDetailScreen
import app.rosaryguide.feature.profile.ArchivedIntentionsScreen
import app.rosaryguide.feature.learn.MysterySetScreen
import app.rosaryguide.feature.learn.LearnArticleScreen
import app.rosaryguide.feature.learn.HowToPrayScreen
import app.rosaryguide.feature.feasts.FeastDetailScreen
import app.rosaryguide.feature.feasts.FeastPatronagesScreen
import app.rosaryguide.feature.feasts.FeastRelatedPrayersScreen
import app.rosaryguide.feature.feasts.FeastScriptureScreen
import app.rosaryguide.core.model.DatedFeast
import app.rosaryguide.core.designsystem.component.AppPageBackground
import app.rosaryguide.core.designsystem.component.GuideDetailTopBar
import app.rosaryguide.core.data.catalog.LearnArticle
import app.rosaryguide.core.data.catalog.FeastCatalog
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import org.junit.Before
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import app.rosaryguide.core.data.launch.AppTab
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.rosaryguide.core.data.calendar.WeekStart
import app.rosaryguide.core.data.catalog.PrayerCatalog
import app.rosaryguide.core.data.journey.PopeIntentionCatalog
import app.rosaryguide.core.data.prefs.UserSettings
import app.rosaryguide.core.data.session.CompletedPrayerSession
import app.rosaryguide.core.data.session.InMemorySessionPreferences
import app.rosaryguide.core.data.session.IntentionAccent
import app.rosaryguide.core.data.session.IntentionCategory
import app.rosaryguide.core.data.session.OfferIntention
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.designsystem.theme.RosaryGuideTheme
import app.rosaryguide.core.model.AppearancePreference
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.feature.feasts.FeastsScreen
import app.rosaryguide.feature.learn.AllPrayersScreen
import app.rosaryguide.feature.learn.FifteenPromisesScreen
import app.rosaryguide.feature.learn.LearnScreen
import app.rosaryguide.feature.learn.PrayerReaderScreen
import app.rosaryguide.feature.learn.RosaryPrayersScreen
import app.rosaryguide.feature.learn.RosaryWalkthroughScreen
import app.rosaryguide.feature.profile.IntentionEditorScreen
import app.rosaryguide.feature.profile.JourneyScreen
import app.rosaryguide.feature.profile.PapalIntentionScreen
import app.rosaryguide.feature.profile.ProfileLaunch
import app.rosaryguide.feature.profile.ProfileScreen
import app.rosaryguide.feature.settings.NotificationsSettingsScreen
import app.rosaryguide.feature.settings.SettingsConfirmDialog
import app.rosaryguide.feature.settings.SettingsPage
import app.rosaryguide.feature.settings.SettingsScreen
import app.rosaryguide.feature.today.TodayScreen
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import app.rosaryguide.core.data.journey.StreakStats
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import app.rosaryguide.core.data.catalog.MapQuotePreferences
import app.rosaryguide.core.data.catalog.QuoteCatalog
import app.rosaryguide.core.data.sequence.RosarySequenceBuilder
import app.rosaryguide.core.model.RosaryStepKind
import app.rosaryguide.feature.pray.PrayLaunch
import app.rosaryguide.feature.pray.PrayScreen
import app.rosaryguide.feature.onboarding.LaunchSplashScreen
import app.rosaryguide.feature.onboarding.OnboardingScreen
import app.rosaryguide.feature.onboarding.SignInScreen
import app.rosaryguide.core.model.AppIconOption
import org.robolectric.annotation.GraphicsMode
import app.rosaryguide.feature.pray.GuideScrollActionButton
import app.rosaryguide.feature.pray.PrayActionFooter
import app.rosaryguide.core.model.PrayerLanguage
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace

/**
 * JVM / Robolectric screenshots at Pixel 7 size (1080×2400, 420 dpi).
 * Light and dark frames are written to /workspace/android/shots/parity/.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    application = Application::class,
    sdk = [34],
    qualifiers = RobolectricDeviceQualifiers.Pixel7,
)
class ParityScreenshotTest {
    private val samplePrayer = app.rosaryguide.core.data.journey.StreakStats.DEBUG_SAMPLE_PRAYER
    private val sampleAppOpen = app.rosaryguide.core.data.journey.StreakStats.DEBUG_SAMPLE_APP_OPEN


    @get:Rule
    val composeRule = createComposeRule()

    private val today: LocalDate = LocalDate.of(2026, 11, 16)
    private val zone: ZoneId = ZoneId.of("Australia/Perth")
    private val locale: Locale = Locale.forLanguageTag("en-AU")
    private val firstWeekday: Int = WeekStart.firstWeekday(locale)
    private val settings = UserSettings(appearance = AppearancePreference.System)

    @Before
    fun configurePixel7Display() {
        val metrics = RuntimeEnvironment.getApplication().resources.displayMetrics
        metrics.density = Pixel7Chrome.Density
        metrics.scaledDensity = Pixel7Chrome.Density
        metrics.densityDpi = Pixel7Chrome.DensityDpi
        metrics.widthPixels = Pixel7Chrome.WidthPx
        metrics.heightPixels = Pixel7Chrome.HeightPx
        metrics.xdpi = Pixel7Chrome.DensityDpi.toFloat()
        metrics.ydpi = Pixel7Chrome.DensityDpi.toFloat()
        val windowManager = RuntimeEnvironment.getApplication()
            .getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
        Shadows.shadowOf(windowManager.defaultDisplay).apply {
            setWidth(Pixel7Chrome.WidthPx)
            setHeight(Pixel7Chrome.HeightPx)
            setDensity(Pixel7Chrome.Density)
            setDensityDpi(Pixel7Chrome.DensityDpi)
        }
    }

    @Test fun todayLight() = shot("today", dark = false) { Today() }
    @Test fun todayDark() = shot("today", dark = true) { Today() }

    @Test fun mysteryDetailSheetLight() = shot("mystery-detail-sheet", dark = false) { Today(openMysteryDetailSheet = true) }
    @Test fun mysteryDetailSheetDark() = shot("mystery-detail-sheet", dark = true) { Today(openMysteryDetailSheet = true) }

    @Test fun learnLight() = shot("learn", dark = false) { Learn() }
    @Test fun learnDark() = shot("learn", dark = true) { Learn() }

    @Test fun learnFaqLight() = shot("learn-faq", dark = false) { FaqArticle() }
    @Test fun learnFaqDark() = shot("learn-faq", dark = true) { FaqArticle() }

    @Test fun learnSearchLight() = shot("learn-search", dark = false) { LearnSearch("Hail") }
    @Test fun learnSearchDark() = shot("learn-search", dark = true) { LearnSearch("Hail") }

    @Test fun learnSearchEmptyLight() = shot("learn-search-empty", dark = false) { LearnSearch("zzzznotfoundxyz") }
    @Test fun learnSearchEmptyDark() = shot("learn-search-empty", dark = true) { LearnSearch("zzzznotfoundxyz") }

    @Test fun learnMysteryDetailLight() = shot("learn-mystery-detail", dark = false) { MysterySet() }
    @Test fun learnMysteryDetailDark() = shot("learn-mystery-detail", dark = true) { MysterySet() }

    @Test fun walkthrough1Light() = shot("walkthrough-1", dark = false) { Walkthrough(0) }
    @Test fun walkthrough1Dark() = shot("walkthrough-1", dark = true) { Walkthrough(0) }
    @Test fun walkthrough2Light() = shot("walkthrough-2", dark = false) { Walkthrough(1) }
    @Test fun walkthrough2Dark() = shot("walkthrough-2", dark = true) { Walkthrough(1) }
    @Test fun walkthrough3Light() = shot("walkthrough-3", dark = false) { Walkthrough(2) }
    @Test fun walkthrough3Dark() = shot("walkthrough-3", dark = true) { Walkthrough(2) }
    @Test fun walkthrough4Light() = shot("walkthrough-4", dark = false) { Walkthrough(3) }
    @Test fun walkthrough4Dark() = shot("walkthrough-4", dark = true) { Walkthrough(3) }
    @Test fun walkthrough5Light() = shot("walkthrough-5", dark = false) { Walkthrough(4) }
    @Test fun walkthrough5Dark() = shot("walkthrough-5", dark = true) { Walkthrough(4) }

    @Test fun learnWalkthroughLight() = shot("learn-walkthrough", dark = false) { Walkthrough() }
    @Test fun learnWalkthroughDark() = shot("learn-walkthrough", dark = true) { Walkthrough() }

    @Test fun rosaryPrayersLight() = shot("rosary-prayers", dark = false) { Pushed("Rosary prayers", ambient = true) { RosaryPrayers() } }
    @Test fun rosaryPrayersDark() = shot("rosary-prayers", dark = true) { Pushed("Rosary prayers", ambient = true) { RosaryPrayers() } }

    @Test fun allPrayersLight() = shot("all-prayers", dark = false) { Pushed("All prayers") { AllPrayers() } }
    @Test fun allPrayersDark() = shot("all-prayers", dark = true) { Pushed("All prayers") { AllPrayers() } }

    @Test fun learnPrayersLight() = shot("learn-prayers", dark = false) { LearnPrayers() }
    @Test fun learnPrayersDark() = shot("learn-prayers", dark = true) { LearnPrayers() }

    @Test fun fifteenPromisesLight() = shot("fifteen-promises", dark = false) { Pushed("The Fifteen Promises of the Rosary", ambient = true) { PromisesPage() } }
    @Test fun fifteenPromisesDark() = shot("fifteen-promises", dark = true) { Pushed("The Fifteen Promises of the Rosary", ambient = true) { PromisesPage() } }

    @Test fun prayerReaderLight() = shot("prayer-reader", dark = false) { Pushed("", ambient = true) { Reader() } }
    @Test fun prayerReaderDark() = shot("prayer-reader", dark = true) { Pushed("", ambient = true) { Reader() } }

    @Test fun feastsLight() = shot("feasts", dark = false) { Feasts() }
    @Test fun feastsDark() = shot("feasts", dark = true) { Feasts() }

    @Test fun profileEmptyLight() = shot("profile-empty", dark = false) { Profile(filled = false, signedIn = true) }
    @Test fun profileEmptyDark() = shot("profile-empty", dark = true) { Profile(filled = false, signedIn = true) }

    @Test fun profileLight() = shot("profile", dark = false) { Profile(filled = false, signedIn = true) }
    @Test fun profileDark() = shot("profile", dark = true) { Profile(filled = false, signedIn = true) }

    @Test fun profileBackupLight() = shot("profile-backup", dark = false) { Profile(filled = false, signedIn = false, launch = ProfileLaunch(scrollToEnd = true)) }
    @Test fun profileBackupDark() = shot("profile-backup", dark = true) { Profile(filled = false, signedIn = false, launch = ProfileLaunch(scrollToEnd = true)) }

    @Test fun intentionsAllLight() = shot("all-intentions", dark = false) {
        Profile(filled = true, launch = ProfileLaunch(openAllIntentions = true, sampleIntentions = true))
    }
    @Test fun intentionsAllDark() = shot("all-intentions", dark = true) {
        Profile(filled = true, launch = ProfileLaunch(openAllIntentions = true, sampleIntentions = true))
    }

    @Test fun intentionEditorLight() = shot("intention-editor", dark = false) {
        IntentionEditorPreview()
    }
    @Test fun intentionEditorDark() = shot("intention-editor", dark = true) {
        IntentionEditorPreview()
    }

    @Test fun papalLight() = shot("papal-intention-detail", dark = false) { Papal() }
    @Test fun papalDark() = shot("papal-intention-detail", dark = true) { Papal() }

    @Test fun journeyLight() = shot("prayer-journey-milestones", dark = false) { Journey(history = false) }
    @Test fun journeyDark() = shot("prayer-journey-milestones", dark = true) { Journey(history = false) }

    @Test fun journeyHistoryLight() = shot("prayer-journey-history", dark = false) { Journey(history = true) }
    @Test fun journeyHistoryDark() = shot("prayer-journey-history", dark = true) { Journey(history = true) }

    @Test fun historyDayLight() = shot("journey-day-sheet", dark = false) { Journey(history = true, day = java.time.LocalDate.of(2026, 11, 17)) }
    @Test fun historyDayDark() = shot("journey-day-sheet", dark = true) { Journey(history = true, day = java.time.LocalDate.of(2026, 11, 17)) }

    @Test fun journeyPrayerSheetLight() = shot("journey-prayer-sheet", dark = false) { Journey(history = false, openPrayerSheet = true) }
    @Test fun journeyPrayerSheetDark() = shot("journey-prayer-sheet", dark = true) { Journey(history = false, openPrayerSheet = true) }

    @Test fun settingsLight() = shot("settings", dark = false) { Settings(SettingsPage.Root) }
    @Test fun settingsDark() = shot("settings", dark = true) { Settings(SettingsPage.Root) }

    @Test fun settingsNotificationsLight() = shot("settings-notifications", dark = false) {
        Notifications()
    }
    @Test fun settingsNotificationsDark() = shot("settings-notifications", dark = true) {
        Notifications()
    }

    @Test fun settingsNotificationsQuoteLight() = shot("settings-notifications-quote", dark = false) {
        Notifications(quotesOn = true)
    }
    @Test fun settingsNotificationsQuoteDark() = shot("settings-notifications-quote", dark = true) {
        Notifications(quotesOn = true)
    }

    @Test
    fun settingsNotificationsPickerLight() {
        composeRule.setContent { Themed(dark = false) { Notifications() } }
        composeRule.onNodeWithText("Reminder time").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$OUT/settings-notifications-picker-light.png")
    }

    @Test
    fun settingsNotificationsPickerDark() {
        composeRule.setContent { Themed(dark = true) { Notifications() } }
        composeRule.onNodeWithText("Reminder time").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$OUT/settings-notifications-picker-dark.png")
    }


    @Test fun prayOpeningLight() = shot("pray-opening", dark = false) { Pray(openingLaunch(), emptyKeepList = true) }
    @Test fun prayOpeningDark() = shot("pray-opening", dark = true) { Pray(openingLaunch(), emptyKeepList = true) }

    @Test fun scrollCircleStartLight() = shot("scroll-circle-start", dark = false) { ScrollCircle(showScroll = true) }
    @Test fun scrollCircleStartDark() = shot("scroll-circle-start", dark = true) { ScrollCircle(showScroll = true) }
    @Test fun scrollCircleMidLight() = shot("scroll-circle-mid", dark = false) { ScrollCircle(showScroll = false, progress = 0.35f) }
    @Test fun scrollCircleMidDark() = shot("scroll-circle-mid", dark = true) { ScrollCircle(showScroll = false, progress = 0.35f) }
    @Test fun scrollCircleMid2Light() = shot("scroll-circle-mid2", dark = false) { ScrollCircle(showScroll = false, progress = 0.7f) }
    @Test fun scrollCircleMid2Dark() = shot("scroll-circle-mid2", dark = true) { ScrollCircle(showScroll = false, progress = 0.7f) }
    @Test fun scrollCircleEndLight() = shot("scroll-circle-end", dark = false) { ScrollCircle(showScroll = false) }
    @Test fun scrollCircleEndDark() = shot("scroll-circle-end", dark = true) { ScrollCircle(showScroll = false) }
    @Test fun scrollCirclePairEndLight() = shot("scroll-circle-pair-end", dark = false) { ScrollCircleFooter(showScroll = false, showCompleteDecade = true) }
    @Test fun scrollCirclePairEndDark() = shot("scroll-circle-pair-end", dark = true) { ScrollCircleFooter(showScroll = false, showCompleteDecade = true) }

    @Test fun prayIntentionsLight() = shot("pray-intention-step", dark = false) { Pray(intentionLaunch(), emptyKeepList = true) }
    @Test fun prayIntentionsDark() = shot("pray-intention-step", dark = true) { Pray(intentionLaunch(), emptyKeepList = true) }

    @Test fun prayPlateLight() = shot("pray-mystery-plate", dark = false) { Pray(stepLaunch(plateIndex).copy(scrollPlateToEnd = true)) }
    @Test fun prayPlateDark() = shot("pray-mystery-plate", dark = true) { Pray(stepLaunch(plateIndex).copy(scrollPlateToEnd = true)) }

    @Test fun prayDecadeLight() = shot("pray-hail-mary-bead", dark = false) { Pray(stepLaunch(hailIndex)) }
    @Test fun prayDecadeDark() = shot("pray-hail-mary-bead", dark = true) { Pray(stepLaunch(hailIndex)) }

    @Test fun prayDecadeEndLight() = shot("pray-decade-end", dark = false) { Pray(stepLaunch(decadeEndIndex)) }
    @Test fun prayDecadeEndDark() = shot("pray-decade-end", dark = true) { Pray(stepLaunch(decadeEndIndex)) }

    @Test fun prayClosingLight() = shot("pray-final-prayers", dark = false) { Pray(stepLaunch(closingIndex)) }
    @Test fun prayClosingDark() = shot("pray-final-prayers", dark = true) { Pray(stepLaunch(closingIndex)) }

    @Test fun prayCompletionLight() = shot("pray-completion", dark = false) { Pray(completionLaunch(), emptyKeepList = true) }
    @Test fun prayCompletionDark() = shot("pray-completion", dark = true) { Pray(completionLaunch(), emptyKeepList = true) }

    @Test fun prayCompletionNotesLight() = shot("pray-completion-notes", dark = false) { Pray(completionLaunch().copy(showCompletionNotes = true), emptyKeepList = true) }
    @Test fun prayCompletionNotesDark() = shot("pray-completion-notes", dark = true) { Pray(completionLaunch().copy(showCompletionNotes = true), emptyKeepList = true) }

    @Test fun prayCustomiseLight() = shot("rosary-settings-sheet", dark = false) { Pray(customiseLaunch()) }
    @Test fun prayCustomiseDark() = shot("rosary-settings-sheet", dark = true) { Pray(customiseLaunch()) }

    @Test fun prayMichaelLight() = shot("pray-michael", dark = false) { Pray(michaelLaunch()) }
    @Test fun prayMichaelDark() = shot("pray-michael", dark = true) { Pray(michaelLaunch()) }

    @Test fun prayReplaceDialogLight() = shot("pray-replace-dialog", dark = false) {
        Pray(baseLaunch().copy(showReplaceDialog = true))
    }
    @Test fun prayReplaceDialogDark() = shot("pray-replace-dialog", dark = true) {
        Pray(baseLaunch().copy(showReplaceDialog = true))
    }

    @Test fun settingsCustomiseLight() = shot("settings-rosary", dark = false) { Settings(SettingsPage.CustomiseRosary) }
    @Test fun settingsCustomiseDark() = shot("settings-rosary", dark = true) { Settings(SettingsPage.CustomiseRosary) }

    @Test fun settingsAppIconLight() = shot("settings-app-icon", dark = false) { Settings(SettingsPage.AppIcon) }
    @Test fun settingsAppIconDark() = shot("settings-app-icon", dark = true) { Settings(SettingsPage.AppIcon) }

    @Test fun settingsLegalLight() = shot("settings-legal-privacy", dark = false) { Settings(SettingsPage.Privacy) }
    @Test fun settingsLegalDark() = shot("settings-legal-privacy", dark = true) { Settings(SettingsPage.Privacy) }

    @Test fun settingsAcknowledgementsLight() = shot("settings-acknowledgements", dark = false) { Settings(SettingsPage.Acknowledgements) }
    @Test fun settingsAcknowledgementsDark() = shot("settings-acknowledgements", dark = true) { Settings(SettingsPage.Acknowledgements) }

    @Test fun settingsLegalTermsLight() = shot("settings-legal-terms", dark = false) { Settings(SettingsPage.Terms) }
    @Test fun settingsLegalTermsDark() = shot("settings-legal-terms", dark = true) { Settings(SettingsPage.Terms) }

    @Test fun settingsLicenseLight() = shot("settings-license", dark = false) { Settings(SettingsPage.License) }
    @Test fun settingsLicenseDark() = shot("settings-license", dark = true) { Settings(SettingsPage.License) }

    @Test fun settingsMailUnavailableLight() = shot("settings-mail-unavailable", dark = false) {
        Settings(SettingsPage.Root, confirm = SettingsConfirmDialog.MailUnavailable)
    }
    @Test fun settingsMailUnavailableDark() = shot("settings-mail-unavailable", dark = true) {
        Settings(SettingsPage.Root, confirm = SettingsConfirmDialog.MailUnavailable)
    }

    @Test fun settingsClearHistoryLight() = shot("settings-clear-history", dark = false) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.ClearHistory)
    }
    @Test fun settingsClearHistoryDark() = shot("settings-clear-history", dark = true) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.ClearHistory)
    }
    @Test fun settingsDeleteAccountLight() = shot("settings-delete-account", dark = false) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.DeleteAccount)
    }
    @Test fun settingsDeleteAccountDark() = shot("settings-delete-account", dark = true) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.DeleteAccount)
    }

    @Test fun onboarding1Light() = shot("onboarding-1", dark = false) { OnboardingScreen(onBegin = {}, initialPage = 0) }
    @Test fun onboarding1Dark() = shot("onboarding-1", dark = true) { OnboardingScreen(onBegin = {}, initialPage = 0) }
    @Test fun onboarding2Light() = shot("onboarding-2", dark = false) { OnboardingScreen(onBegin = {}, initialPage = 1) }
    @Test fun onboarding2Dark() = shot("onboarding-2", dark = true) { OnboardingScreen(onBegin = {}, initialPage = 1) }
    @Test fun onboarding3Light() = shot("onboarding-3", dark = false) { OnboardingScreen(onBegin = {}, initialPage = 2) }
    @Test fun onboarding3Dark() = shot("onboarding-3", dark = true) { OnboardingScreen(onBegin = {}, initialPage = 2) }

    @Test fun signinLight() = shot("signin", dark = false) { SignInScreen(onGoogle = {}, onGuest = {}) }
    @Test fun signinDark() = shot("signin", dark = true) { SignInScreen(onGoogle = {}, onGuest = {}) }

    @Test fun replayWelcomeLight() = shot("replay-welcome", dark = false, showStatusBar = false) {
        OnboardingScreen(onBegin = {}, initialPage = 0)
    }
    @Test fun replayWelcomeDark() = shot("replay-welcome", dark = true) {
        OnboardingScreen(onBegin = {}, initialPage = 0)
    }
    @Test fun profileSignInLight() = shot("profile-sign-in", dark = false) {
        SignInScreen(onGoogle = {}, onGuest = {})
    }
    @Test fun profileSignInDark() = shot("profile-sign-in", dark = true) {
        SignInScreen(onGoogle = {}, onGuest = {})
    }

    /** iOS Home header streak (b769eac…ea4bdfe): sample 4 / 12 prayer, 7 / 21 app opens. */
    @Test fun homeStreakLight() = shot("home-streak", dark = false) { Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen) }
    @Test fun homeStreakDark() = shot("home-streak", dark = true) { Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen) }

    @Test fun streakSheetExpandedLight() = shot("streak-sheet-expanded", dark = false) {
        Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = true)
    }
    @Test fun streakSheetExpandedDark() = shot("streak-sheet-expanded", dark = true) {
        Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = true)
    }
    @Test fun streakSheetHalfLight() = shot("streak-sheet-half", dark = false) {
        Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = true, streaksHalf = true)
    }
    @Test fun streakSheetHalfDark() = shot("streak-sheet-half", dark = true) {
        Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = true, streaksHalf = true)
    }
    @Test fun streakSheetLargeFontLight() = shot("streak-sheet-large-font", dark = false, fontScale = 2f) {
        Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = true)
    }
    @Test fun streakSheetLargeFontDark() = shot("streak-sheet-large-font", dark = true, fontScale = 2f) {
        Today(prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = true)
    }


    // ---- iOS audit-sprint-native 1b97d1c comparison set (Wed 9 Dec 2026, sample streaks) ----
    // Output names match /workspace/parity-refs/ios/. Sample data read off the iOS refs:
    // prayer 4 / best 12, app opened 7 / best 21; Tue 8 and Wed 9 prayed this week;
    // 1 week in a row; 1 day prayed this year. History: 9 Dec Joyful Rosary (21 mins; on iOS
    // a -RGDebugSampleHistory row, so iOS stats leave it out), decades on 8 and 7 Dec (partial).
    private val iosDay: LocalDate = LocalDate.of(2026, 12, 9)

    private fun iosRhythm() = app.rosaryguide.core.data.journey.PrayerRhythm.from(
        prayedDayStarts = setOf(iosDay, iosDay.minusDays(1)).map { it.atStartOfDay(zone).toEpochSecond() }.toSet(),
        now = iosDay.atTime(9, 41).atZone(zone).toInstant(),
        zone = zone,
        firstWeekday = firstWeekday,
        locale = locale,
    )

    private fun iosHistoryStore(): SessionStore {
        val at = iosDay.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        val rosary = CompletedPrayerSession(
            mysterySet = MysterySetKind.Joyful,
            startedAtEpochMs = at,
            completedAtEpochMs = at + 21 * 60 * 1000,
            duration = 21 * 60.0,
        )
        // iOS stats read 3 decades, 12 mins: 8 Dec Decade III (1 min) and II (5 mins), 7 Dec Decade I (6 mins).
        val decades = listOf(Triple(1L, 3, 1), Triple(1L, 2, 5), Triple(2L, 1, 6)).mapIndexed { i, (back, decade, mins) ->
            val d = iosDay.minusDays(back).atTime(20 - i, 0).atZone(zone).toInstant().toEpochMilli()
            app.rosaryguide.core.data.journey.CompletedDecadeSession(
                id = "ios-decade-$i",
                decade = decade,
                mysterySet = "joyful",
                startedAtEpochMs = d - mins * 60_000L,
                completedAtEpochMs = d,
                duration = mins * 60.0,
            )
        }
        return SessionStore(
            prefs = InMemorySessionPreferences(
                completed = listOf(rosary),
                dayKeys = setOf(iosDay.toString()),
                journey = app.rosaryguide.core.data.journey.JourneyState(completedDecades = decades),
            ),
            zone = zone,
        )
    }

    @Composable
    private fun IosHome(open: Boolean = false, half: Boolean = false) = Today(
        prayerStreak = samplePrayer, appOpenStreak = sampleAppOpen, openStreaks = open, streaksHalf = half,
        day = iosDay, rhythm = iosRhythm(), daysThisYear = 1,
    )

    // 14 Dec checks: Home streak control at 0 and at 4, with the special-day line.
    @Composable
    private fun Dec14Home(streak: Int, day: LocalDate) = Today(
        prayerStreak = StreakStats(current = streak, best = maxOf(streak, 12)),
        appOpenStreak = sampleAppOpen,
        day = day,
    )

    @Test fun dec14HomeStreak0Dark() = shot("dec14-home-streak0", dark = true, showTabBar = true, tab = AppTab.Today) { Dec14Home(0, iosDay) }
    @Test fun dec14HomeStreak0Light() = shot("dec14-home-streak0", dark = false, showTabBar = true, tab = AppTab.Today) { Dec14Home(0, iosDay) }
    @Test fun dec14HomeStreak4Dark() = shot("dec14-home-streak4", dark = true, showTabBar = true, tab = AppTab.Today) { Dec14Home(4, iosDay) }
    @Test fun dec14HomeStreak4Light() = shot("dec14-home-streak4", dark = false, showTabBar = true, tab = AppTab.Today) { Dec14Home(4, iosDay) }
    @Test fun dec14HomeAdventStreak0Dark() = shot("dec14-home-advent-streak0", dark = true, showTabBar = true, tab = AppTab.Today) { Dec14Home(0, LocalDate.of(2026, 11, 29)) }
    @Test fun dec14HomeAdventStreak0Light() = shot("dec14-home-advent-streak0", dark = false, showTabBar = true, tab = AppTab.Today) { Dec14Home(0, LocalDate.of(2026, 11, 29)) }
    @Test fun dec14HomeAdventStreak4Dark() = shot("dec14-home-advent-streak4", dark = true, showTabBar = true, tab = AppTab.Today) { Dec14Home(4, LocalDate.of(2026, 11, 29)) }
    @Test fun dec14HomeAdventStreak4Light() = shot("dec14-home-advent-streak4", dark = false, showTabBar = true, tab = AppTab.Today) { Dec14Home(4, LocalDate.of(2026, 11, 29)) }
    @Test fun dec14HomeChristmasStreak0Dark() = shot("dec14-home-christmas-streak0", dark = true, showTabBar = true, tab = AppTab.Today) { Dec14Home(0, LocalDate.of(2026, 12, 25)) }
    @Test fun dec14HomeChristmasStreak4Light() = shot("dec14-home-christmas-streak4", dark = false, showTabBar = true, tab = AppTab.Today) { Dec14Home(4, LocalDate.of(2026, 12, 25)) }

    @Test fun iosHomeLight() = shot("home", dark = false, showTabBar = true, tab = AppTab.Today) { IosHome() }
    @Test fun iosHomeDark() = shot("home", dark = true, showTabBar = true, tab = AppTab.Today) { IosHome() }
    @Test fun iosStreaksExpandedLight() = shot("streaks-sheet-expanded", dark = false, showTabBar = true, tab = AppTab.Today) { IosHome(open = true) }
    @Test fun iosStreaksExpandedDark() = shot("streaks-sheet-expanded", dark = true, showTabBar = true, tab = AppTab.Today) { IosHome(open = true) }
    @Test fun iosStreaksHalfLight() = shot("streaks-sheet-half", dark = false, showTabBar = true, tab = AppTab.Today) { IosHome(open = true, half = true) }
    @Test fun iosStreaksHalfDark() = shot("streaks-sheet-half", dark = true, showTabBar = true, tab = AppTab.Today) { IosHome(open = true, half = true) }
    @Test fun iosStreaksAxLight() = shot("streaks-sheet-ax", dark = false, showTabBar = true, tab = AppTab.Today, fontScale = IOS_AX_SCALE) { IosHome(open = true) }
    @Test fun iosStreaksAxDark() = shot("streaks-sheet-ax", dark = true, showTabBar = true, tab = AppTab.Today, fontScale = IOS_AX_SCALE) { IosHome(open = true) }
    @Test fun iosHistoryLight() = shot("history", dark = false, showTabBar = true, tab = AppTab.Profile) {
        Journey(history = true, captureToday = iosDay, store = remember { iosHistoryStore() })
    }
    @Test fun iosHistoryDark() = shot("history", dark = true, showTabBar = true, tab = AppTab.Profile) {
        Journey(history = true, captureToday = iosDay, store = remember { iosHistoryStore() })
    }
    @Test fun iosCompleteLight() = shot("complete", dark = false) {
        Pray(completionLaunch().copy(completionQuoteId = "jp2-peacemakers"), emptyKeepList = true)
    }
    @Test fun iosCompleteDark() = shot("complete", dark = true) {
        Pray(completionLaunch().copy(completionQuoteId = "jp2-peacemakers"), emptyKeepList = true)
    }
    // iOS ref: the Customise rosary sheet from the Rosary flow with the translation menu open.
    // iOS ref is scrolled to the mysteries, under the inline title.
    @Test fun iosLearnLight() = shot("learn", dark = false) { Learn(scrollToMysteries = true) }
    @Test fun iosLearnDark() = shot("learn", dark = true) { Learn(scrollToMysteries = true) }
    @Test fun iosTranslationPickerLight() = shot("translation-picker", dark = false) {
        Pray(customiseLaunch().copy(showTranslationMenu = true))
    }
    @Test fun iosTranslationPickerDark() = shot("translation-picker", dark = true) {
        Pray(customiseLaunch().copy(showTranslationMenu = true))
    }
    @Test fun iosFreshInstallLaunchLight() = shot("fresh-install-launch", dark = false, showStatusBar = false) { OnboardingScreen(onBegin = {}, initialPage = 0) }
    @Test fun iosFreshInstallLaunchDark() = shot("fresh-install-launch", dark = true) { OnboardingScreen(onBegin = {}, initialPage = 0) }
    @Test fun iosFreshInstallSplashDark() = shot("fresh-install-splash", dark = true) {
        LaunchSplashScreen(onFinished = {}, previewProgress = IOS_SPLASH_PROGRESS)
    }

    @Test fun historyMarkersLight() = shot("history-markers", dark = false) { Journey(history = true, partialOffsets = listOf(2, 5)) }
    @Test fun historyMarkersDark() = shot("history-markers", dark = true) { Journey(history = true, partialOffsets = listOf(2, 5)) }

    @Test fun translationPickerLight() = shot("translation-picker", dark = false) { TranslationPicker() }
    @Test fun translationPickerDark() = shot("translation-picker", dark = true) { TranslationPicker() }

    @Test fun splashLight() = shot("splash", dark = false) {
        LaunchSplashScreen(onFinished = {}, previewProgress = 1f)
    }
    @Test fun splashDark() = shot("splash", dark = true) {
        LaunchSplashScreen(onFinished = {}, previewProgress = 1f)
    }

    @Test fun feastDetailLight() = shot("feast-detail", dark = false) { FeastDetail() }
    @Test fun feastDetailDark() = shot("feast-detail", dark = true) { FeastDetail() }

    @Test fun feastJohnBaptistLight() = shot("feast-john-baptist", dark = false) { FeastJohnBaptist() }
    @Test fun feastJohnBaptistDark() = shot("feast-john-baptist", dark = true) { FeastJohnBaptist() }

    @Test fun howtoLight() = shot("howto", dark = false) { Pushed("How to pray") { HowToPrayScreen() } }
    @Test fun howtoDark() = shot("howto", dark = true) { Pushed("How to pray") { HowToPrayScreen() } }

    @Test fun articleLight() = shot("article", dark = false) { Article() }
    @Test fun articleDark() = shot("article", dark = true) { Article() }

    @Test fun faqArticleLight() = shot("faq-article", dark = false) { FaqArticle() }
    @Test fun faqArticleDark() = shot("faq-article", dark = true) { FaqArticle() }

    @Test fun mysterySetLight() = shot("mystery-set", dark = false) { MysterySet() }
    @Test fun mysterySetDark() = shot("mystery-set", dark = true) { MysterySet() }

    @Test fun intentionDetailLight() = shot("intention-detail", dark = false) { IntentionDetail() }
    @Test fun intentionDetailDark() = shot("intention-detail", dark = true) { IntentionDetail() }

    @Test fun deleteIntentionLight() = shot("delete-intention", dark = false) { IntentionDetail(confirmDelete = true) }
    @Test fun deleteIntentionDark() = shot("delete-intention", dark = true) { IntentionDetail(confirmDelete = true) }

    @Test fun intentionsArchivedLight() = shot("archived-intentions", dark = false) { Archived(empty = false) }
    @Test fun intentionsArchivedDark() = shot("archived-intentions", dark = true) { Archived(empty = false) }

    @Test fun intentionsArchivedEmptyLight() = shot("archived-intentions-empty", dark = false) { Archived(empty = true) }
    @Test fun intentionsArchivedEmptyDark() = shot("archived-intentions-empty", dark = true) { Archived(empty = true) }

    @Test fun settingsReportProblemLight() = shot("settings-report-problem", dark = false) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.ReportProblem)
    }
    @Test fun settingsReportProblemDark() = shot("settings-report-problem", dark = true) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.ReportProblem)
    }
    @Test fun settingsSignOutLight() = shot("settings-sign-out", dark = false) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.SignOut)
    }
    @Test fun settingsSignOutDark() = shot("settings-sign-out", dark = true) {
        Settings(SettingsPage.Root, signedIn = true, confirm = SettingsConfirmDialog.SignOut)
    }
    @Test fun settingsResetRosaryLight() = shot("settings-reset-rosary", dark = false) {
        CustomiseRosaryScreen(config = settings.rosaryConfig, onConfigChange = {}, onBack = {}, initialConfirmReset = true)
    }
    @Test fun settingsResetRosaryDark() = shot("settings-reset-rosary", dark = true) {
        CustomiseRosaryScreen(config = settings.rosaryConfig, onConfigChange = {}, onBack = {}, initialConfirmReset = true)
    }

    @Test fun learnEmptyLight() = shot("learn-empty", dark = false) { LearnEmpty() }
    @Test fun learnEmptyDark() = shot("learn-empty", dark = true) { LearnEmpty() }
    @Test fun feastsEmptyLight() = shot("feasts-empty", dark = false) { Feasts(forceEmpty = true) }
    @Test fun feastsEmptyDark() = shot("feasts-empty", dark = true) { Feasts(forceEmpty = true) }

    @Test fun feastRelatedPrayersLight() = shot("feast-related-prayers", dark = false) { FeastRelatedPrayers() }
    @Test fun feastRelatedPrayersDark() = shot("feast-related-prayers", dark = true) { FeastRelatedPrayers() }

    @Test fun feastPatronagesLight() = shot("feast-patronages", dark = false) { FeastPatronages() }
    @Test fun feastPatronagesDark() = shot("feast-patronages", dark = true) { FeastPatronages() }

    @Test fun feastScriptureLight() = shot("feast-scripture", dark = false) { FeastScripture() }
    @Test fun feastScriptureDark() = shot("feast-scripture", dark = true) { FeastScripture() }
    @Test fun allPrayersEmptyLight() = shot("all-prayers-empty", dark = false) { Pushed("All prayers") { AllPrayersScreen(onPrayer = {}, initialQuery = "zzzzzx") } }
    @Test fun allPrayersEmptyDark() = shot("all-prayers-empty", dark = true) { Pushed("All prayers") { AllPrayersScreen(onPrayer = {}, initialQuery = "zzzzzx") } }



    @Composable
    private fun Themed(dark: Boolean, content: @Composable () -> Unit) {
        RosaryGuideTheme(darkTheme = dark, content = content)
    }

    private fun shot(
        stem: String,
        dark: Boolean,
        showTabBar: Boolean = stem in TAB_ROOTS,
        showStatusBar: Boolean = !((stem.startsWith("onboarding") || "walkthrough" in stem) && !dark),
        fontScale: Float = 1f,
        tab: AppTab? = null,
        content: @Composable () -> Unit,
    ) {
        // Night drawables (`drawable-night-nodpi`) only resolve when the
        // Robolectric configuration is actually night. Theme(darkTheme)
        // alone still loads the light asset. Every dark capture uses night
        // resources, matching a real device.
        val useNightResources = dark
        RuntimeEnvironment.setQualifiers(if (useNightResources) "+night" else "+notnight")
        val app = RuntimeEnvironment.getApplication()
        val config = Configuration(app.resources.configuration)
        val nightBit = if (useNightResources) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightBit
        // Dialog windows (ModalBottomSheet) read the font scale from the configuration.
        config.fontScale = fontScale
        @Suppress("DEPRECATION")
        app.resources.updateConfiguration(config, app.resources.displayMetrics)
        configurePixel7Display()
        composeRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density, fontScale),
            ) {
            Themed(dark = dark) {
                Pixel7DeviceFrame(
                    dark = dark,
                    showStatusBar = showStatusBar,
                    showTabBar = showTabBar,
                    selectedTab = tab ?: when {
                        stem == "learn" || stem.startsWith("learn-") ||
                            stem in setOf("rosary-prayers", "all-prayers", "prayer-reader", "fifteen-promises") -> AppTab.Learn
                        stem == "feasts" || stem == "feasts-empty" || stem.startsWith("feast-") -> AppTab.Feasts
                        stem == "profile" || stem == "profile-empty" || stem == "profile-backup" ||
                            stem == "all-intentions" || stem.startsWith("archived-intentions") ||
                            stem.startsWith("prayer-journey") || stem == "papal-intention-detail" ||
                            stem == "intention-detail" || stem == "delete-intention" ||
                            stem == "journey-prayer-sheet" || stem == "journey-day-sheet" -> AppTab.Profile
                        else -> AppTab.Today
                    },
                    content = content,
                )
            }
            }
        }
        composeRule.waitForIdle()
        // Insets are dispatched in a LaunchedEffect; give Compose a second frame
        // so statusBars / navigationBars padding is applied before capture.
        composeRule.mainClock.advanceTimeBy(16L)
        composeRule.waitForIdle()
        if (stem == "profile-backup") {
            repeat(4) {
                composeRule.onRoot().performTouchInput { swipeUp() }
                composeRule.waitForIdle()
            }
        }
        val suffix = if (dark) "dark" else "light"
        composeRule.onRoot().captureRoboImage("$OUT/$stem-$suffix.png")
    }


    @Composable
    private fun ScrollCircle(showScroll: Boolean, progress: Float? = null) {
        val palette = LocalThemePalette.current
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.prayBg)
                .guideScreenMargins().padding(vertical = RosarySpace.lg),
            contentAlignment = androidx.compose.ui.Alignment.BottomEnd,
        ) {
            GuideScrollActionButton(
                showScroll = showScroll,
                title = "Next",
                onScroll = {},
                onAdvance = {},
                morphProgressOverride = progress,
            )
        }
    }

    @Composable
    private fun ScrollCircleFooter(showScroll: Boolean, showCompleteDecade: Boolean) {
        val palette = LocalThemePalette.current
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.prayBg),
            contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
        ) {
            PrayActionFooter(
                nextTitle = "Next",
                showCompleteDecade = showCompleteDecade,
                showLanguage = true,
                language = PrayerLanguage.English,
                onNext = {},
                onCompleteDecade = {},
                onLanguageChange = {},
                showScroll = showScroll,
                resetKey = "shot",
            )
        }
    }

    @Composable
    private fun Pushed(title: String, ambient: Boolean = false, content: @Composable () -> Unit) {
        val palette = LocalThemePalette.current
        Box(Modifier.fillMaxSize()) {
            if (ambient) AppPageBackground()
            Column(Modifier.fillMaxSize()) {
                GuideDetailTopBar(
                    title = title,
                    onBack = {},
                    containerColor = if (ambient) Color.Transparent else palette.bg,
                )
                content()
            }
        }
    }

    @Composable
    private fun FeastDetail() {
        FeastDetailScreen(
            item = presentationMary(),
            onPray = {},
            locale = locale,
        )
    }

    @Composable
    private fun FeastJohnBaptist() {
        val feast = FeastCatalog.feast("john-baptist")!!
        val date = feast.dateOn(2026)!!
        FeastDetailScreen(
            item = DatedFeast(feast, date),
            onPray = {},
            locale = locale,
        )
    }

    @Composable
    private fun FeastRelatedPrayers() {
        FeastRelatedPrayersScreen(item = presentationMary(), onBack = {})
    }

    @Composable
    private fun FeastPatronages() {
        FeastPatronagesScreen(item = presentationMary(), onBack = {})
    }

    @Composable
    private fun FeastScripture() {
        FeastScriptureScreen(item = presentationMary(), onBack = {})
    }

    private fun presentationMary(): DatedFeast {
        val feast = FeastCatalog.all.first { it.id == "presentation-mary" }
        val date = feast.dateOn(2026) ?: java.time.LocalDate.of(2026, 11, 21)
        return DatedFeast(feast, date)
    }

    @Composable
    private fun Article() {
        val article = LearnArticle.commonQuestions.first()
        Pushed(article.title, ambient = true) { LearnArticleScreen(article) }
    }

    @Composable
    private fun MysterySet() {
        Pushed(MysterySetKind.Joyful.shortName, ambient = true) {
            MysterySetScreen(set = MysterySetKind.Joyful, onPray = {})
        }
    }

    @Composable
    private fun IntentionEditorPreview() {
        val palette = LocalThemePalette.current
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 56.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(palette.bg),
            ) {
                IntentionEditorScreen(existing = null, onBack = {}, onSave = {})
            }
        }
    }

    @Composable
    private fun IntentionDetail(confirmDelete: Boolean = false) {
        IntentionDetailScreen(
            intention = OfferIntention(
                id = "int-peace",
                title = "Peace in the world",
                note = null,
                category = IntentionCategory.World,
                accent = IntentionAccent.Purple,
                emoji = "⛪",
                isPinned = false,
                createdAtEpochMs = java.time.LocalDate.of(2026, 11, 17).atStartOfDay(zone).toInstant().toEpochMilli(),
                timesCarried = 0,
            ),
            hidden = false,
            onBack = {},
            onEdit = {},
            onPray = {},
            onPin = {},
            onArchive = {},
            onDelete = {},
            startConfirmDelete = confirmDelete,
        )
    }

    @Composable
    private fun Archived(empty: Boolean) {
        val items = if (empty) emptyList() else listOf(
            OfferIntention(id = "int-old", title = "For a friend", category = IntentionCategory.Someone, emoji = "🤝", archivedAtEpochMs = 1L),
        )
        ArchivedIntentionsScreen(intentions = items, hidden = false, onBack = {}, onRestore = {}, onDelete = {})
    }

    @Composable
    private fun LearnEmpty() {
        LearnScreen(
            onHowToPray = {},
            onArticle = {},
            onPrayer = {},
            onMysterySet = {},
            todaySetTitle = "Joyful Mysteries",
            initialQuery = "zzzzzx",
        )
    }

    @Composable
    private fun Today(
        openMysteryDetailSheet: Boolean = false,
        prayerStreak: app.rosaryguide.core.data.journey.StreakStats = app.rosaryguide.core.data.journey.StreakStats.empty,
        appOpenStreak: app.rosaryguide.core.data.journey.StreakStats = app.rosaryguide.core.data.journey.StreakStats.empty,
        openStreaks: Boolean = false,
        streaksHalf: Boolean = false,
        day: LocalDate = LocalDate.of(2026, 11, 17),
        rhythm: app.rosaryguide.core.data.journey.PrayerRhythm? = null,
        daysThisYear: Int = 0,
    ) {
        TodayScreen(
            rhythm = rhythm,
            daysThisYear = daysThisYear,
            openMysteryDetailSheet = openMysteryDetailSheet,
            prayerStreak = prayerStreak,
            appOpenStreak = appOpenStreak,
            openStreaks = openStreaks,
            streaksHalf = streaksHalf,
            onViewAllFeasts = {},
            onFeastClick = {},
            onPray = {},
            // Approved Mac captures were taken with clock_date=2026-11-17 (Sorrowful).
            today = day,
        )
    }

    @Composable
    private fun Learn(scrollToMysteries: Boolean = false) {
        LearnScreen(
            onHowToPray = {},
            onArticle = {},
            onPrayer = {},
            onMysterySet = {},
            todaySetTitle = "Joyful Mysteries",
            initialScrollToMysteries = scrollToMysteries,
        )
    }

    @Composable
    private fun LearnPrayers() {
        LearnScreen(
            onHowToPray = {},
            onArticle = {},
            onPrayer = {},
            onMysterySet = {},
            todaySetTitle = "Joyful Mysteries",
            initialScrollToPrayers = true,
        )
    }

    @Composable
    private fun PromisesPage() {
        FifteenPromisesScreen()
    }

    @Composable
    private fun FaqArticle() {
        LearnScreen(
            onHowToPray = {},
            onArticle = {},
            onPrayer = {},
            onMysterySet = {},
            todaySetTitle = "Joyful Mysteries",
            initialExpandedArticleId = LearnArticle.commonQuestions.first().id,
            initialScrollToQuestions = true,
        )
    }

    @Composable
    private fun Walkthrough(page: Int = 0) {
        RosaryWalkthroughScreen(onClose = {}, onBegin = {}, initialPage = page)
    }

    @Composable
    private fun LearnSearch(query: String) {
        LearnScreen(
            onHowToPray = {},
            onArticle = {},
            onPrayer = {},
            onMysterySet = {},
            todaySetTitle = "Joyful Mysteries",
            initialQuery = query,
        )
    }

    @Composable
    private fun RosaryPrayers() {
        RosaryPrayersScreen(onPrayer = {})
    }

    @Composable
    private fun AllPrayers() {
        AllPrayersScreen(onPrayer = {})
    }

    @Composable
    private fun Reader() {
        PrayerReaderScreen(prayer = PrayerCatalog.all.first { it.id == "apostles-creed" })
    }

    @Composable
    private fun Feasts(forceEmpty: Boolean = false) {
        FeastsScreen(
            onFeastClick = {},
            today = java.time.LocalDate.of(2026, 11, 17),
            firstWeekday = firstWeekday,
            locale = locale,
            previewForceEmpty = forceEmpty,
        )
    }

    @Composable
    private fun Profile(
        filled: Boolean,
        signedIn: Boolean = true,
        launch: ProfileLaunch = ProfileLaunch(),
        captureToday: java.time.LocalDate = java.time.LocalDate.of(2026, 11, 17),
    ) {
        ProfileScreen(
            sessionStore = if (filled) filledStore() else SessionStore(),
            today = captureToday,
            zone = zone,
            locale = locale,
            firstWeekday = firstWeekday,
            isSignedIn = signedIn,
            launch = launch.copy(sampleIntentions = filled, sampleHistory = filled),
        )
    }

    @Composable
    private fun Journey(
        history: Boolean,
        day: LocalDate? = null,
        openPrayerSheet: Boolean = false,
        partialOffsets: List<Int> = emptyList(),
        captureToday: LocalDate = java.time.LocalDate.of(2026, 11, 17),
        store: SessionStore? = null,
    ) {
        JourneyScreen(
            sessionStore = store ?: filledStore(captureToday = captureToday, partialOffsets = partialOffsets),
            today = captureToday,
            zone = zone,
            locale = locale,
            firstWeekday = firstWeekday,
            startOnHistory = history,
            initialDay = day,
            openPrayerSheet = openPrayerSheet,
            onBack = {},
        )
    }

    @Composable
    private fun TranslationPicker() {
        Pushed("Customise rosary") {
            app.rosaryguide.feature.settings.CustomiseRosaryScreen(
                config = app.rosaryguide.core.model.RosaryConfig.default,
                onConfigChange = {},
                onBack = {},
                showChrome = false,
                initialTranslationMenu = true,
            )
        }
    }

    @Composable
    private fun Papal() {
        val pope = PopeIntentionCatalog.intention(today)
            ?: PopeMonthIntentionFallback
        PapalIntentionScreen(pope = pope, alreadyAdded = false, onBack = {}, onAdd = {})
    }

    @Composable
    private fun Settings(
        page: SettingsPage,
        signedIn: Boolean = false,
        confirm: SettingsConfirmDialog =
            SettingsConfirmDialog.None,
        earliestActivityEpochMs: Long? = if (!signedIn) {
            java.time.LocalDate.of(2026, 11, 6).atStartOfDay(zone).toInstant().toEpochMilli()
        } else null,
    ) {
        SettingsScreen(
            settings = settings,
            appVersion = "0.7.0-m7",
            isSignedIn = signedIn,
            initialConfirm = confirm,
            hasAppHistory = true,
            initialPage = page,
            initialLicense = if (page == SettingsPage.License) {
                app.rosaryguide.core.data.legal.LegalCatalog.licenses().firstOrNull()
            } else null,
            today = java.time.LocalDate.of(2026, 11, 17),
            zone = zone,
            earliestActivityEpochMs = earliestActivityEpochMs,
            onAppearance = {},
            onRosaryConfig = {},
            onDailyEnabled = {},
            onDailyMinutes = {},
            onFeastEnabled = {},
            onFeastMinutes = {},
            onQuoteEnabled = {},
            onQuoteMinutes = {},
            onAppIcon = {},
            onClearHistory = {},
            onSignOut = {},
            onReplayWelcome = {},
            onSignIn = {},
            onBack = {},
        )
    }

    @Composable
    private fun Notifications(quotesOn: Boolean = true) {
        NotificationsSettingsScreen(
            settings = settings.copy(quoteAlertsEnabled = quotesOn),
            onDailyEnabled = {},
            onDailyMinutes = {},
            onFeastEnabled = {},
            onFeastMinutes = {},
            onQuoteEnabled = {},
            onQuoteMinutes = {},
            onBack = {},
        )
    }


    private val joyfulSteps = RosarySequenceBuilder.build(MysterySetKind.Joyful)
    private val plateIndex = joyfulSteps.indexOfFirst { it.isPlate }
    private val hailIndex = joyfulSteps.indexOfFirst {
        it.kind == RosaryStepKind.HailMary && it.decadeNumber == 1 && it.hailMaryNumber == 1
    }
    private val decadeEndIndex = joyfulSteps.indexOfFirst { it.closesDecade && it.decadeNumber == 1 }
    private val closingIndex = joyfulSteps.indexOfFirst { it.kind == RosaryStepKind.HailHolyQueen }

    private fun openingLaunch() = baseLaunch()
    private fun intentionLaunch() = baseLaunch().copy(showIntentions = true, seedIntentions = emptyList())
    private fun stepLaunch(start: Int) = baseLaunch().copy(startStep = start.coerceAtLeast(0))
    private fun completionLaunch() = baseLaunch().copy(showCompletion = true, seedIntentions = emptyList(), completionQuoteId = "jp2-contemplate")
    private fun customiseLaunch() = baseLaunch().copy(showCustomise = true)
    private fun michaelLaunch() = baseLaunch().copy(showSaintMichael = true)

    private fun baseLaunch() = PrayLaunch(
        mysterySet = MysterySetKind.Joyful,
        forceFresh = true,
        seedIntentions = listOf("mum" to "For Mum"),
    )

    @Composable
    private fun Pray(launch: PrayLaunch, emptyKeepList: Boolean = false) {
        val store = remember(emptyKeepList) { if (emptyKeepList) emptyStore() else filledStore() }
        PrayScreen(
            launch = launch,
            sessionStore = store,
            quotePreferences = remember { completionQuotePrefs() },
            onClose = {},
        )
    }

    private fun emptyStore(): SessionStore = SessionStore(
        prefs = InMemorySessionPreferences(),
        zone = zone,
    )

    private fun completionQuotePrefs(): MapQuotePreferences {
        val prefs = MapQuotePreferences()
        val index = QuoteCatalog.all.indexOfFirst { it.id == "jp2-favourite" }
        if (index >= 0) prefs.setInt(QuoteCatalog.NEXT_COMPLETION_QUOTE_KEY, index)
        return prefs
    }

    private fun filledStore(
        captureToday: java.time.LocalDate = today,
        /** Days (offsets back from today) with only a finished decade: the grey "Partial" marker. */
        partialOffsets: List<Int> = emptyList(),
    ): SessionStore {
        val start = captureToday.atTime(12, 44).atZone(zone).toInstant().toEpochMilli()
        val sessions = listOf(0, 1, 3, 8).map { offset ->
            val day = captureToday.minusDays(offset.toLong())
            val at = day.atTime(12, 44).atZone(zone).toInstant().toEpochMilli()
            CompletedPrayerSession(
                mysterySet = MysterySetKind.entries[offset % MysterySetKind.entries.size],
                startedAtEpochMs = at,
                completedAtEpochMs = at + 21 * 60 * 1000,
                duration = 21 * 60.0,
                intentionTitle = "For Mum",
            )
        }
        val keys = sessions.map {
            java.time.Instant.ofEpochMilli(it.completedAtEpochMs).atZone(zone).toLocalDate().toString()
        }.toSet()
        val now = captureToday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val dayMs = 86_400_000L
        val intentions = listOf(
            OfferIntention(id = "int-peace", title = "Peace in the world", category = IntentionCategory.World, accent = IntentionAccent.Purple, emoji = "⛪", createdAtEpochMs = now),
            OfferIntention(id = "int-grandma", title = "For Grandma's recovery", category = IntentionCategory.Someone, accent = IntentionAccent.SkyBlue, emoji = "👥", createdAtEpochMs = now - dayMs * 30, lastCarriedAtEpochMs = now - dayMs * 7),
            OfferIntention(id = "int-patience", title = "Patience with my family", category = IntentionCategory.Personal, accent = IntentionAccent.MintGreen, emoji = "❤️", createdAtEpochMs = now - dayMs * 30, lastCarriedAtEpochMs = now - 3_600_000L),
        )
        val decades = partialOffsets.mapIndexed { i, offset ->
            val day = captureToday.minusDays(offset.toLong())
            app.rosaryguide.core.data.journey.CompletedDecadeSession(
                id = "decade-$i",
                decade = 2,
                completedAtEpochMs = day.atTime(8, 0).atZone(zone).toInstant().toEpochMilli(),
            )
        }
        return SessionStore(
            prefs = InMemorySessionPreferences(
                completed = sessions,
                dayKeys = keys,
                intentions = intentions,
                journey = app.rosaryguide.core.data.journey.JourneyState(completedDecades = decades),
            ),
            zone = zone,
        )
    }

    companion object {
        private val OUT = System.getenv("PARITY_OUT") ?: "/workspace/android/shots/parity"
        /** Font scale for the iOS accessibility-size streak sheet ref (Android largest, 2.0). */
        private const val IOS_AX_SCALE = 2.0f
        /** Mid-animation splash frame, like the iOS fresh-install-splash ref. */
        private const val IOS_SPLASH_PROGRESS = 0.5f
        private val TAB_ROOTS = setOf(
            "today", "learn", "learn-faq", "learn-search", "learn-search-empty",
            "learn-mystery-detail", "rosary-prayers", "all-prayers", "prayer-reader",
            "feasts", "feasts-empty", "feast-detail", "feast-related-prayers",
            "feast-patronages", "feast-scripture",
            "profile", "profile-empty", "profile-backup",
            "all-intentions", "archived-intentions", "archived-intentions-empty",
            "prayer-journey-milestones", "prayer-journey-history", "prayer-journey-history-streaks",
            "papal-intention-detail", "intention-detail", "delete-intention",
            "journey-prayer-sheet", "journey-day-sheet",
        )
        private val PopeMonthIntentionFallback = app.rosaryguide.core.data.journey.PopeMonthIntention(
            yearMonth = "2026-11",
            title = "For the prevention of suicide",
            note = "That those who are struggling might find hope.",
        )
    }
}
