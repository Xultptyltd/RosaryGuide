package app.rosaryguide.feature.profile

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import app.rosaryguide.core.designsystem.theme.PageStyle
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.data.journey.JourneyPrayerDetailFacts
import app.rosaryguide.core.data.navigation.NavigationIa
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.HorizontalDivider
import app.rosaryguide.core.data.journey.JourneyDayDetail
import app.rosaryguide.core.data.journey.JourneyDayEntry
import app.rosaryguide.core.data.journey.JourneyDuration
import app.rosaryguide.core.data.journey.HistoryCalendarMarker
import app.rosaryguide.core.data.journey.JourneyMilestones
import app.rosaryguide.core.data.session.OfferedIntentions
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.designsystem.R
import app.rosaryguide.core.designsystem.component.GuideDetailTopBar
import app.rosaryguide.core.designsystem.component.GuideSectionLabel
import app.rosaryguide.core.designsystem.component.SectionBand
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.Hairline
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.OrdinalWord
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val HistoryMonthsPerPage = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JourneyScreen(
    sessionStore: SessionStore,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale,
    firstWeekday: Int,
    startOnHistory: Boolean,
    initialDay: LocalDate?,
    onBack: () -> Unit,
    openPrayerSheet: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val completed by sessionStore.completedSessions.collectAsState()
    val dayKeys by sessionStore.completedDayKeys.collectAsState()
    val journey by sessionStore.journey.collectAsState()
    val milestones = remember(completed, dayKeys, journey) { sessionStore.journeyMilestones() }
    var historyTab by remember { mutableStateOf(startOnHistory) }
    var selectedDay by remember { mutableStateOf(initialDay) }
    var selectedHistoryRow by remember { mutableStateOf<JourneyHistoryRow?>(null) }
    var didOpenPrayerSheet by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(openPrayerSheet, completed) {
        if (openPrayerSheet && !didOpenPrayerSheet && completed.isNotEmpty()) {
            val session = completed.firstOrNull { it.mysterySet == MysterySetKind.Joyful } ?: completed.first()
            val date = java.time.Instant.ofEpochMilli(session.completedAtEpochMs).atZone(zone).toLocalDate()
            val durationText = JourneyDuration.reliable(session.duration)?.let { JourneyDuration.text(it) }
            selectedHistoryRow = JourneyHistoryRow(
                date = date,
                label = session.mysterySet.shortName + " Mysteries",
                status = durationText?.let { "Rosary completed · $it" } ?: "Rosary completed",
                intentionCount = null,
                durationText = durationText,
                mysterySet = session.mysterySet,
                decade = null,
                completedAtEpochMs = session.completedAtEpochMs,
                startedAtEpochMs = session.startedAtEpochMs,
                durationSeconds = session.duration,
                intentionTitles = emptyList(),
            )
            didOpenPrayerSheet = true
        }
    }
    var historyMonthsShown by remember { mutableIntStateOf(HistoryMonthsPerPage) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }

    // iOS Journey sits on the ambient page wash (same as the Profile hub), not plain white.
    androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxSize()) {
    app.rosaryguide.core.designsystem.component.AppPageBackground()
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        GuideDetailTopBar(
            title = if (historyTab) "History" else "Milestones",
            onBack = onBack,
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            milkyOnPlain = true,
            chevronBack = true,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .guideScreenMargins()
                .padding(top = RosarySpace.lg),
        ) {
        val tabs = listOf("Milestones", "History")
        ProfileCapsuleControl(
            options = tabs,
            selectedIndex = if (historyTab) 1 else 0,
            onSelect = { historyTab = it == 1 },
        )
        Spacer(Modifier.height(RosarySpace.xl))
        if (historyTab) {
            HistoryTab(
                sessionStore = sessionStore,
                today = today,
                zone = zone,
                locale = locale,
                firstWeekday = firstWeekday,
                visibleMonth = visibleMonth,
                onShiftMonth = { visibleMonth = visibleMonth.plusMonths(it.toLong()) },
                monthsShown = historyMonthsShown,
                onShowMore = { historyMonthsShown += HistoryMonthsPerPage },
                onOpenDay = { selectedDay = it },
                onOpenRow = { selectedHistoryRow = it },
            )
        } else {
            MilestonesTab(
                milestones = milestones,
                hasPrayer = dayKeys.isNotEmpty() || completed.isNotEmpty(),
            )
        }
        }
    }
    }

    val day = selectedDay
    if (day != null) {
        val entries = JourneyDayDetail.entries(
            dayKey = day.toString(),
            sessions = completed,
            decades = journey.completedDecades,
            prayedDayKeys = dayKeys,
            zone = zone,
        )
        ModalBottomSheet(
            onDismissRequest = { selectedDay = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bg,
            dragHandle = { app.rosaryguide.core.designsystem.component.GuideSheetDragHandle() },
        ) {
            HistoryDaySheet(date = day, entries = entries, locale = locale)
        }
    }

    val historyRow = selectedHistoryRow
    if (historyRow != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedHistoryRow = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bg,
            dragHandle = { app.rosaryguide.core.designsystem.component.GuideSheetDragHandle() },
        ) {
            JourneyPrayerDetailSheet(row = historyRow, zone = zone, locale = locale)
        }
    }
}

