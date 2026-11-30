package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.theme.LocalThemePalette

/**
 * The iOS 26 NavigationStack back button used by every pushed page with
 * `guideDetailChrome` (native back): a 44 pt glass disc with a soft shadow and a
 * heavier chevron. Measured from the iPhone 17 Pro Max refs: disc 44 pt, left edge
 * 20 pt, chevron 10.7 × 18.3 pt with a ~2.2 pt stroke, centred 1.5 pt left of the disc
 * centre. Light: white disc (slightly translucent over the ambient wash). Dark: #191919
 * with a faint rim (bluish glass over the wash).
 */
@Composable
fun GuideNavBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onWash: Boolean = false,
    contentDescription: String = "Back",
) {
    val palette = LocalThemePalette.current
    val dark = palette.isDark
    val fill = when {
        dark && onWash -> Color.White.copy(alpha = 0.08f)
        dark -> Color(0xFF191919)
        onWash -> Color.White.copy(alpha = 0.82f)
        else -> Color.White
    }
    val rim = if (dark) Color.White.copy(alpha = if (onWash) 0.16f else 0.12f) else Color.Transparent
    Box(
        modifier = modifier
            .size(NavBackDisc)
            .then(
                if (dark) Modifier else Modifier.navGlassShadow(CircleShape),
            )
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, rim, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        GuideBackChevron(color = palette.ink, modifier = Modifier.offset(x = (-1.5).dp))
    }
}

/** iOS `chevron.backward` at the nav-bar weight: 10.7 × 18.3 pt, ~2.2 pt stroke. */
@Composable
fun GuideBackChevron(
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = 10.7.dp,
    height: Dp = 18.3.dp,
    stroke: Dp = 2.2.dp,
) {
    Canvas(modifier.size(width, height)) {
        val s = stroke.toPx()
        val half = s / 2f
        val path = Path().apply {
            moveTo(size.width - half, half)
            lineTo(half, size.height / 2f)
            lineTo(size.width - half, size.height - half)
        }
        drawPath(path, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** iOS nav back disc diameter. */
val NavBackDisc: Dp = 44.dp

/** iOS nav back disc left edge from the screen edge. */
val NavBackLeading: Dp = 20.dp

/**
 * iOS row disclosure `chevron.right` at `guideSymbol(size: 12, weight: .regular)`:
 * 5.5 × 9.5 pt glyph with a ~1.3 pt stroke (measured from the Settings refs).
 */
@Composable
fun GuideRowChevron(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(5.5.dp, 9.5.dp)) {
        val s = 1.3.dp.toPx()
        val half = s / 2f
        val path = Path().apply {
            moveTo(half, half)
            lineTo(size.width - half, size.height / 2f)
            lineTo(half, size.height - half)
        }
        drawPath(path, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * iOS 26 trailing toolbar text button (for example "Edit"): the same glass capsule as
 * [GuideNavBackButton], 44 pt tall, ~17 pt side padding (62 pt wide for "Edit"), accent text at bodySmall medium.
 */
@Composable
fun GuideNavTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalThemePalette.current
    val dark = palette.isDark
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .heightIn(min = NavBackDisc)
            .then(
                if (dark) Modifier else Modifier.navGlassShadow(shape),
            )
            .clip(shape)
            .background(if (dark) Color(0xFF191919) else Color.White)
            .border(1.dp, if (dark) Color.White.copy(alpha = 0.12f) else Color.Transparent, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Text(
            text = text,
            style = app.rosaryguide.core.designsystem.theme.RosaryType.bodyPray.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            ),
            color = if (enabled) palette.accentText else palette.dim,
        )
    }
}

/**
 * iOS 26 toolbar glass shadow in light mode: measured from the refs as a soft ~2–3.5% dip
 * that fades over ~20 pt below the control and ~12 pt above it. Elevation shadows are far
 * fainter on Android, so this draws a blurred drop shadow instead.
 */
private fun Modifier.navGlassShadow(shape: androidx.compose.ui.graphics.Shape): Modifier =
    // Shape is a circle or capsule in both callers, so the capsule default corner fits.
    // Re-measured 30 Nov 2026 (learn-mystery-detail ref): the iOS dip is only ~2% beside
    // the disc and ~3.5% just below it, fading over ~20 pt. 0.11 / 22 dp gave a 12% ring
    // that read as a visible disc edge (band +3.9 dp vs iOS).
    this.softShadow(
        color = Color.Black.copy(alpha = 0.032f),
        radius = 40.dp,
        offsetY = 4.dp,
    )
