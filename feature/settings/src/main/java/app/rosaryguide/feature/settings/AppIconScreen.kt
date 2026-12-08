package app.rosaryguide.feature.settings

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.R
import app.rosaryguide.core.designsystem.component.GuideDetailTopBar
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.model.AppIconOption
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon

@Composable
fun AppIconScreen(
    selected: AppIconOption,
    onSelect: (AppIconOption) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    val cardFill = palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Plain)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg),
    ) {
        GuideDetailTopBar(title = "App icon", onBack = onBack, milkyOnPlain = true, chevronBack = true)
        // iOS SettingsDetailScaffold: contentTop 16 under the bar, sections sectionGap (44) apart.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .guideScreenMargins()
                .padding(top = RosarySpace.lg, bottom = RosarySpace.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconHomePreview(selected = selected)
            Spacer(Modifier.height(RosarySpace.section))
            app.rosaryguide.core.designsystem.component.GuideSectionLabel(
                text = "Available",
                strong = true,
                style = RosaryType.bodyPray,
                modifier = Modifier.fillMaxWidth(),
            )
            // VStack(spacing: lg); the label already pads xs below itself.
            Spacer(Modifier.height(RosarySpace.lg - RosarySpace.xs))
            AppIconOption.entries.forEachIndexed { index, option ->
                val isOn = option == selected
                if (index > 0) Spacer(Modifier.height(RosarySpace.sm))
                // iOS row: HStack(spacing lg) padded md on a guideCard (fill + 1 pt rim).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(cardFill)
                        .border(1.dp, palette.cardSurfaceStroke, shape)
                        .clickable { onSelect(option) }
                        .padding(RosarySpace.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconThumbnail(option, 56.dp)
                    Text(
                        text = option.title,
                        style = RosaryType.bodyPray,
                        color = palette.ink,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = RosarySpace.lg),
                    )
                    if (isOn) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = palette.ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

/** iOS AppIconThumbnail: continuous 22.5% corner with a 1 pt selectionStroke rim. */
@Composable
private fun AppIconThumbnail(option: AppIconOption, size: androidx.compose.ui.unit.Dp) {
    val palette = LocalThemePalette.current
    val corner = RoundedCornerShape(size * 0.225f)
    Image(
        painter = painterResource(previewOf(option)),
        contentDescription = null,
        modifier = Modifier
            .size(size)
            .clip(corner)
            .border(1.dp, palette.strokeSubtle, corner),
    )
}

private fun previewOf(option: AppIconOption): Int = when (option) {
    AppIconOption.Blue -> R.drawable.icon_preview_blue
    AppIconOption.Black -> R.drawable.icon_preview_black
    AppIconOption.White -> R.drawable.icon_preview_white
}


@Composable
private fun AppIconHomePreview(selected: AppIconOption) {
    // iOS AppIconHomePreview: a phone outline (2 pt selectionStroke, 44 pt top corners) cropped
    // at 236 pt, its screen (bg, 36 pt top corners) inset 8 pt, showing a 4-column grid of
    // 52 pt tiles (column gap 12, row gap 16, padded lg / top xl), all on a guideCard.
    val palette = LocalThemePalette.current
    val card = RoundedCornerShape(RosarySpace.containerRadius)
    val frameShape = RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp)
    val screenShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
    val tile = 52.dp
    val placeholders = listOf("Calendar", "Photos", "Camera", "Mail", "Notes", "Reminders", "Clock")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp)
            .clip(card)
            .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Plain))
            .border(1.dp, palette.cardSurfaceStroke, card)
            .padding(start = RosarySpace.xl, end = RosarySpace.xl, top = RosarySpace.lg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
                .border(2.dp, palette.strokeSubtle, frameShape)
                .padding(start = RosarySpace.sm, end = RosarySpace.sm, top = RosarySpace.sm)
                .clip(screenShape)
                .background(palette.bg)
                .padding(start = RosarySpace.lg, end = RosarySpace.lg, top = RosarySpace.xl),
            verticalArrangement = Arrangement.spacedBy(RosarySpace.lg),
        ) {
            val labels = listOf("Rosary Guide") + placeholders
            labels.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RosarySpace.md),
                    verticalAlignment = Alignment.Top,
                ) {
                    row.forEach { label ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(RosarySpace.xs),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (label == "Rosary Guide") {
                                AppIconThumbnail(selected, tile)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(tile)
                                        .clip(RoundedCornerShape(tile * 0.225f))
                                        .background(palette.surface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PlaceholderGlyph(label, tint = palette.dim)
                                }
                            }
                            Text(
                                text = label,
                                style = RosaryType.captionPray,
                                color = palette.ink,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun PlaceholderGlyph(label: String, tint: Color) {
    // iOS decorativeGridIcon(size: tile × 0.42) ≈ 22 pt glyphs.
    Canvas(Modifier.size(24.dp)) {
        val s = this.size.minDimension
        val stroke = Stroke(width = s * 0.08f, cap = StrokeCap.Round)
        when (label) {
            "Calendar" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.12f, s*0.18f), size = androidx.compose.ui.geometry.Size(s*0.76f, s*0.7f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.1f,s*0.1f), style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.12f, s*0.38f), androidx.compose.ui.geometry.Offset(s*0.88f, s*0.38f), strokeWidth = s*0.08f)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.32f, s*0.08f), androidx.compose.ui.geometry.Offset(s*0.32f, s*0.28f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.68f, s*0.08f), androidx.compose.ui.geometry.Offset(s*0.68f, s*0.28f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
            }
            "Photos" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.08f, s*0.22f), size = androidx.compose.ui.geometry.Size(s*0.84f, s*0.64f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.08f,s*0.08f), style = stroke)
                drawCircle(tint, radius = s*0.08f, center = androidx.compose.ui.geometry.Offset(s*0.32f, s*0.42f), style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.16f, s*0.76f), androidx.compose.ui.geometry.Offset(s*0.42f, s*0.52f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.42f, s*0.52f), androidx.compose.ui.geometry.Offset(s*0.86f, s*0.76f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
            }
            "Camera" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.08f, s*0.3f), size = androidx.compose.ui.geometry.Size(s*0.84f, s*0.56f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.1f,s*0.1f), style = stroke)
                drawCircle(tint, radius = s*0.16f, center = androidx.compose.ui.geometry.Offset(s*0.5f, s*0.56f), style = stroke)
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.38f, s*0.16f), size = androidx.compose.ui.geometry.Size(s*0.24f, s*0.16f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.04f,s*0.04f), style = stroke)
            }
            "Mail" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.08f, s*0.22f), size = androidx.compose.ui.geometry.Size(s*0.84f, s*0.6f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.08f,s*0.08f), style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.08f, s*0.28f), androidx.compose.ui.geometry.Offset(s*0.5f, s*0.52f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.5f, s*0.52f), androidx.compose.ui.geometry.Offset(s*0.92f, s*0.28f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
            }
            "Notes" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.2f, s*0.1f), size = androidx.compose.ui.geometry.Size(s*0.62f, s*0.8f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.08f,s*0.08f), style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.34f, s*0.38f), androidx.compose.ui.geometry.Offset(s*0.68f, s*0.38f), strokeWidth = s*0.07f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.34f, s*0.54f), androidx.compose.ui.geometry.Offset(s*0.68f, s*0.54f), strokeWidth = s*0.07f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.34f, s*0.7f), androidx.compose.ui.geometry.Offset(s*0.56f, s*0.7f), strokeWidth = s*0.07f, cap = StrokeCap.Round)
            }
            "Reminders" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(s*0.2f, s*0.12f), size = androidx.compose.ui.geometry.Size(s*0.6f, s*0.76f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(s*0.08f,s*0.08f), style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.36f, s*0.4f), androidx.compose.ui.geometry.Offset(s*0.46f, s*0.52f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.46f, s*0.52f), androidx.compose.ui.geometry.Offset(s*0.68f, s*0.3f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
            }
            else -> { // Clock
                drawCircle(tint, radius = s*0.4f, center = androidx.compose.ui.geometry.Offset(s*0.5f, s*0.5f), style = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.5f, s*0.5f), androidx.compose.ui.geometry.Offset(s*0.5f, s*0.28f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
                drawLine(tint, androidx.compose.ui.geometry.Offset(s*0.5f, s*0.5f), androidx.compose.ui.geometry.Offset(s*0.72f, s*0.5f), strokeWidth = s*0.08f, cap = StrokeCap.Round)
            }
        }
    }
}