@Composable
private fun MilestonesTab(milestones: JourneyMilestones, hasPrayer: Boolean) {
    val palette = LocalThemePalette.current
    val stage = milestoneStage(milestones, hasPrayer)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = RosarySpace.xl),
    ) {
        // iOS summaryCard: padding xl; the stage row, then an lg gap and the overall progress bar.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(RosarySpace.containerRadius))
                // iOS guideCard on the grouped page: white card with the 1 pt rim.
                .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Grouped))
                .border(Hairline.thickness, palette.cardSurfaceStroke, RoundedCornerShape(RosarySpace.containerRadius))
                .padding(RosarySpace.xl),
            verticalArrangement = Arrangement.spacedBy(RosarySpace.lg),
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.accentTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_milestone_leaf),
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.width(RosarySpace.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(stage.first, style = RosaryType.headingSecondaryPray, color = palette.ink)
                Spacer(Modifier.height(RosarySpace.sm))
                Text(
                    "${milestones.earnedCount} of ${milestones.items.size} milestones completed",
                    style = RosaryType.captionPray,
                    color = palette.dim,
                )
            }
        }
        MilestoneProgressBar(milestones.earnedCount.toFloat() / maxOf(1, milestones.items.size))
        }
        milestones.orderedCategories.forEach { category ->
            SectionBand()
            // iOS: strong section label, then cards stacked with Space.md.
            Column {
                GuideSectionLabel(text = category.title, strong = true)
                // Label ink → first card icon is 32 pt on iOS; Android's label line box runs
                // ~4.6 dp taller, so the md gap is trimmed here only.
                Spacer(Modifier.height(RosarySpace.md - 4.6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.md)) {
                    milestones.items.filter { it.category == category }.forEach { item ->
                        MilestoneRow(item)
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val palette = LocalThemePalette.current
    // iOS ProgressView: 4 pt capsule track, accent fill.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(palette.strokeRegular),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.accent),
        )
    }
}

/** iOS JourneyMilestoneCard: 44 pt accent circle with a white line glyph, title + count or date, tick when done. */
@Composable
fun MilestoneRow(item: JourneyMilestones.Item, modifier: Modifier = Modifier) {
    val palette = LocalThemePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RosarySpace.containerRadius))
            .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Grouped))
            .border(Hairline.thickness, palette.cardSurfaceStroke, RoundedCornerShape(RosarySpace.containerRadius))
            .padding(RosarySpace.lg),
        verticalAlignment = if (item.completed) Alignment.CenterVertically else Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(milestoneGlyph(item.symbol)),
                contentDescription = null,
                tint = palette.onAccent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(RosarySpace.md))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RosarySpace.sm)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    item.title,
                    style = RosaryType.bodyPray.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                    color = palette.ink,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                if (!item.completed) {
                    Spacer(Modifier.width(RosarySpace.xs))
                    Text(item.progressText, style = RosaryType.captionPray, color = palette.textSecondary, modifier = Modifier.alignByBaseline())
                }
            }
            val earned = item.earnedAtEpochMs
            if (item.completed && earned != null) {
                val done = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
                    .format(Instant.ofEpochMilli(earned).atZone(ZoneId.systemDefault()))
                Text("Completed $done", style = RosaryType.captionPray, color = palette.textSecondary)
            } else if (!item.completed) {
                MilestoneProgressBar(item.progress.toFloat())
            }
        }
        if (item.completed) {
            Spacer(Modifier.width(RosarySpace.md))
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Completed",
                tint = palette.accentText,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun HistoryTab(
    sessionStore: SessionStore,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale,
    firstWeekday: Int,
    visibleMonth: YearMonth,
    onShiftMonth: (Int) -> Unit,
    monthsShown: Int,
    onShowMore: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenRow: (JourneyHistoryRow) -> Unit,
) {
    val palette = LocalThemePalette.current
    val sessions = sessionStore.completed
    val decades = sessionStore.completedDecades
    val dayKeys = sessionStore.completedDayKeys.value
    val prayerTimeByDay = sessionStore.prayerTimeByDay
    val cutoff = YearMonth.from(today).minusMonths((monthsShown - 1).toLong()).atDay(1)

    val sessionDates = sessions.map { Instant.ofEpochMilli(it.completedAtEpochMs).atZone(zone).toLocalDate() }
    val decadeDates = decades.map {
        Instant.ofEpochMilli(it.startedAtEpochMs ?: it.completedAtEpochMs).atZone(zone).toLocalDate()
    }
    val prayedDays = (
        sessionDates +
            dayKeys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
        ).toSet()
    val partialDays = decadeDates.filter { it !in prayedDays }.toSet()

    val rows = buildList {
        for (session in sessions) {
            val date = Instant.ofEpochMilli(session.completedAtEpochMs).atZone(zone).toLocalDate()
            if (date.isBefore(cutoff)) continue
            val durationText = JourneyDuration.reliable(session.duration)?.let { JourneyDuration.text(it) }
            val status = durationText?.let { "Rosary completed · $it" } ?: "Rosary completed"
            add(
                JourneyHistoryRow(
                    date = date,
                    label = session.mysterySet.shortName + " Mysteries",
                    status = status,
                    intentionCount = OfferedIntentions.countText(session.allIntentionTitles),
                    durationText = durationText,
                    mysterySet = session.mysterySet,
                    decade = null,
                    completedAtEpochMs = session.completedAtEpochMs,
                    startedAtEpochMs = session.startedAtEpochMs,
                    durationSeconds = session.duration,
                    intentionTitles = session.allIntentionTitles,
                ),
            )
        }
        for (decade in decades) {
            val epoch = decade.startedAtEpochMs ?: decade.completedAtEpochMs
            val date = Instant.ofEpochMilli(epoch).atZone(zone).toLocalDate()
            if (date.isBefore(cutoff)) continue
            val durationText = JourneyDuration.reliable(decade.duration)?.let { JourneyDuration.text(it) }
            val roman = runCatching { OrdinalWord.roman(decade.decade) }.getOrDefault(decade.decade.toString())
            val status = durationText?.let { "Decade $roman prayed · $it" } ?: "Decade $roman prayed"
            val set = MysterySetKind.entries.find { it.name.equals(decade.mysterySet, ignoreCase = true) }
            add(
                JourneyHistoryRow(
                    date = date,
                    label = mysterySetTitle(decade.mysterySet) ?: "Decade $roman",
                    status = status,
                    intentionCount = OfferedIntentions.countText(decade.intentionTitles),
                    durationText = durationText,
                    mysterySet = set,
                    decade = decade.decade,
                    completedAtEpochMs = decade.completedAtEpochMs,
                    startedAtEpochMs = decade.startedAtEpochMs,
                    durationSeconds = decade.duration,
                    intentionTitles = decade.intentionTitles,
                ),
            )
        }
        val covered = (sessionDates + decadeDates).toSet()
        for (key in dayKeys) {
            val date = runCatching { LocalDate.parse(key) }.getOrNull() ?: continue
            if (date.isBefore(cutoff) || date in covered) continue
            add(
                JourneyHistoryRow(
                    date = date,
                    label = "Rosary prayed",
                    // iOS legacy row: "Rosary prayed", "Rosary completed".
                    status = "Rosary completed",
                    intentionCount = null,
                    durationText = null,
                    mysterySet = null,
                    decade = null,
                    completedAtEpochMs = date.atStartOfDay(zone).toInstant().toEpochMilli(),
                    startedAtEpochMs = null,
                    durationSeconds = null,
                    intentionTitles = emptyList(),
                ),
            )
        }
    }.sortedByDescending { it.date }

    // iOS `groupedHistoryRows`: Today, Yesterday, This week, This month, Last month, N months ago.
    val grouped = rows
        .groupBy { app.rosaryguide.core.data.journey.JourneyHistoryPeriod.of(it.date, today, firstWeekday) }
        .mapValues { (_, items) -> items.sortedByDescending { it.completedAtEpochMs } }
        .toList()
        .sortedByDescending { it.first.sortDate }
    val oldest = (dayKeys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() } + sessionDates + decadeDates)
        .minOrNull()
    val hasOlder = oldest != null && oldest.isBefore(cutoff)

    val monthStart = visibleMonth.atDay(1)
    val monthEnd = visibleMonth.atEndOfMonth()
    fun inVisibleMonth(date: LocalDate) = !date.isBefore(monthStart) && !date.isAfter(monthEnd)
    val monthRosaries = (sessionDates.filter(::inVisibleMonth).toSet() +
        dayKeys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.filter(::inVisibleMonth)).size
    val monthStandaloneDecades = decadeDates.filter { inVisibleMonth(it) && it !in prayedDays }.size
    val monthDecadeCount = monthRosaries * 5 + monthStandaloneDecades
    val monthDuration = prayerTimeByDay.entries
        .mapNotNull { (key, value) ->
            val date = runCatching { LocalDate.parse(key) }.getOrNull() ?: return@mapNotNull null
            if (inVisibleMonth(date)) JourneyDuration.dayTotal(value) else null
        }
        .sum()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = RosarySpace.xl),
        // iOS History: calendar, then the list with `.padding(.top, AppTheme.sectionGap)` (44).
        verticalArrangement = Arrangement.spacedBy(RosarySpace.section),
    ) {
        JourneyMonthCalendar(
            visibleMonth = visibleMonth,
            today = today,
            locale = locale,
            firstWeekday = firstWeekday,
            prayedDays = prayedDays,
            partialDays = partialDays,
            monthRosaries = monthRosaries,
            monthDecadeCount = monthDecadeCount,
            monthDurationText = if (monthDuration > 0) JourneyDuration.text(monthDuration) else "—",
            onShiftMonth = onShiftMonth,
            onOpenDay = onOpenDay,
        )

        // iOS History: a VStack(spacing: xl) of period groups, each a GuideSectionLabel
        // (strong) 12 above its rows, rows 8 apart.
        Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.xl)) {
        if (sessions.isEmpty() && decades.isEmpty() && dayKeys.isEmpty()) {
            Text(
                "Your completed Rosaries and decades will appear here.",
                style = RosaryType.bodyPray,
                color = palette.dim,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(RosarySpace.containerRadius))
                    .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Grouped))
                    .border(Hairline.thickness, palette.cardSurfaceStroke, RoundedCornerShape(RosarySpace.containerRadius))
                    .padding(RosarySpace.lg),
            )
        } else {
            if (rows.isEmpty()) {
                Text(
                    "No prayers in the last $monthsShown months.",
                    style = RosaryType.bodyPray,
                    color = palette.dim,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(RosarySpace.containerRadius))
                        .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Grouped))
                        .border(Hairline.thickness, palette.cardSurfaceStroke, RoundedCornerShape(RosarySpace.containerRadius))
                        .padding(RosarySpace.lg),
                )
            }
            grouped.forEach { (period, items) ->
                Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.md)) {
                    GuideSectionLabel(text = period.title, strong = true, bottomPadding = 0.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.sm)) {
                        items.forEach { row ->
                            JourneyHistoryRowCard(
                                row = row,
                                onClick = {
                                    when (NavigationIa.journeySheetForHistoryRow()) {
                                        NavigationIa.JourneySheet.PrayerDetail -> onOpenRow(row)
                                        NavigationIa.JourneySheet.DayDetail -> onOpenDay(row.date)
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (hasOlder) {
                OutlinedButton(
                    onClick = onShowMore,
                    shape = RoundedCornerShape(RosarySpace.containerRadius),
                    border = BorderStroke(1.dp, palette.strokeRegular),
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Text("Show more", style = RosaryType.bodyPray, color = palette.ink)
                }
            } else if (oldest != null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = RosarySpace.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Your prayer history starts here", style = RosaryType.captionPray, color = palette.dim)
                    Text(
                        oldest.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale)),
                        style = RosaryType.captionPray,
                        color = palette.dim,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun JourneyMonthCalendar(
    visibleMonth: YearMonth,
    today: LocalDate,
    locale: Locale,
    firstWeekday: Int,
    prayedDays: Set<LocalDate>,
    partialDays: Set<LocalDate>,
    monthRosaries: Int,
    monthDecadeCount: Int,
    monthDurationText: String,
    onShiftMonth: (Int) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val palette = LocalThemePalette.current
    val title = visibleMonth.month.getDisplayName(TextStyle.FULL, locale)
        .replaceFirstChar { it.titlecase(locale) } + " ${visibleMonth.year}"
    val weekdayNames = listOf("S", "M", "T", "W", "T", "F", "S")
    val start = ((firstWeekday - 1) % 7 + 7) % 7
    val labels = (0 until 7).map { weekdayNames[(start + it) % 7] }
    val first = visibleMonth.atDay(1)
    // java.time DayOfWeek: Mon=1..Sun=7. Convert to 0=Sun..6=Sat to match labels.
    val firstDowSundayBased = first.dayOfWeek.value % 7 // Sunday=0
    val lead = (firstDowSundayBased - start + 7) % 7
    val daysInMonth = visibleMonth.lengthOfMonth()
    val cells: List<LocalDate?> = buildList {
        repeat(lead) { add(null) }
        for (d in 1..daysInMonth) add(visibleMonth.atDay(d))
        val trailing = (7 - size % 7) % 7
        repeat(trailing) { add(null) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RosarySpace.containerRadius))
            .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Grouped))
            .border(Hairline.thickness, palette.cardSurfaceStroke, RoundedCornerShape(RosarySpace.containerRadius))
            .padding(RosarySpace.lg),
        verticalArrangement = Arrangement.spacedBy(RosarySpace.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = { onShiftMonth(-1) },
                // iOS: chevron in a 40 pt control frame with the 44 pt minimum hit target.
                modifier = Modifier.size(44.dp).semantics { contentDescription = "Previous month" },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = palette.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                title,
                style = RosaryType.bodyPray,
                color = palette.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { onShiftMonth(1) },
                // iOS: chevron in a 40 pt control frame with the 44 pt minimum hit target.
                modifier = Modifier.size(44.dp).semantics { contentDescription = "Next month" },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        // iOS compact grid: weekday row and 32 pt week rows, 4 pt apart.
        Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.xs)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(
                    label,
                    // iOS `TypeRole.caption(weight: .medium)`.
                    style = RosaryType.captionPray.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                    color = palette.dim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RosarySpace.sm),
            ) {
                week.forEach { date ->
                    val prayed = date != null && date in prayedDays
                    val partial = date != null && !prayed && date in partialDays
                    val isToday = date == today
                    val isFuture = date != null && date.isAfter(today)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 32.dp)
                            .then(
                                if (date != null && !isFuture) {
                                    Modifier.clickable { onOpenDay(date) }
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (date != null) {
                            val marker = HistoryCalendarMarker.resolve(prayed, partial, isToday)
                            val marked = marker != HistoryCalendarMarker.None
                            Box(
                                modifier = Modifier
                                    .size(if (marked) 32.dp else 28.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when (marker) {
                                            HistoryCalendarMarker.BlueOutline ->
                                                Modifier.border(BorderStroke(2.dp, palette.accent), CircleShape)
                                            HistoryCalendarMarker.GreyOutline ->
                                                Modifier.border(BorderStroke(2.dp, palette.textSecondary), CircleShape)
                                            HistoryCalendarMarker.None -> Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    // iOS calendarCaptionMedium on today, prayed and partial days.
                                    style = if (isToday || prayed || partial) RosaryType.calendarCaptionMedium else RosaryType.calendarCaption,
                                    color = if (isFuture) palette.futureDayText else palette.ink,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        Row(
            // iOS legend, hairline and stats each sit 4 pt lower (.padding(.top, xs)).
            modifier = Modifier.padding(top = RosarySpace.xs),
            horizontalArrangement = Arrangement.spacedBy(RosarySpace.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JourneyLegendDot("Completed", partial = false)
            JourneyLegendDot("Partial", partial = true)
        }
        Box(
            modifier = Modifier
                .padding(top = RosarySpace.xs)
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.strokeSubtle),
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = RosarySpace.xs)) {
            JourneyInlineStat(
                value = monthRosaries.toString(),
                label = if (monthRosaries == 1) "Rosary" else "Rosaries",
                modifier = Modifier.weight(1f),
            )
            // iOS JourneyMetricDivider: hair at 55%, hairline wide, 44 + 4 tall.
            Box(
                modifier = Modifier
                    .width(Hairline.thickness)
                    .height(48.dp)
                    .background(palette.hair.copy(alpha = 0.55f)),
            )
            JourneyInlineStat(
                value = monthDecadeCount.toString(),
                label = if (monthDecadeCount == 1) "Decade" else "Decades",
                modifier = Modifier.weight(1f),
            )
            // iOS JourneyMetricDivider: hair at 55%, hairline wide, 44 + 4 tall.
            Box(
                modifier = Modifier
                    .width(Hairline.thickness)
                    .height(48.dp)
                    .background(palette.hair.copy(alpha = 0.55f)),
            )
            JourneyInlineStat(
                value = monthDurationText,
                label = "Prayer time",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun JourneyLegendDot(title: String, partial: Boolean) {
    val palette = LocalThemePalette.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(RosarySpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .border(BorderStroke(2.dp, if (partial) palette.textSecondary else palette.accent), CircleShape),
        )
        Text(title, style = RosaryType.captionPray, color = palette.dim)
    }
}

@Composable
private fun JourneyInlineStat(value: String, label: String, modifier: Modifier = Modifier) {
    val palette = LocalThemePalette.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RosarySpace.xs)) {
        Text(value, style = RosaryType.bodyPray, color = palette.ink)
        Text(label, style = RosaryType.captionPray, color = palette.textSecondary)
    }
}

@Composable
fun HistoryDaySheet(
    date: LocalDate,
    entries: List<JourneyDayEntry>,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val rosaries = entries.count { it.kind == JourneyDayEntry.Kind.Rosary || it.kind == JourneyDayEntry.Kind.RecordedDay }
    val decades = entries.size - rosaries
    val parts = buildList {
        if (rosaries > 0) add(if (rosaries == 1) "1 Rosary" else "$rosaries Rosaries")
        if (decades > 0) add(if (decades == 1) "1 decade" else "$decades decades")
        JourneyDayDetail.totalDuration(entries)?.let { add(JourneyDuration.text(it)) }
    }
    val summary = if (parts.isEmpty()) "Nothing prayed" else parts.joinToString(" · ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .guideScreenMargins()
            // iOS GuideHalfSheetChrome: medium detent (half the screen), xxl top under the
            // overlaid grabber; header title/subtitle spacing sm, then xl to the entries.
            .heightIn(min = (LocalConfiguration.current.screenHeightDp / 2).dp)
            .padding(top = RosarySpace.xxl - HalfSheetGrabberHeight, bottom = RosarySpace.xl),
    ) {
        Text(JourneyDayDetail.heading(date, locale), style = RosaryType.headingPrimaryPray, color = palette.ink)
        Spacer(Modifier.height(RosarySpace.sm))
        Text(summary, style = RosaryType.captionPray, color = palette.textSecondary)
        Spacer(Modifier.height(RosarySpace.xl))
        if (entries.isEmpty()) {
            Text(
                "No prayer recorded on this day.",
                style = RosaryType.supportingLabelPray,
                color = palette.dim,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(RosarySpace.containerRadius))
                    .background(palette.surface)
                    .padding(RosarySpace.lg),
            )
        } else {
            entries.forEach { entry ->
                HistoryDayEntryRow(entry)
                Spacer(Modifier.height(RosarySpace.sm))
            }
        }
    }
}

@Composable
private fun HistoryDayEntryRow(entry: JourneyDayEntry) {
    val palette = LocalThemePalette.current
    val title = entry.mysterySet?.let { "${it.shortName} Mysteries" } ?: "Rosary prayed"
    val time = entry.completedAtEpochMs?.let { epoch ->
        DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("en-AU"))
            .format(Instant.ofEpochMilli(epoch).atZone(ZoneId.of("Australia/Perth")))
    }
    val status = when (entry.kind) {
        JourneyDayEntry.Kind.Rosary -> time?.let { "Rosary · finished $it" } ?: "Rosary"
        JourneyDayEntry.Kind.Decade -> time?.let { "Decade · $it" } ?: "Decade"
        JourneyDayEntry.Kind.RecordedDay -> "Prayed before times and mysteries were recorded"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RosarySpace.containerRadius))
            .background(palette.surface)
            .padding(RosarySpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // iOS MysterySetIcon: 44 pt accent circle with the set's white line glyph.
        val set = entry.mysterySet
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (set != null) palette.accent else palette.accentTint),
            contentAlignment = Alignment.Center,
        ) {
            if (set != null) {
                val glyph = when (set) {
                    MysterySetKind.Joyful -> app.rosaryguide.feature.profile.R.drawable.ic_journey_mystery_joyful
                    MysterySetKind.Luminous -> app.rosaryguide.feature.profile.R.drawable.ic_journey_mystery_luminous
                    MysterySetKind.Sorrowful -> app.rosaryguide.feature.profile.R.drawable.ic_journey_mystery_sorrowful
                    MysterySetKind.Glorious -> app.rosaryguide.feature.profile.R.drawable.ic_journey_mystery_glorious
                }
                Icon(
                    painter = painterResource(glyph),
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(if (set == MysterySetKind.Sorrowful) 42.dp else 34.dp),
                )
            } else {
                Text("✦", style = RosaryType.bodyPray, color = palette.ink)
            }
        }
        Spacer(Modifier.width(RosarySpace.md))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RosarySpace.xs)) {
            Text(title, style = RosaryType.bodyPray, color = palette.ink)
            Text(status, style = RosaryType.captionPray, color = palette.textSecondary)
            OfferedIntentions.countText(entry.intentionTitles)?.let {
                Text(it, style = RosaryType.captionPray, color = palette.textSecondary)
            }
        }
        entry.duration?.let {
            Text(JourneyDuration.text(it), style = RosaryType.captionPray.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = palette.ink)
        }
    }
}


private val HalfSheetGrabberHeight = 9.dp

private fun mysterySetTitle(raw: String?): String? {
    val kind = MysterySetKind.entries.find { it.name.equals(raw, ignoreCase = true) } ?: return null
    return "${kind.shortName} Mysteries"
}

private fun milestoneGlyph(symbol: String): Int = when (symbol) {
    "circle.dotted" -> R.drawable.ic_milestone_circle_dotted
    "calendar" -> R.drawable.ic_milestone_calendar
    "leaf" -> R.drawable.ic_milestone_leaf
    "sparkles" -> R.drawable.ic_milestone_sparkles
    "person.2" -> R.drawable.ic_milestone_people
    "building" -> R.drawable.ic_milestone_building
    "cross" -> R.drawable.ic_milestone_cross
    else -> R.drawable.ic_milestone_circle_dotted
}

data class JourneyHistoryRow(
    val date: LocalDate,
    val label: String,
    val status: String,
    val intentionCount: String?,
    val durationText: String?,
    val mysterySet: MysterySetKind?,
    val decade: Int?,
    val completedAtEpochMs: Long,
    val startedAtEpochMs: Long?,
    val durationSeconds: Double?,
    val intentionTitles: List<String>,
)

@Composable
fun JourneyPrayerDetailSheet(
    row: JourneyHistoryRow,
    zone: ZoneId,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val facts = JourneyPrayerDetailFacts.from(
        mysterySet = row.mysterySet,
        decade = row.decade,
        completedAtEpochMs = row.completedAtEpochMs,
        startedAtEpochMs = row.startedAtEpochMs,
        durationSeconds = row.durationSeconds,
        intentionTitles = row.intentionTitles,
        zone = zone,
        locale = locale,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .guideScreenMargins()
            .heightIn(min = (LocalConfiguration.current.screenHeightDp / 2).dp)
            .padding(top = RosarySpace.xxl - HalfSheetGrabberHeight, bottom = RosarySpace.xl)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        row.mysterySet?.let { set ->
            JourneyMysteryThumb(set = set)
            Spacer(Modifier.height(RosarySpace.md))
        }
        Text(facts.title, style = RosaryType.headingPrimaryPray, color = palette.ink)
        Spacer(Modifier.height(RosarySpace.xs))
        Text(facts.subtitle, style = RosaryType.captionPray, color = palette.textSecondary)
        Spacer(Modifier.height(RosarySpace.xl))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(RosarySpace.containerRadius))
                .background(palette.surface)
                .padding(horizontal = RosarySpace.lg),
        ) {
            facts.facts.forEachIndexed { index, fact ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(fact.label, style = RosaryType.bodyPray, color = palette.textSecondary)
                    Spacer(Modifier.width(RosarySpace.md))
                    Text(
                        fact.value,
                        style = RosaryType.bodyPray,
                        color = if (fact.value == "Not recorded") palette.dim else palette.ink,
                        textAlign = TextAlign.End,
                    )
                }
                if (index < facts.facts.lastIndex) {
                    HorizontalDivider(
                    thickness = Hairline.thickness, color = palette.hair)
                }
            }
        }
        Spacer(Modifier.height(RosarySpace.xl))
        GuideSectionLabel(text = "Offered for", strong = true, style = RosaryType.bodyPray)
        Spacer(Modifier.height(RosarySpace.md))
        if (facts.intentionTitles.isEmpty()) {
            Text(facts.emptyIntentionsLabel, style = RosaryType.bodyPray, color = palette.dim)
        } else {
            facts.intentionTitles.forEach { title ->
                Text(
                    title,
                    style = RosaryType.bodyPray,
                    color = palette.ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(RosarySpace.containerRadius))
                        .background(palette.surface)
                        .padding(RosarySpace.lg),
                )
                Spacer(Modifier.height(RosarySpace.sm))
            }
        }
    }
}


