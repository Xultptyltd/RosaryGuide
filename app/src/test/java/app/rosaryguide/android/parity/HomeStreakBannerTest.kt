package app.rosaryguide.android.parity

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.rosaryguide.core.data.journey.StreakStats
import app.rosaryguide.feature.today.TodayScreen
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home streak control (0 hides the number) and the special-day line's full stop before "Back to today". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    application = Application::class,
    sdk = [34],
    qualifiers = RobolectricDeviceQualifiers.Pixel7,
)
class HomeStreakBannerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun home(streak: Int, day: LocalDate = LocalDate.of(2026, 12, 9)) {
        composeRule.setContent {
            TodayScreen(
                prayerStreak = StreakStats(current = streak, best = maxOf(streak, 1)),
                onViewAllFeasts = {},
                onFeastClick = {},
                onPray = {},
                today = day,
            )
        }
        composeRule.waitForIdle()
    }

    private fun descriptions(): List<String> =
        composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
            val out = mutableListOf<String>()
            fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
                n.config.getOrNull(SemanticsProperties.ContentDescription)?.let { out += it }
                n.children.forEach(::walk)
            }
            walk(root)
            out
        }

    @Test
    fun streakZeroHidesNumberAndSaysNoStreakYet() {
        home(0)
        composeRule.onNodeWithText("0").assertDoesNotExist()
        assertTrue(descriptions().toString(), descriptions().contains("No streak yet"))
    }

    @Test
    fun streakPositiveShowsNumber() {
        home(4)
        composeRule.onNodeWithText("4").assertExists()
        assertTrue(descriptions().toString(), descriptions().any { it.startsWith("Prayer streak, 4") })
    }

    private fun allText(): List<String> =
        composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
            val out = mutableListOf<String>()
            fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
                n.config.getOrNull(SemanticsProperties.Text)?.let { t -> out += t.joinToString("") { it.text } }
                n.children.forEach(::walk)
            }
            walk(root)
            out
        }

    @Test
    fun seasonalSundayLineEndsWithFullStopBeforeBackToToday() {
        // First Sunday of Advent 2026: "Many pray the Joyful Mysteries on Sundays of Advent".
        home(4, LocalDate.of(2026, 11, 29))
        val line = allText().firstOrNull { it.contains("Back to today") }
        assertEquals("Many pray the Joyful Mysteries on Sundays of Advent. Back to today", line)
    }

    @Test
    fun feastLineKeepsSingleFullStopBeforeBackToToday() {
        home(4, LocalDate.of(2026, 12, 25))
        val line = allText().firstOrNull { it.contains("Back to today") }
        assertTrue(line ?: "none", line != null && line.endsWith("at Christmas. Back to today") && !line.contains(".."))
    }
}
