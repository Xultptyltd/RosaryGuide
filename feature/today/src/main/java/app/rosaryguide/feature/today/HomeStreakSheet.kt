package app.rosaryguide.feature.today

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import app.rosaryguide.core.designsystem.theme.PageStyle
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.first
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
    val noneLabel = stringResource(app.rosaryguide.feature.today.R.string.home_streak_none)
    // iOS `guideHitTarget()` centres the flame and number in the 44 pt hit target.
    Row(
        modifier = modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = if (prayer.current <= 0) noneLabel else prayer.headerAccessibilityLabel()
            },
        verticalAlignment = Alignment.CenterVertically,
        // iOS HStack(spacing: 3); the drawable and the digit's side bearings add the rest
        // of the 5 pt glyph gap measured on iOS.
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
    ) {
        // SF `flame.fill` at 15 pt semibold draws a 12.7 x 16 pt glyph (iOS 1b97d1c, 3x).
        Image(
            painter = painterResource(R.drawable.ic_streak_flame_fill),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.accentText),
            modifier = Modifier.size(width = 14.1.dp, height = 17.1.dp),
        )
        // iOS d49d6c6: at 0 the "0" is still laid out but invisible, so the control keeps its
        // size, tap target and the flame's position; it is left out of the semantics.
        Text(
            text = prayer.current.toString(),
            style = RosaryType.bodyPray.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = palette.accentText,
            modifier = if (prayer.current > 0) Modifier else Modifier.alpha(0f).clearAndSetSemantics {},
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
    // ModalBottomSheet shows at the half stop when the sheet is taller than half the screen.
    // iOS opens at `.large`, so once the show animation has brought the sheet up, raise it to
    // expanded. The half stop stays available by dragging down.
    LaunchedEffect(startHalf, sheetState) {
        if (!startHalf) {
            androidx.compose.runtime.snapshotFlow { sheetState.currentValue }
                .first { it == SheetValue.PartiallyExpanded }
            androidx.compose.runtime.snapshotFlow { sheetState.isAnimationRunning }.first { !it }
            if (sheetState.currentValue == SheetValue.PartiallyExpanded) sheetState.expand()
        }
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

/**
 * Status bar height from the platform `status_bar_height` dimen, used when the sheet's dialog
 * window reports zero insets (as Robolectric does).
 */
@Composable
private fun rememberStatusBarResourceHeight(): Dp {
    val context = LocalView.current.context
    val density = LocalDensity.current
    val px = remember(context) {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        if (id > 0) context.resources.getDimensionPixelSize(id) else 0
    }
    return with(density) { px.toDp() }
}

/** Height of the SF symbol frame above the card title (iOS 1b97d1c, measured). */
private val StreakCardSymbolFrame = 28.dp

/** GuideSheetDragHandle height (5 dp top padding + 4 dp grabber). */
private val SheetGrabberHeight = 9.dp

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

    // iOS `.large` detent: the expanded sheet fills the screen below the status bar, with Done
    // pinned at the bottom, even though the content is shorter.
    // The sheet's dialog window reports no insets, so fall back to the platform status bar
    // height when the inset is zero.
    val statusBarTop = maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        rememberStatusBarResourceHeight(),
    )
    // iOS `.large` detent stops below the status bar; the sheet sizes to its content, so cap
    // the content height at the window height minus the status bar.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val density = LocalDensity.current
    val sheetHeight = if (constraints.hasBoundedHeight) {
        (with(density) { constraints.maxHeight.toDp() } - statusBarTop).coerceAtLeast(0.dp)
    } else {
        Dp.Unspecified
    }
    // iOS pins Done to the bottom of the visible sheet at both detents. At the half stop
    // the Material sheet pushes the bottom of this box below the window, so lift the Done
    // bar by however much of the box is off screen.
    val rootView = LocalView.current.rootView
    var boxBottomPx by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (sheetHeight != Dp.Unspecified) Modifier.height(sheetHeight) else Modifier)
            .onGloballyPositioned { boxBottomPx = it.positionInWindow().y + it.size.height },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = layout.sheetPadding)
                // iOS `guideSheetInsets` top is 32 from the sheet top; iOS overlays the drag
                // indicator, while the Material sheet stacks it (5 + 4 dp) above the content.
                .padding(top = layout.sheetPaddingTop - SheetGrabberHeight)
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
                // iOS VStackLayout: each card is `.frame(maxWidth: .infinity)`, full width.
                Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.lg)) {
                    StreakCard(title = "Rosary prayed", stats = prayer, flame = true, tinted = true, modifier = Modifier.fillMaxWidth())
                    StreakCard(title = "App opened", stats = appOpen, flame = false, tinted = false, modifier = Modifier.fillMaxWidth())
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
                // iOS GuideSectionLabel has no bottom padding: label to strip is exactly 12.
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
                .graphicsLayer {
                    val offScreen = boxBottomPx - rootView.height
                    translationY = if (rootView.height > 0 && offScreen > 0f) -offScreen else 0f
                }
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
    // iOS `guideCard(fill: tinted ? stepNumberFill : nil)`: the untinted card takes the card
    // surface for the page (white on the light sheet), not the grey `surface` token.
    val fill = if (tinted) palette.stepNumberFill else palette.cardSurface(PageStyle.Grouped)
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
        // iOS `guideSymbol(size: 22, weight: .semibold, relativeTo: .title2)`: the SF symbol's
        // frame is ~28 pt tall, with the glyph 2 pt (flame) / 2.7 pt (bolt) below its top.
        // Glyph boxes measured on iOS 1b97d1c at 3x: flame 18.3 x 23.7, bolt 16 x 24.7.
        val k = app.rosaryguide.core.designsystem.theme.symbolScale()
        Box(Modifier.height(StreakCardSymbolFrame * k)) {
            if (flame) {
                Image(
                    painter = painterResource(R.drawable.ic_streak_flame_fill),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.accentText),
                    // The flame vector has 3/61 side and 2/76 top insets around the glyph.
                    modifier = Modifier
                        .padding(start = 1.dp * k, top = 1.dp * k)
                        .size(width = 20.3.dp * k, height = 25.4.dp * k),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.ic_streak_bolt),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.accentText),
                    modifier = Modifier
                        .padding(start = 3.dp * k, top = 2.7.dp * k)
                        .size(width = 16.dp * k, height = 25.dp * k),
                )
            }
        }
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