/**
 * iOS `JourneyHistoryRow`: the set's icon, title and status (and intention count), with a
 * prayed tick for a Rosary or a small accent ring for a decade on the trailing edge.
 */
@Composable
private fun JourneyHistoryRowCard(row: JourneyHistoryRow, onClick: () -> Unit) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardSurface(app.rosaryguide.core.designsystem.theme.PageStyle.Grouped))
            .border(Hairline.thickness, palette.cardSurfaceStroke, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Journey history row" }
            .padding(RosarySpace.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RosarySpace.md),
    ) {
        val set = row.mysterySet
        if (set != null) {
            JourneyMysteryThumb(set)
        } else {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.accentTint),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(RosarySpace.xs),
        ) {
            Text(row.label, style = RosaryType.bodyPray, color = palette.ink)
            Text(row.status, style = RosaryType.captionPray, color = palette.textSecondary)
            row.intentionCount?.let {
                Text(it, style = RosaryType.captionPray, color = palette.textSecondary, maxLines = 1)
            }
        }
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (row.decade == null) {
                app.rosaryguide.core.designsystem.component.PrayedTick(
                    size = 21.dp,
                    color = palette.accent,
                    modifier = Modifier.semantics { contentDescription = "Completed" },
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .border(2.dp, palette.accent, CircleShape)
                        .semantics { contentDescription = "Partial prayer" },
                )
            }
        }
    }
}

@Composable
private fun JourneyMysteryThumb(set: MysterySetKind, size: androidx.compose.ui.unit.Dp = 56.dp) {
    val palette = LocalThemePalette.current
    val res = when (set) {
        MysterySetKind.Joyful -> R.drawable.ic_mystery_joyful
        MysterySetKind.Luminous -> R.drawable.ic_mystery_luminous
        MysterySetKind.Sorrowful -> R.drawable.ic_mystery_sorrowful
        MysterySetKind.Glorious -> R.drawable.ic_mystery_glorious
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.mysteryIconFill),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.mysteryIconGlyph),
            modifier = Modifier.size(size * 0.8f),
        )
    }
}
