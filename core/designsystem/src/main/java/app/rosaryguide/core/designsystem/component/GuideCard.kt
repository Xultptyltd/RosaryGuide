package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.theme.PageStyle
import app.rosaryguide.core.designsystem.theme.ThemePalette

/**
 * iOS `GuideCardChrome` / `guideSurface`: a solid [ThemePalette.cardSurface] fill with a rim of
 * [ThemePalette.cardSurfaceStroke] (8% ink in light, 7% white in dark). iOS strokes 1 pt centred
 * on the edge and clips to the card, so only the inner half (0.5 pt) shows; [CardStrokeWidth]
 * draws that visible half directly.
 *
 * [outlineInDark] is iOS `guideArtCard`: in dark mode art-led cards (Home mystery and feast
 * cards, the Learn mystery tiles) drop the fill and keep only the rim.
 */
fun Modifier.guideCard(
    palette: ThemePalette,
    shape: Shape,
    on: PageStyle = PageStyle.Grouped,
    outlineInDark: Boolean = false,
): Modifier {
    val fill = if (outlineInDark && palette.isDark) Color.Transparent else palette.cardSurface(on)
    return this
        .clip(shape)
        .background(fill)
        .border(CardStrokeWidth, palette.cardSurfaceStroke, shape)
}

/** The visible inner half of iOS `Component.panelStrokeWidth` (1 pt, clipped to the card). */
val CardStrokeWidth = 0.5.dp
