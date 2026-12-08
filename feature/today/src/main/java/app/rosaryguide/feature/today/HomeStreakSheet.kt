package app.rosaryguide.feature.today

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rosaryguide.core.data.journey.PrayerRhythm
import app.rosaryguide.core.data.journey.StreakStats
import app.rosaryguide.core.designsystem.R
import app.rosaryguide.core.designsystem.component.GuidePrimaryButton
import app.rosaryguide.core.designsystem.component.GuideSectionDivider
import app.rosaryguide.core.designsystem.component.GuideSectionLabel
import app.rosaryguide.core.designsystem.component.GuideSheetDragHandle
import app.rosaryguide.core.designsystem.component.GuideTextButton
import app.rosaryguide.core.designsystem.component.PrayerRhythmWeekStrip
import app.rosaryguide.core.designsystem.component.WeekStripDay
import app.rosaryguide.core.designsystem.theme.Hairline
import app.rosaryguide.core.designsystem.theme.LocalGuideLayout
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.designsystem.theme.isAccessibilitySize

/**
 * Compact prayer-streak mark in the Home hero, top-left. A plain flame and
 * number — no capsule — opens the Prayer streaks sheet.
 * Port of iOS `HomeStreakControl`.
 */
@Composable
fun HomeStreakControl(
    prayer: StreakStats,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    Row(
        modifier = modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = prayer.headerAccessibilityLabel() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_rhythm_flame),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.accentText),
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = prayer.current.toString(),
            style = RosaryType.bodyPray.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = palette.accentText,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerStreaksSheet(
    prayer: StreakStats,
    appOpen: StreakStats,
    rhythm: PrayerRhythm,
    daysThisYear: Int,
    onDismiss: () -> Unit,
    onViewHistory: () -> Unit,
    startHalf: Boolean = false,
) {
    val palette = LocalThemePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    LaunchedEffect(startHalf) {
        if (startHalf) sheetState.partialExpand() else sheetState.expand()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bg,
        shape = RoundedCornerShape(topStart = RosarySpace.containerRadius, topEnd = RosarySpace.containerRadius),
        dragHandle = { GuideSheetDragHandle() },
    ) {
        PrayerStreaksSheetContent(
            prayer = prayer,
            appOpen = appOpen,
            rhythm = rhythm,
            daysThisYear = daysThisYear,
            onDone = onDismiss,
            onViewHistory = onViewHistory,
        )
    }
}

@Composable
fun PrayerStreaksSheetContent(
    prayer: StreakStats,
    appOpen: StreakStats,
    rhythm: PrayerRhythm,
    daysThisYear: Int,
    onDone: () -> Unit,
    onViewHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val layout = LocalGuideLayout.current
    val stackCards = isAccessibilitySize()
    val margin = layout.screenMargin

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = layout.sheetPadding)
                // iOS `guideSheetInsets` top is 32, below the drag indicator.
                .padding(top = layout.sheetPaddingTop)
                // Room for the pinned Done bar plus the nav-bar inset.
                .padding(bottom = 120.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(RosarySpace.xl),
        ) {
            Text(
                text = "Prayer streaks",
                style = RosaryType.headingSecondaryPray.copy(fontWeight = FontWeight.Medium),
                color = palette.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            )

            if (stackCards) {
                Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.lg)) {
                    StreakCard(title = "Rosary prayed", stats = prayer, flame = true, tinted = true)
                    StreakCard(title = "App opened", stats = appOpen, flame = false, tinted = false)
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(RosarySpace.md),
                    verticalAlignment = Alignment.Top,
                ) {
                    StreakCard(
                        title = "Rosary prayed",
                        stats = prayer,
                        flame = true,
                        tinted = true,
                        modifier = Modifier.weight(1f),
                    )
                    StreakCard(
                        title = "App opened",
                        stats = appOpen,
                        flame = false,
                        tinted = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.md)) {
                GuideSectionLabel(text = "This week", strong = true)
                val weekDays = rhythm.currentWeek.mapIndexed { index, day ->
                    WeekStripDay(
                        label = rhythm.weekdayLabels.getOrElse(index) { "" },
                        prayed = day.prayed,
                        isToday = day.isToday,
                        isFuture = day.isFuture,
                    )
                }
                val weekLabel = "This week. " + weekDays.joinToString(". ") { day ->
                    val state = when {
                        day.prayed -> "prayed"
                        day.isToday -> "today"
                        day.isFuture -> "upcoming"
                        else -> "no prayer recorded"
                    }
                    "${day.label}: $state"
                }
                PrayerRhythmWeekStrip(
                    days = weekDays,
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = weekLabel },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.lg)) {
                GuideTextButton(
                    title = "View prayer history",
                    onClick = onViewHistory,
                    modifier = Modifier.semantics { contentDescription = "View prayer history" },
                )
                GuideSectionDivider(
                    modifier = Modifier.layout { measurable, constraints ->
                        val extra = margin.roundToPx()
                        val width = constraints.maxWidth + extra * 2
                        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                        layout(constraints.maxWidth, placeable.height) {
                            placeable.place(-extra, 0)
                        }
                    },
                )
                StreakStatsBlock(weekRun = rhythm.weekRun, daysThisYear = daysThisYear)
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(palette.bg)
                .navigationBarsPadding()
                .padding(horizontal = margin)
                .padding(vertical = RosarySpace.md),
        ) {
            GuidePrimaryButton(title = "Done", onClick = onDone)
        }
    }
}

