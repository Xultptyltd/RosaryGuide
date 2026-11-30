package app.rosaryguide.feature.settings
import app.rosaryguide.core.designsystem.component.SectionBand

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.component.GuideSectionLabel
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.PageStyle
import app.rosaryguide.core.designsystem.theme.Hairline
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.designsystem.theme.isAccessibilitySize
import androidx.compose.foundation.layout.size

@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    carded: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        GuideSectionLabel(
            text = title,
            strong = true,
            icon = icon,
            style = RosaryType.bodyPray,
        )
        // GuideSectionLabel already pads bottom xs (4). Add the rest so the
        // heading-to-rows gap is iOS sectionTitleGap (20) on plain Settings.
        Spacer(
            Modifier.height(
                if (carded) RosarySpace.sectionTitleGap
                else RosarySpace.sectionTitleGap - RosarySpace.xs,
            ),
        )
        if (carded) {
            Column(Modifier.settingsGroupCard()) { content() }
        } else {
            // iOS SettingsRowChrome: the last row of a section (no divider) takes
            // `.padding(.bottom, -Space.lg)`, so the section ends 16 pt above its last row.
            val trim = RosarySpace.lg
            Column(
                Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val height = (placeable.height - trim.roundToPx()).coerceAtLeast(0)
                    layout(placeable.width, height) { placeable.place(0, 0) }
                },
            ) { content() }
        }
    }
}

@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsGroupCard(),
    ) {
        content()
    }
}

@Composable
private fun Modifier.settingsGroupCard(): Modifier {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    return this
        .clip(shape)
        .background(palette.cardSurface(on = PageStyle.Grouped), shape)
        .border(Hairline.thickness, palette.cardSurfaceStroke, shape)
        .padding(horizontal = RosarySpace.md, vertical = 4.dp)
}

@Composable
internal fun settingsSwitchColors(): androidx.compose.material3.SwitchColors {
    val palette = LocalThemePalette.current
    // Keep the M3 on-colour (accent), but lift the off-track so it reads
    // against the card like an iOS switch in the off state.
    val offTrack = if (palette.isDark) Color(0xFF636366) else Color(0xFFC7C7CC)
    val offBorder = if (palette.isDark) Color(0xFF8E8E93) else Color(0xFFB0B0B5)
    return SwitchDefaults.colors(
        checkedTrackColor = palette.accent,
        checkedThumbColor = palette.onAccent,
        checkedBorderColor = palette.accent,
        uncheckedTrackColor = offTrack,
        uncheckedThumbColor = Color.White,
        uncheckedBorderColor = offBorder,
    )
}

/** SF Symbol `repeat` — used on the Each decade section header. */
val SettingsRepeatIcon: ImageVector
    get() = _settingsRepeatIcon ?: ImageVector.Builder(
        name = "SettingsRepeat",
        defaultWidth = 18.dp,
        defaultHeight = 18.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        val s = SolidColor(Color.Black)
        path(
            fill = null,
            stroke = s,
            strokeLineWidth = 2.15f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(17f, 2f)
            lineTo(21f, 6f)
            lineTo(17f, 10f)
            moveTo(3f, 12f)
            verticalLineTo(10f)
            curveTo(3f, 7.79f, 4.79f, 6f, 7f, 6f)
            horizontalLineTo(21f)
            moveTo(7f, 22f)
            lineTo(3f, 18f)
            lineTo(7f, 14f)
            moveTo(21f, 12f)
            verticalLineTo(14f)
            curveTo(21f, 16.21f, 19.21f, 18f, 17f, 18f)
            horizontalLineTo(3f)
        }
    }.build().also { _settingsRepeatIcon = it }

private var _settingsRepeatIcon: ImageVector? = null

