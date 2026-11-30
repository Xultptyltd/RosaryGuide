package app.rosaryguide.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.theme.LocalThemePalette

/**
 * The iOS 26 `Toggle` drawn by the app (`.tint(palette.success)`), measured from the
 * iPhone 17 Pro Max refs: a 63 × 28 pt track with a 37 × 24 pt pill thumb inset 2 pt.
 * On: system green. Off: systemFill (#E9E9EA light, #39393D dark).
 */
@Composable
fun GuideSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalThemePalette.current
    val offTrack = if (palette.isDark) Color(0xFF39393D) else Color(0xFFE9E9EA)
    val track by animateColorAsState(if (checked) palette.success else offTrack, label = "switchTrack")
    val thumbX by animateDpAsState(if (checked) TrackWidth - ThumbWidth - Inset * 2 else 0.dp, label = "switchThumb")
    val pill = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier
                },
            )
            .size(TrackWidth, TrackHeight)
            .clip(pill)
            .background(if (enabled) track else track.copy(alpha = track.alpha * 0.5f))
            .padding(Inset),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbX)
                .dropShadow(pill, Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.12f), offset = DpOffset(0.dp, 1.dp)))
                .size(ThumbWidth, TrackHeight - Inset * 2)
                .clip(pill)
                .background(Color.White),
        )
    }
}

private val TrackWidth = 63.dp
private val TrackHeight = 28.dp
private val ThumbWidth = 37.dp
private val Inset = 2.dp
