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
 * iOS card chrome, matched to pixels sampled from the iOS 1b97d1c refs (3x):
 *
 * - Solid cards (`guideSurface`): iOS overlays a 1 pt `shape.stroke(cardSurfaceStroke)` centred
 *   on the edge (8% ink light / 7% white dark). Sampled Learn prayer tile, dark: outside black,
 *   (44,44,46) then (36,36,38), inside #1C1C1E: the visible rim is 1 pt (3 px) because the
 *   half outside the card is drawn on the page. Light: (235,235,235) on (248,248,250) outside
 *   and white inside. So [CardStrokeWidth] is 1 dp (not the clipped 0.5 dp half).
 * - Art cards ([outlineInDark], iOS `guideArtCard`): in dark mode iOS drops the fill and adds a
 *   1 pt `strokeBorder` of `ink.opacity(0.12)` inside the edge. Sampled Learn mystery tile:
 *   (31,36,46) over a (0,6,17) page, i.e. white at 0.12, 3 px wide.
 */
fun Modifier.guideCard(
    palette: ThemePalette,
    shape: Shape,
    on: PageStyle = PageStyle.Grouped,
    outlineInDark: Boolean = false,
): Modifier {
    val fill = if (outlineInDark && palette.isDark) Color.Transparent else palette.cardSurface(on)
    val artOutline = outlineInDark && palette.isDark
    val stroke = if (artOutline) palette.ink.copy(alpha = ArtCardStrokeAlphaDark) else palette.cardSurfaceStroke
    return this
        .clip(shape)
        .background(fill)
        .border(CardStrokeWidth, stroke, shape)
}

/** iOS `Component.panelStrokeWidth`: 1 pt, drawn in full (see the note above). */
val CardStrokeWidth = 1.dp

/** iOS `GuideCardChrome(stroke: true)` dark rim on art cards: `ink.opacity(0.12)`. */
private const val ArtCardStrokeAlphaDark = 0.12f