@Composable
private fun StreakCard(
    title: String,
    stats: StreakStats,
    flame: Boolean,
    tinted: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    val fill = if (tinted) palette.stepNumberFill else palette.surface
    val stroke = palette.ink.copy(alpha = if (palette.isDark) 0.12f else 0.07f)
    Column(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, stroke, shape)
            .padding(RosarySpace.lg)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title, ${StreakStats.days(stats.current)}, ${StreakStats.bestDaysLabel(stats.best)}"
            },
        verticalArrangement = Arrangement.spacedBy(RosarySpace.sm),
    ) {
        Image(
            painter = painterResource(if (flame) R.drawable.ic_rhythm_flame else R.drawable.ic_streak_bolt),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.accentText),
            modifier = Modifier.size(22.dp),
        )
        Text(title, style = RosaryType.supportingLabelPray, color = palette.dim)
        Text(
            text = StreakStats.days(stats.current),
            style = RosaryType.headingPrimaryPray,
            color = palette.ink,
            maxLines = 1,
        )
        Text(
            text = StreakStats.bestDaysLabel(stats.best),
            style = RosaryType.captionPray,
            color = palette.dim,
        )
    }
}

@Composable
private fun StreakStatsBlock(weekRun: Int, daysThisYear: Int) {
    val palette = LocalThemePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.lg)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(RosarySpace.xs),
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "${StreakStats.weeksInARowLabel(weekRun)}. Prayed at least once each week"
            },
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(RosarySpace.sm),
            ) {
                Text(
                    text = weekRun.toString(),
                    style = RosaryType.headingPrimaryPray,
                    color = palette.ink,
                )
                Text(
                    text = StreakStats.weeksInARowPhrase(weekRun),
                    style = RosaryType.bodyPray,
                    color = palette.ink,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                text = "Prayed at least once each week",
                style = RosaryType.captionPray,
                color = palette.dim,
            )
        }
        HorizontalDivider(thickness = Hairline.thickness, color = palette.hair)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(RosarySpace.sm),
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "$daysThisYear ${StreakStats.daysPrayedThisYearPhrase(daysThisYear)}"
            },
        ) {
            Text(
                text = daysThisYear.toString(),
                style = RosaryType.headingPrimaryPray,
                color = palette.ink,
            )
            Text(
                text = StreakStats.daysPrayedThisYearPhrase(daysThisYear),
                style = RosaryType.bodyPray,
                color = palette.ink,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}