/** SF Symbol `moon.stars` — used on the Closing prayers section header. */
val SettingsMoonStarsIcon: ImageVector
    get() = _settingsMoonStarsIcon ?: ImageVector.Builder(
        name = "SettingsMoonStars",
        defaultWidth = 18.dp,
        defaultHeight = 18.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        val s = SolidColor(Color.Black)
        path(fill = s) {
            // Crescent (moon.stars)
            moveTo(12.8f, 3.1f)
            curveTo(9.6f, 3.8f, 7.2f, 6.7f, 7.2f, 10.2f)
            curveTo(7.2f, 14.1f, 10.3f, 17.2f, 14.2f, 17.2f)
            curveTo(16.0f, 17.2f, 17.6f, 16.5f, 18.8f, 15.4f)
            curveTo(17.6f, 18.4f, 14.6f, 20.6f, 11.1f, 20.6f)
            curveTo(6.2f, 20.6f, 2.2f, 16.6f, 2.2f, 11.7f)
            curveTo(2.2f, 7.2f, 5.4f, 3.4f, 9.7f, 2.5f)
            curveTo(10.8f, 2.8f, 11.8f, 3.0f, 12.8f, 3.1f)
            close()
        }
        path(fill = s) {
            // Large star
            moveTo(19.3f, 3.4f)
            lineTo(20.05f, 5.35f)
            lineTo(22.15f, 5.7f)
            lineTo(20.45f, 7.0f)
            lineTo(20.85f, 9.1f)
            lineTo(19.3f, 8.05f)
            lineTo(17.75f, 9.1f)
            lineTo(18.15f, 7.0f)
            lineTo(16.45f, 5.7f)
            lineTo(18.55f, 5.35f)
            close()
        }
        path(fill = s) {
            // Small star
            moveTo(16.6f, 1.2f)
            lineTo(17.05f, 2.3f)
            lineTo(18.2f, 2.5f)
            lineTo(17.3f, 3.2f)
            lineTo(17.5f, 4.35f)
            lineTo(16.6f, 3.75f)
            lineTo(15.7f, 4.35f)
            lineTo(15.9f, 3.2f)
            lineTo(15.0f, 2.5f)
            lineTo(16.15f, 2.3f)
            close()
        }
    }.build().also { _settingsMoonStarsIcon = it }

private var _settingsMoonStarsIcon: ImageVector? = null

@Composable
fun SettingsNavigationRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    value: String? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    external: Boolean = false,
    showChevron: Boolean = true,
) {
    val palette = LocalThemePalette.current
    val color = when {
        !enabled -> palette.dim
        destructive -> palette.destructive
        else -> palette.ink
    }
    val ax = isAccessibilitySize()
    val rowMod = modifier
        .fillMaxWidth()
        .sizeIn(minHeight = 56.dp)
        .clickable(enabled = enabled, onClick = onClick)
    if (ax && value != null) {
        Column(modifier = rowMod) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.padding(end = RosarySpace.md))
                }
                Text(title, style = RosaryType.bodyPray, color = color, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                app.rosaryguide.core.designsystem.component.GuideRowChevron(color = palette.textSecondary)
            }
            Text(value, style = RosaryType.bodyPray, color = palette.dim, modifier = Modifier.padding(top = RosarySpace.xs), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Row(
            modifier = rowMod,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = color,
                    // iOS SettingsRowIcon: 20 pt light SF Symbol in a 24 pt column. The symbol
                    // vectors carry ~2 pt of inset, so a 24 dp box gives the same ~20 dp ink.
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(RosarySpace.lg))
            }
            Text(
                title,
                style = RosaryType.bodyPray,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            Spacer(Modifier.weight(1f).width(RosarySpace.md))
            if (value != null) {
                Text(
                    value,
                    style = RosaryType.bodyPray,
                    color = palette.dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = RosarySpace.sm, end = if (showChevron || external) RosarySpace.sm else 0.dp),
                )
            }
            if (external) {
                Icon(
                    imageVector = SettingsSymbols.arrowUpRight,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(12.dp),
                )
            } else if (showChevron) {
                // iOS chevron.right at 12 pt regular (5.5 × 9.5 pt glyph).
                app.rosaryguide.core.designsystem.component.GuideRowChevron(color = palette.textSecondary)
            }
        }
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalThemePalette.current
    val ax = isAccessibilitySize()
    if (ax) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 56.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = palette.dim, modifier = Modifier.size(22.dp).padding(end = RosarySpace.sm))
                }
            Text(
                title,
                style = RosaryType.bodyPray,
                color = if (enabled) palette.ink else palette.dim,
            )
            }
            app.rosaryguide.core.designsystem.component.GuideSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        }
    } else
    Row(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            // Same 20 pt icon column as SettingsRowChrome (ink, Space.lg to the label).
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.ink,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(RosarySpace.lg))
        }
        Text(
            title,
            style = RosaryType.bodyPray,
            color = if (enabled) palette.ink else palette.dim,
            modifier = Modifier.weight(1f),
        )
        // iOS switch track overhangs the trailing gutter by ~2 pt.
        app.rosaryguide.core.designsystem.component.GuideSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.offset(x = 2.dp),
        )
    }
}

