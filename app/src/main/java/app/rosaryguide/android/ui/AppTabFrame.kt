package app.rosaryguide.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import app.rosaryguide.core.designsystem.component.GuideTabBar
import app.rosaryguide.core.designsystem.component.GuideTabBarScrollEdgeScrim
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace

/**
 * The tab shell every tab screen is drawn in (iOS `TabView` with the floating capsule bar).
 *
 * Only horizontal safe-drawing insets are applied here. Each screen owns its top inset, as on
 * iOS where content runs under the status bar and each navigation bar sits in the safe area.
 * Padding the top here would both paint a solid band behind the status bar and, because
 * `windowInsetsPadding` consumes the inset, change how the screens below lay out (some read
 * the raw inset, some the consumed one), which shifted Learn / Profile / Feasts by −24 dp and
 * the Feasts detail chrome by +52 dp on devices.
 *
 * The Roborazzi parity harness renders tab screens through this same composable.
 */
@Composable
internal fun AppTabFrame(
    onToday: Boolean,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    overlay: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val palette = LocalThemePalette.current
    val background = if (onToday) palette.groupedBackground else palette.bg
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        // Tab floats over content, as on iOS. Clip only the 10 dp margin below the
        // capsule so a bottom CTA cannot peek out under the bar.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = RosarySpace.tabBarBottomMargin)
                .clipToBounds(),
        ) {
            content()
        }
        GuideTabBarScrollEdgeScrim(
            color = background,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        GuideTabBar(
            selectedIndex = selectedIndex,
            onSelected = onSelected,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        // Full-screen covers (walkthrough) sit above the tab bar, as iOS `fullScreenCover`.
        overlay()
    }
}
