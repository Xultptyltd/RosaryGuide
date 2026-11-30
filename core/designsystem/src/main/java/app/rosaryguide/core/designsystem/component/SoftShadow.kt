package app.rosaryguide.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A soft drop shadow drawn as stacked translucent round-rects (no RenderEffect / offscreen
 * layer, so it is cheap and safe on every GPU, including the emulator's). [corner] = null
 * means a capsule (half the height). The summed alpha falls off roughly like a blur of
 * [radius].
 */
fun Modifier.softShadow(
    color: Color,
    radius: Dp,
    offsetY: Dp = 0.dp,
    corner: Dp? = null,
    steps: Int = 12,
): Modifier = this.drawBehind {
    val r = radius.toPx()
    val dy = offsetY.toPx()
    val base = color.alpha
    for (i in steps downTo 1) {
        val t = i / steps.toFloat()
        val grow = r * t
        val w = size.width + grow * 2f * 0.5f
        val h = size.height + grow * 2f * 0.5f
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f + dy
        val cr = (corner?.toPx() ?: (size.height / 2f)) + grow * 0.5f
        drawRoundRect(
            color = color.copy(alpha = base / steps * 1.6f * (1f - t * 0.55f)),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(cr, cr),
        )
    }
}
