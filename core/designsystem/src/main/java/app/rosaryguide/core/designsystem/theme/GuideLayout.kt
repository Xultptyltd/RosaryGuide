package app.rosaryguide.core.designsystem.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Screen-template layout metrics, ported from iOS `AppTheme.Layout` (`7f1b9b7`).
 *
 * Compact values match today's phone spacing. Regular values apply only when
 * the container is at least [GuideLayout.wideRegularMinWidth] (1024 dp) — iPad-class
 * widths. Phones, including landscape, stay compact, so replacing gutter literals
 * with these tokens does not change the phone layout.
 */
@Immutable
data class GuideLayoutMetrics(
    val screenMargin: Dp,
    val sectionSpacing: Dp,
    val stackSpacing: Dp,
    val cardPadding: Dp,
    /** Null means no readable-column cap (iOS `.infinity`). */
    val readableWidth: Dp?,
    val sheetPadding: Dp,
    val sheetPaddingTop: Dp,
    val sheetPaddingBottom: Dp,
) {
    /**
     * Column cap for a screen that already had a typographic max width.
     * Compact keeps [preferred]; wide regular uses [readableWidth].
     */
    fun readableWidth(preferred: Dp? = null): Dp? {
        if (readableWidth != null) return readableWidth
        return preferred
    }
}

object GuideLayout {
    /** Minimum container width at which regular (tablet-class) metrics apply. */
    val wideRegularMinWidth: Dp = 1024.dp

    const val articlePreferredWidthDp = 576
    const val learnPreferredWidthDp = 560
    const val settingsPreferredWidthDp = 640

    val articlePreferredWidth: Dp = articlePreferredWidthDp.dp
    val learnPreferredWidth: Dp = learnPreferredWidthDp.dp
    val settingsPreferredWidth: Dp = settingsPreferredWidthDp.dp

    val compact = GuideLayoutMetrics(
        screenMargin = 16.dp,
        sectionSpacing = 44.dp,
        stackSpacing = 12.dp,
        cardPadding = 16.dp,
        readableWidth = null,
        sheetPadding = 16.dp,
        sheetPaddingTop = 32.dp,
        sheetPaddingBottom = 24.dp,
    )

    val regular = GuideLayoutMetrics(
        screenMargin = 24.dp,
        sectionSpacing = 48.dp,
        stackSpacing = 16.dp,
        cardPadding = 20.dp,
        readableWidth = 720.dp,
        sheetPadding = 24.dp,
        sheetPaddingTop = 32.dp,
        sheetPaddingBottom = 32.dp,
    )

    /**
     * iOS `Layout.metrics(sizeClass:width:)`. [regularSizeClass] is the horizontal
     * size class being regular. Regular metrics also require width ≥ 1024.
     */
    fun metrics(regularSizeClass: Boolean, widthDp: Float): GuideLayoutMetrics {
        if (regularSizeClass && widthDp >= wideRegularMinWidth.value) return regular
        return compact
    }

    /** iOS `Layout.metrics(width:)`: width ≥ 1024 counts as regular. */
    fun metrics(widthDp: Float): GuideLayoutMetrics =
        metrics(regularSizeClass = widthDp >= wideRegularMinWidth.value, widthDp = widthDp)

    /** iOS `AppTheme.gutter(for:)`. */
    fun gutter(widthDp: Float): Dp = metrics(widthDp).screenMargin
}

val LocalGuideLayout = staticCompositionLocalOf { GuideLayout.compact }

@Composable
fun guideLayoutForWindow(): GuideLayoutMetrics {
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    return GuideLayout.metrics(width)
}

/** Page-edge inset from `guideLayout.screenMargin`. */
@Composable
fun Modifier.guideScreenMargins(): Modifier =
    padding(horizontal = LocalGuideLayout.current.screenMargin)

/** Interior padding for cards and grouped surfaces. */
@Composable
fun Modifier.guideCardPadding(): Modifier =
    padding(LocalGuideLayout.current.cardPadding)

/** Standard sheet content insets (horizontal, top, bottom). */
@Composable
fun Modifier.guideSheetInsets(): Modifier {
    val layout = LocalGuideLayout.current
    return padding(
        PaddingValues(
            start = layout.sheetPadding,
            end = layout.sheetPadding,
            top = layout.sheetPaddingTop,
            bottom = layout.sheetPaddingBottom,
        ),
    )
}
