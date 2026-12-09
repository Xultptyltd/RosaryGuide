package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Port of iOS `PrayedTick`: SF `checkmark.circle.fill` in one colour. The tick is cut
 * out of the disc, so the surface behind shows through (white on light, black on dark),
 * as the monochrome SF symbol renders.
 *
 * [size] is the SF point size. At 21 pt the iOS disc measures 20.7 pt across, so the
 * disc diameter is 0.985 × [size]; the tick points were measured off the iOS 1b97d1c
 * Prayer streaks sheet at 3x.
 */
@Composable
fun PrayedTick(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val unit = this.size.minDimension / 21f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(color = color, radius = 10.35f * unit, center = c)
        val tick = Path().apply {
            moveTo(c.x - 4.0f * unit, c.y + 0.8f * unit)
            lineTo(c.x - 1.0f * unit, c.y + 4.2f * unit)
            lineTo(c.x + 4.1f * unit, c.y - 3.9f * unit)
        }
        drawPath(
            path = tick,
            color = Color.Black,
            style = Stroke(width = 1.85f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.Clear,
        )
    }
}

/** iOS `AppTheme.PrayerPreview.tickSize`. */
val PrayedTickSize: Dp = 21.dp