/**
 * iOS SettingsTimeRow: icon + title, then the compact `UIDatePicker` capsule (tertiary
 * system fill, 36 pt tall, ~13 pt side padding, ink time text at ~16.5 pt).
 */
@Composable
fun SettingsTimeRow(
    title: String,
    time: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val palette = LocalThemePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(RosarySpace.lg))
        }
        Text(title, style = RosaryType.bodyPray, color = palette.ink, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(RosarySpace.md))
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(if (palette.isDark) Color(0xFF1C1C1F) else Color(0xFFEFEFF0))
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
                .semantics { contentDescription = title }
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(time, style = RosaryType.bodyPray.copy(fontSize = 16.5.sp), color = palette.ink, maxLines = 1)
        }
    }
}

@Composable
fun SettingsFootnote(text: String, modifier: Modifier = Modifier) {
    val palette = LocalThemePalette.current
    Text(
        text = text,
        style = RosaryType.captionPray,
        color = palette.dim,
        modifier = modifier
            .fillMaxWidth()
            // iOS SettingsFootnote: `.padding(.top, Space.lg − sectionGap)` inside a
            // sectionGap-spaced stack, so it sits Space.lg below the rows.
            .padding(top = RosarySpace.lg, bottom = RosarySpace.md),
    )
}

/**
 * iOS SettingsLastRowTrim: the last row of a DividedRows group lays out Space.lg shorter,
 * content top-aligned (it keeps drawing in the trimmed space).
 */
fun Modifier.settingsLastRowTrim(): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (placeable.height - 16.dp.roundToPx() /* Space.lg */).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, 0) }
}

@Composable
fun SettingsDivider() {
    val palette = LocalThemePalette.current
    // iOS SettingsDivider: separator × 0.72 at 1/3 pt, drawn as an overlay on the bottom
    // of the row above (it adds no height, so rows keep the 56 pt pitch). Sampled from the
    // refs it renders #EEEEEF on white and #1E1E20 on black.
    val color = if (palette.isDark) SettingsDividerDark else SettingsDividerLight
    val thickness = Hairline.thickness
    androidx.compose.foundation.layout.Spacer(
        Modifier
            .fillMaxWidth()
            .height(0.dp)
            .drawBehind {
                val t = thickness.toPx()
                drawRect(color, topLeft = androidx.compose.ui.geometry.Offset(0f, -t), size = androidx.compose.ui.geometry.Size(size.width, t))
            },
    )
}

private val SettingsDividerLight = androidx.compose.ui.graphics.Color(0xFFEEEEEF)
private val SettingsDividerDark = androidx.compose.ui.graphics.Color(0xFF1E1E20)


@Composable
fun SettingsSectionBoundary(modifier: Modifier = Modifier) {
    SectionBand(modifier = modifier)
}
