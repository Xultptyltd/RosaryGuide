package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.theme.LocalThemePalette

/**
 * iOS `guideFooterBackdrop()`: a page-coloured fade behind a pinned footer that reaches
 * Space.xl above it (clear → 55% → 86% → 94% light; 50/82/92% dark).
 */
fun Modifier.guideFooterBackdrop(page: Color, isDark: Boolean): Modifier = this.drawBehind {
    val reach = 24.dp.toPx()
    val a = if (isDark) floatArrayOf(0.50f, 0.82f, 0.92f) else floatArrayOf(0.55f, 0.86f, 0.94f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.22f to page.copy(alpha = a[0]),
            0.48f to page.copy(alpha = a[1]),
            1f to page.copy(alpha = a[2]),
            startY = -reach,
            endY = size.height,
        ),
        topLeft = Offset(0f, -reach),
        size = Size(size.width, size.height + reach),
    )
}

/**
 * iOS GuidePageDots: 18 × 6 pt capsule for the current page, 6 pt dots, Space.sm apart;
 * accent by default with the inactive dots at accent 28%.
 */
@Composable
fun GuidePageDots(
    current: Int,
    count: Int,
    modifier: Modifier = Modifier,
    activeColor: Color? = null,
    inactiveColor: Color? = null,
) {
    val palette = LocalThemePalette.current
    val active = activeColor ?: palette.accent
    val inactive = inactiveColor ?: palette.accent.copy(alpha = 0.28f)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            Box(
                Modifier
                    .width(if (index == current) 18.dp else 6.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (index == current) active else inactive),
            )
        }
    }
}
