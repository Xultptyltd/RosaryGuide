package app.rosaryguide.feature.today

import app.rosaryguide.core.designsystem.component.guideCard
import app.rosaryguide.core.designsystem.theme.LocalGuideLayout
import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import app.rosaryguide.core.data.catalog.MysteryScripture
import app.rosaryguide.core.model.BibleTranslation
import app.rosaryguide.core.model.PrayerLanguage
import app.rosaryguide.core.model.FeastLine
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.withLink

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableIntStateOf
import app.rosaryguide.core.data.catalog.MysteryCatalog
import app.rosaryguide.core.designsystem.component.GuideGlassSurface
import app.rosaryguide.core.designsystem.component.GuideSheetDragHandle
import app.rosaryguide.core.designsystem.component.GuidePageDots
import app.rosaryguide.core.designsystem.component.guideFooterBackdrop
import app.rosaryguide.core.data.navigation.NavigationIa
import app.rosaryguide.core.model.Mystery
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.OrdinalWord
import kotlinx.coroutines.launch

import android.content.Intent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentHeight
import app.rosaryguide.core.designsystem.component.GuideDropdownMenu
import app.rosaryguide.core.designsystem.component.GuideMenuItem
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.rosaryguide.core.designsystem.theme.RosaryFonts
import app.rosaryguide.core.model.AppearancePreference
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.data.art.FeastCoverMath
import app.rosaryguide.core.data.art.FeastSubjects
import app.rosaryguide.core.data.art.SizeF
import app.rosaryguide.core.data.calendar.MysteryCalendar
import app.rosaryguide.core.data.calendar.WeekStart
import app.rosaryguide.core.data.art.ArtCatalog
import app.rosaryguide.core.data.catalog.FeastCatalog
import app.rosaryguide.core.data.catalog.HomeCopy
import app.rosaryguide.core.data.catalog.resolvedTagline
import app.rosaryguide.core.data.notify.NotificationPrompt
import app.rosaryguide.core.designsystem.component.CroppedArt
import app.rosaryguide.core.designsystem.component.GuideOutlineButton
import app.rosaryguide.core.designsystem.component.mysteryPlateDrawableId
import app.rosaryguide.core.designsystem.component.GuideSecondaryButton
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.Canvas
import app.rosaryguide.core.designsystem.component.GuidePrimaryButton
import app.rosaryguide.core.designsystem.component.GuideScreenHeader
import app.rosaryguide.core.designsystem.component.SectionBand
import app.rosaryguide.core.designsystem.component.GuideSectionLabel
import app.rosaryguide.core.designsystem.component.drawableIdByName
import app.rosaryguide.core.designsystem.component.feastHeroDrawableId
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.PageStyle
import app.rosaryguide.core.designsystem.theme.Hairline
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.designsystem.theme.isAccessibilitySize
import app.rosaryguide.core.model.DatedFeast
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onViewAllFeasts: () -> Unit,
    onFeastClick: (DatedFeast) -> Unit,
    onPray: (app.rosaryguide.core.model.MysterySetKind) -> Unit,
    onResumePray: (app.rosaryguide.core.model.MysterySetKind) -> Unit = onPray,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    resumableCta: String? = null,
    /** Set of the resumable Rosary; the continue CTA shows only on that set (iOS `matchingResumableSession`). */
    resumableSet: MysterySetKind? = null,
    /** Sets finished today, keyed to the day each Rosary was credited (iOS `completedToday`). */
    completedTodaySets: Set<MysterySetKind> = emptySet(),
    prayedDayKeys: Set<String> = emptySet(),
    hasAskedForNotifications: Boolean = true,
    onAskedForNotifications: () -> Unit = {},
    onPrayDecade: (MysterySetKind, Int) -> Unit = { set, _ -> onPray(set) },
    openWeekFeastSheet: Boolean = false,
    openMysteryDetailSheet: Boolean = false,
    debugNonce: Long = 0L,
    appearance: AppearancePreference = AppearancePreference.System,
    onAppearance: (AppearancePreference) -> Unit = {},
    /** Prayer language (iOS `settings.language`): mystery titles, fruits and set names follow it. */
    language: PrayerLanguage = PrayerLanguage.English,
    /** Bible translation for the mystery sheet's Scripture (iOS `MysteryScripture.display`). */
    translation: BibleTranslation = BibleTranslation.DEFAULT,
    /**
     * On a feast with its own set, the user chose the weekday set (iOS `DayClock.prefersWeekdaySet`).
     * Shared with Learn; the app resets it when the day changes.
     */
    prefersWeekday: Boolean = false,
    onPrefersWeekdayChange: (Boolean) -> Unit = {},
    prayerStreak: app.rosaryguide.core.data.journey.StreakStats = app.rosaryguide.core.data.journey.StreakStats.empty,
    appOpenStreak: app.rosaryguide.core.data.journey.StreakStats = app.rosaryguide.core.data.journey.StreakStats.empty,
    rhythm: app.rosaryguide.core.data.journey.PrayerRhythm? = null,
    daysThisYear: Int = 0,
    openStreaks: Boolean = false,
    streaksHalf: Boolean = false,
    onViewPrayerHistory: () -> Unit = {},
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val firstWeekday = WeekStart.firstWeekday()
    val assignment = remember(today) { MysteryCalendar.assignment(today) }
    val week = remember(today, firstWeekday) { MysteryCalendar.week(today, firstWeekday) }
    val upcoming = remember(today) { FeastCatalog.upcoming(today, limit = 8) }
    val featured = upcoming.firstOrNull()
    val rest = if (featured == null) emptyList() else upcoming.drop(1).take(2)
    // A new day starts on its own default set (iOS HomeView onChange(of: dayClock.today)).
    var selectedSet by remember(today) { mutableStateOf<MysterySetKind?>(null) }
    fun chooseFeastSet(feastSet: Boolean) {
        selectedSet = null
        onPrefersWeekdayChange(!feastSet)
    }
    val feastLine = assignment.feastLine
    val suggestedSet = assignment.feastSuggestion
    val currentSet = assignment.shownSet(selectedSet, prefersWeekday)
    val todaysSet = assignment.defaultSet(prefersWeekday)
    val isShowingTodayMysteries = currentSet == todaysSet
    fun debugWeekFeast(): DatedFeast? {
        if (!openWeekFeastSheet) return null
        val target = LocalDate.of(2026, 11, 21)
        return FeastCatalog.upcoming(today, limit = 20).firstOrNull {
            it.date == target || it.feast.id.contains("presentation", ignoreCase = true)
        } ?: FeastCatalog.upcoming(today, limit = 8).firstOrNull()
    }
    var weekFeast by remember(openWeekFeastSheet, debugNonce, today) { mutableStateOf(debugWeekFeast()) }
    var pendingFeastDetail by remember { mutableStateOf<DatedFeast?>(null) }
    var showMysterySheet by remember(openMysteryDetailSheet, debugNonce) { mutableStateOf(openMysteryDetailSheet) }
    var lastMysteryIndex by remember(openMysteryDetailSheet, debugNonce) { mutableIntStateOf(0) }
    var showAppearanceMenu by remember { mutableStateOf(false) }

    LaunchedEffect(weekFeast, pendingFeastDetail) {
        val pending = pendingFeastDetail
        if (weekFeast == null && pending != null) {
            onFeastClick(pending)
            pendingFeastDetail = null
        }
    }
    LaunchedEffect(openWeekFeastSheet, today) {
        if (openWeekFeastSheet && weekFeast == null) {
            val target = LocalDate.of(2026, 11, 21)
            weekFeast = FeastCatalog.upcoming(today, limit = 20).firstOrNull {
                it.date == target || it.feast.id.contains("presentation", ignoreCase = true)
            } ?: FeastCatalog.upcoming(today, limit = 8).firstOrNull()
        }
    }
    LaunchedEffect(openMysteryDetailSheet) {
        if (openMysteryDetailSheet) {
            lastMysteryIndex = 0
            showMysterySheet = true
        }
    }

    NotificationPermissionEffect(
        hasAsked = hasAskedForNotifications,
        onAsked = onAskedForNotifications,
    )

    val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.forLanguageTag("en-AU")))
    val matchingResume = resumableCta != null && resumableSet == currentSet
    val ctaTitle = when {
        matchingResume -> resumableCta!!
        currentSet in completedTodaySets -> HomeCopy.PRAY_AGAIN
        isShowingTodayMysteries -> HomeCopy.PRAY_TODAYS_MYSTERIES
        else -> HomeCopy.prayTheMysteries(currentSet)
    }
    val mysteries = MysteryCatalog.mysteries(currentSet)
    val railTitle = if (isShowingTodayMysteries) "Today's mysteries" else currentSet.titleText.primary(language)

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(palette.groupedBackground)) {
        val pageWidth = maxWidth
        val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val screenHeight = LocalConfiguration.current.screenHeightDp.dp
        // Use the device frame, not the iPhone 17 Pro Max's taller 956 pt window, so the
        // first screen still shows "Today's mysteries" and a rail peek above the tab bar.
        val viewport = screenHeight
        val heroBody = RosarySpace.homeHeroHeight(viewport)
        val artworkTop = topInset * 0.6f
        val rawHero = heroBody + topInset + artworkTop
        val heroHeight = (rawHero - 18.dp).coerceAtLeast(460.dp)
        // iOS sizes the hero title from its own width (11.5vw). The parity reference pairs the
        // Pixel 7 (411 dp) with the iPhone 17 Pro Max (440 pt), so scale the width to the
        // reference class before applying the same clamp: 50.6 sp on both reference devices.
        val titleSize = RosarySpace.homeTitleSizeSp(pageWidth.value * RosarySpace.HomeTitleReferenceWidthScale)
        val heroName = ArtCatalog.heroName(currentSet)
        val heroRes = drawableIdByName(context, heroName)
        // iOS HomeView `.guidePageChrome(ambientBackground: true)`: the ambient Marian-blue
        // wash sits behind the page and shows below the (opaque) hero.
        app.rosaryguide.core.designsystem.component.AppPageBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = RosarySpace.tabBarContentClearance),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .background(palette.groupedBackground),
            ) {
                if (heroRes != 0) {
                    val heroPainter = painterResource(heroRes)
                    val src = heroPainter.intrinsicSize
                    CroppedArt(
                        painter = heroPainter,
                        coverForFrame = { frameW, frameH ->
                            ArtCatalog.coverForFocus(
                                sourceWidth = if (src.width.isFinite() && src.width > 1f) src.width else 1280f,
                                sourceHeight = if (src.height.isFinite() && src.height > 1f) src.height else 720f,
                                frameWidth = frameW,
                                frameHeight = frameH,
                                focusX = 0.5f,
                                focusY = 0.28f,
                            )
                        },
                        contentDescription = "${currentSet.shortName} Mysteries",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = artworkTop)
                            .height(heroBody + topInset)
                            .align(Alignment.TopCenter),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                        .background(
                            Brush.verticalGradient(
                                0.00f to palette.groupedBackground.copy(alpha = if (palette.isDark) 0.34f else 0.18f),
                                0.22f to Color.Transparent,
                                0.64f to palette.groupedBackground.copy(alpha = 0.55f),
                                0.86f to palette.groupedBackground,
                                1.00f to palette.groupedBackground,
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = maxOf(topInset, 62.dp), start = LocalGuideLayout.current.screenMargin),
                ) {
                    var showStreaks by remember { mutableStateOf(openStreaks) }
                    HomeStreakControl(
                        prayer = prayerStreak,
                        onClick = { showStreaks = true },
                    )
                    if (showStreaks) {
                        PrayerStreaksSheet(
                            prayer = prayerStreak,
                            appOpen = appOpenStreak,
                            rhythm = rhythm ?: app.rosaryguide.core.data.journey.PrayerRhythm.from(
                                prayedDayStarts = emptySet(),
                                now = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant(),
                                zone = java.time.ZoneId.systemDefault(),
                            ),
                            daysThisYear = daysThisYear,
                            onDismiss = { showStreaks = false },
                            onViewHistory = {
                                showStreaks = false
                                onViewPrayerHistory()
                            },
                            startHalf = streaksHalf,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        // iOS pins the chip to the 62 pt safe-area top (chip ink 77.7 pt on the ref);
                        // same max(statusBars, 62 dp) rule as the Feasts nav.
                        .padding(top = maxOf(topInset, 62.dp), end = RosarySpace.gutter),
                ) {
                    val chipLabel = if (palette.isDark) "Dark" else "Light"
                    val chipShape = RoundedCornerShape(percent = 50)
                    // iOS guideFloatingGlass on the hero, sampled over the artwork: about 82% white
                    // in light, and #3C3C3C at 63% in dark (Android has no live material blur here).
                    val chipFill = if (palette.isDark) Color(0xFF3C3C3C).copy(alpha = 0.63f) else Color.White.copy(alpha = 0.82f)
                    val chipRim = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.72f)
                    Box(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(chipFill, chipShape)
                            .border(Hairline.thickness, chipRim, chipShape)
                            .clickable { showAppearanceMenu = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .semantics { contentDescription = "Appearance" }
                                .padding(horizontal = 14.dp)
                                .heightIn(min = 44.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            // SwiftUI Label(.titleAndIcon) spacing: 10 pt of ink between symbol and title.
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            AppearanceChipIcon(dark = palette.isDark, tint = palette.ink)
                            Text(chipLabel, style = RosaryType.caption.copy(fontWeight = FontWeight.Medium), color = palette.ink)
                        }
                    }
                    GuideDropdownMenu(
                        expanded = showAppearanceMenu,
                        onDismissRequest = { showAppearanceMenu = false },
                    ) {
                        AppearancePreference.entries.forEach { option ->
                            GuideMenuItem(
                                text = option.title,
                                selected = option == appearance,
                                onClick = {
                                    onAppearance(option)
                                    showAppearanceMenu = false
                                },
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = -RosarySpace.homeSheetOverlap)
                    .guideScreenMargins()
                    .padding(top = RosarySpace.sm),
            ) {
                Text(text = dateLabel, style = RosaryType.caption, color = palette.dim)
                Spacer(Modifier.height(RosarySpace.md))
                Text(
                    text = "${currentSet.shortName}\nMysteries",
                    style = TextStyle(
                        color = palette.ink,
                        fontFamily = RosaryFonts.sans,
                        fontWeight = FontWeight.Normal,
                        // Same Instrument Sans file and wght 400 as iOS, but the UIKit title renders
                        // 1.0–1.9% larger ink on the refs ("Sorrowful" 221 × 38 pt vs 219 × 37.3 dp).
                        // Line pitch stays on the unscaled size (62.7 pt).
                        fontSize = (titleSize * HeroTitleInkScale).sp,
                        // iOS GuideDisplayTitle: 1.02 × size is below the face's natural leading, so
                        // UIKit keeps the natural line height (62.7 pt at 50.6 pt = 1.239).
                        lineHeight = (titleSize * RosarySpace.HomeTitleNaturalLineHeight).sp,
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    modifier = Modifier.semantics { contentDescription = "${currentSet.shortName} Mysteries" },
                )
                Spacer(Modifier.height(RosarySpace.md))
                // iOS: on a feast (or Advent/Lent Sunday) with its own set, the feast line takes
                // the subtitle's place while the feast's or the weekday set is showing.
                val showsFeastLine = feastLine != null && suggestedSet != null &&
                    (currentSet == suggestedSet || currentSet == assignment.set)
                if (showsFeastLine && feastLine != null) {
                    val showingFeastSet = currentSet == suggestedSet
                    val linkStyle = androidx.compose.ui.text.TextLinkStyles(
                        androidx.compose.ui.text.SpanStyle(
                            color = palette.ink,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        ),
                    )
                    val text = androidx.compose.ui.text.buildAnnotatedString {
                        append(feastLine.lead)
                        if (showingFeastSet) {
                            append(feastLine.setName)
                        } else {
                            withLink(androidx.compose.ui.text.LinkAnnotation.Clickable("feast-set", linkStyle) { chooseFeastSet(true) }) {
                                append(feastLine.setName)
                            }
                        }
                        append(feastLine.tail)
                        if (showingFeastSet) {
                            // End the sentence with a full stop before "Back to today" (seasonal
                            // Sunday lines have none in the tail); one space before the link.
                            if (!feastLine.tail.trimEnd().endsWith(".")) append(".")
                            append(" ")
                            withLink(androidx.compose.ui.text.LinkAnnotation.Clickable("weekday-set", linkStyle) { chooseFeastSet(false) }) {
                                append(FeastLine.BACK_TO_TODAY_TITLE)
                            }
                        }
                    }
                    Text(
                        text = text,
                        style = RosaryType.body.copy(lineHeight = 21.sp),
                        color = palette.dim,
                        modifier = Modifier.semantics {
                            contentDescription = feastLine.text
                            customActions = listOf(
                                androidx.compose.ui.semantics.CustomAccessibilityAction(
                                    if (showingFeastSet) "Back to today's ${assignment.set.shortName} Mysteries"
                                    else "Pray the ${feastLine.setName}",
                                ) { chooseFeastSet(!showingFeastSet); true },
                            )
                        },
                    )
                } else {
                    Text(
                        text = currentSet.themeSummary,
                        style = RosaryType.body.copy(lineHeight = 21.sp),
                        color = palette.dim,
                    )
                }
                Spacer(Modifier.height(RosarySpace.xl))
                MysterySetPicker(
                    current = currentSet,
                    todaySet = assignment.pickerDotSet,
                    onSelect = { selectedSet = it },
                )
                // Track bottom to button: 22.3 pt on the iOS refs.
                Spacer(Modifier.height(15.dp))
                GuidePrimaryButton(
                    title = ctaTitle,
                    onClick = {
                        if (matchingResume) onResumePray(currentSet) else onPray(currentSet)
                    },
                )
                Spacer(Modifier.height(RosarySpace.xxl))
                GuideSectionLabel(text = railTitle, strong = true)
                Spacer(Modifier.height(RosarySpace.sectionTitleGap))
            }

            val cardWidth = (pageWidth * RosarySpace.mysteryCardWidthFraction)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .offset(y = -RosarySpace.homeSheetOverlap)
                    .guideScreenMargins()
                    .padding(bottom = RosarySpace.sm),
                horizontalArrangement = Arrangement.spacedBy(RosarySpace.md),
            ) {
                mysteries.forEachIndexed { index, mystery ->
                    MysteryRailCard(
                        mystery = mystery,
                        language = language,
                        fallbackArt = heroName,
                        width = cardWidth,
                        onClick = {
                            lastMysteryIndex = index
                            showMysterySheet = true
                        },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = -RosarySpace.homeSheetOverlap)
                    .padding(bottom = RosarySpace.xxl),
            ) {
                SectionBand(fullBleed = false)
                GuideSectionLabel(
                    text = HomeCopy.UPCOMING_FEAST_DAYS,
                    strong = true,
                    modifier = Modifier.guideScreenMargins(),
                )
                if (featured != null) {
                    FeaturedFeastCard(
                        item = featured,
                        today = today,
                        onClick = { onFeastClick(featured) },
                        modifier = Modifier.guideScreenMargins(),
                    )
                    Spacer(Modifier.height(RosarySpace.sm))
                }
                rest.forEach { item ->
                    FeastRow(
                        item = item,
                        onClick = { onFeastClick(item) },
                        modifier = Modifier.guideScreenMargins().padding(vertical = RosarySpace.xs),
                    )
                }
                GuideOutlineButton(
                    title = HomeCopy.VIEW_ALL_FEASTS,
                    onClick = onViewAllFeasts,
                    modifier = Modifier.guideScreenMargins().padding(vertical = RosarySpace.md),
                )

                SectionBand(fullBleed = false)
                GuideSectionLabel(
                    text = HomeCopy.THIS_WEEK,
                    strong = true,
                    modifier = Modifier.guideScreenMargins(),
                )
                week.forEachIndexed { index, (date, dayAssignment) ->
                    val isTodayRow = date == today
                    val nextIsToday = index < week.lastIndex && week[index + 1].first == today
                    WeekGlanceRow(
                        date = date,
                        assignment = dayAssignment,
                        isToday = isTodayRow,
                        prayed = date.toString() in prayedDayKeys,
                        onClick = {
                            when (val action = NavigationIa.weekDayAction(date, dayAssignment.feast)) {
                                is NavigationIa.WeekDayAction.SelectDay -> selectedSet = dayAssignment.set
                                is NavigationIa.WeekDayAction.OpenWeekFeastSheet -> weekFeast = action.feast
                            }
                        },
                        modifier = Modifier.guideScreenMargins(),
                    )
                    if (index < week.lastIndex && !isTodayRow && !nextIsToday) {
                        HorizontalDivider(
                            modifier = Modifier.guideScreenMargins(),
                            color = palette.hair,
                            thickness = Hairline.thickness,
                        )
                    }
                }

                Spacer(Modifier.height(RosarySpace.xxl))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(palette.buttonTertiaryFill)
                            .clickable {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Rosary Guide")
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "I've been praying the Rosary with Rosary Guide. Take a look:\nhttps://rosaryguide.app",
                                    )
                                }
                                context.startActivity(Intent.createChooser(send, "Share Rosary Guide"))
                            }
                            .padding(horizontal = RosarySpace.lg)
                            .heightIn(min = 44.dp)
                            .semantics { contentDescription = "Share Rosary Guide" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Share Rosary Guide", style = RosaryType.body, color = palette.buttonTertiaryText)
                    }
                }
            }
        }
    }

    val feastForSheet = weekFeast
    if (feastForSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { weekFeast = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bg,
            // iOS 26 floats custom-detent sheets 8 pt in from the sides and bottom. Android keeps
            // the sheet full width (the 16 dp it would cost wraps titles on a 411 dp screen) and
            // instead matches the on-screen positions: same top, footer 56 dp above the screen.
            shape = RoundedCornerShape(topStart = RosarySpace.containerRadius, topEnd = RosarySpace.containerRadius),
            dragHandle = { GuideSheetDragHandle() },
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            WeekFeastSheet(
                item = feastForSheet,
                onExplore = {
                    pendingFeastDetail = feastForSheet
                    weekFeast = null
                },
            )
        }
    }

    if (showMysterySheet) {
        ModalBottomSheet(
            onDismissRequest = { showMysterySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bg,
            // iOS 26 floats custom-detent sheets 8 pt in from the sides and bottom. Android keeps
            // the sheet full width (the 16 dp it would cost wraps titles on a 411 dp screen) and
            // instead matches the on-screen positions: same top, footer 56 dp above the screen.
            shape = RoundedCornerShape(topStart = RosarySpace.containerRadius, topEnd = RosarySpace.containerRadius),
            dragHandle = { GuideSheetDragHandle() },
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            MysteryDetailPagerSheet(
                set = currentSet,
                initialIndex = lastMysteryIndex,
                onIndexChanged = { lastMysteryIndex = it },
                language = language,
                translation = translation,
                onPrayDecade = { decade ->
                    showMysterySheet = false
                    onPrayDecade(currentSet, decade)
                },
            )
        }
    }
}

/** Device-measured ink match for the hero title (see the title TextStyle). */
private const val HeroTitleInkScale = 1.012f

@Composable
private fun MysterySetPicker(
    current: MysterySetKind,
    todaySet: MysterySetKind,
    onSelect: (MysterySetKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val options = MysterySetKind.displayOrder
    // iOS UISegmentedControl in dark: #313136 track with a black thumb (sampled from the refs).
    // Light track sampled from the iOS 26 refs: #DCDCDF.
    val track = if (palette.isDark) Color(0xFF313136) else Color(0xFFDCDCDF)
    val thumb = if (palette.isDark) Color.Black else Color.White
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The iOS 26 segmented control draws a 49 pt capsule track (measured on the refs).
            .height(49.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(track)
            .semantics { contentDescription = "Mystery set" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { set ->
            val selected = current == set
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (selected) thumb else Color.Transparent)
                    .clickable { onSelect(set) },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (set == todaySet) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (selected) palette.ink else palette.dim.copy(alpha = 0.45f)),
                        )
                    } else {
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = set.shortName,
                        style = RosaryType.segmentedControl,
                        // iOS UISegmentedControl title attributes: dim when normal, ink when selected.
                        color = if (selected) palette.ink else palette.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MysteryRailCard(
    mystery: Mystery,
    language: PrayerLanguage,
    fallbackArt: String,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val resId = mysteryPlateDrawableId(context, mystery.artSlug).takeIf { it != 0 }
        ?: drawableIdByName(context, fallbackArt)
    Column(
        modifier = modifier
            .width(width)
            .guideCard(palette, RoundedCornerShape(RosarySpace.featureRadius), outlineInDark = true)
            .clickable(onClick = onClick),
    ) {
        if (resId != 0) {
            Image(
                painter = painterResource(resId),
                contentDescription = mystery.title.primary(language),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(RosarySpace.mysteryCardArtAspect),
            )
        }
        Column(Modifier.padding(RosarySpace.lg)) {
            Text(text = mystery.title.primary(language), style = RosaryType.headingCard, color = palette.ink)
        }
    }
}

@Composable
private fun NotificationPermissionEffect(
    hasAsked: Boolean,
    onAsked: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onAsked() }
    LaunchedEffect(hasAsked) {
        if (!NotificationPrompt.shouldPrompt(hasAsked = hasAsked, systemPermissionDetermined = false)) {
            return@LaunchedEffect
        }
        delay(NotificationPrompt.HOME_ARRIVAL_DELAY_MS)
        if (Build.VERSION.SDK_INT >= 33) {
            // Shared with Settings > Notifications, which tells "never asked" from "denied".
            context.getSharedPreferences("rg_notification_permission", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("asked", true).apply()
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onAsked()
        }
    }
}

@Composable
private fun MysteryCard(
    setName: String,
    reason: String,
    heroName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val resId = drawableIdByName(context, heroName)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .guideCard(palette, RoundedCornerShape(RosarySpace.featureRadius), outlineInDark = true)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$setName Mysteries" },
    ) {
        if (resId != 0) {
            Image(
                painter = painterResource(resId),
                contentDescription = setName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            )
        }
        Column(Modifier.padding(RosarySpace.lg)) {
            Text(text = "$setName Mysteries", style = RosaryType.headingCard, color = palette.ink)
            Spacer(Modifier.height(RosarySpace.xs))
            Text(text = reason, style = RosaryType.supportingLabel, color = palette.dim)
        }
    }
}

@Composable
private fun FeaturedFeastCard(
    item: DatedFeast,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val resId = feastHeroDrawableId(context, item.feast.id)
    val dateLabel = if (item.date == today) {
        "TODAY"
    } else {
        "Next · ${item.date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()))}".uppercase(Locale.getDefault())
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .guideCard(palette, RoundedCornerShape(RosarySpace.featureRadius), outlineInDark = true)
            .clickable(onClick = onClick),
    ) {
        if (resId != 0) {
            val subject = FeastSubjects.ofFeastId(item.feast.id)
            if (subject != null) {
                CroppedArt(
                    painter = painterResource(resId),
                    coverForFrame = { frameW, frameH ->
                        val cover = FeastCoverMath.feastCover(
                            imageSize = SizeF(1280f, 720f),
                            frame = SizeF(frameW, frameH),
                            subject = subject,
                            focusX = subject.focusX,
                        )
                        Triple(cover.scale, cover.offsetX, cover.offsetY)
                    },
                    contentDescription = item.feast.shortTitle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                )
            } else {
                Image(
                    painter = painterResource(resId),
                    contentDescription = item.feast.shortTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                )
            }
        }
        Column(Modifier.padding(RosarySpace.lg)) {
            Text(text = dateLabel, style = RosaryType.caption, color = palette.dim)
            Spacer(Modifier.height(RosarySpace.xs))
            Text(text = item.feast.shortTitle, style = RosaryType.headingCard, color = palette.ink)
            val tagline = item.feast.resolvedTagline
            if (tagline.isNotBlank()) {
                Spacer(Modifier.height(RosarySpace.xs))
                Text(text = tagline, style = RosaryType.supportingLabel, color = palette.dim)
            }
        }
    }
}

@Composable
private fun FeastRow(
    item: DatedFeast,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val day = item.date.format(DateTimeFormatter.ofPattern("dd", Locale.getDefault()))
    val month = item.date.format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault())).uppercase(Locale.getDefault())
    val ax = isAccessibilitySize()
    val rowMod = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(RosarySpace.nestedRadius))
        .clickable(onClick = onClick)
        .padding(vertical = RosarySpace.sm)
    if (ax) {
        Column(modifier = rowMod) {
            Text(text = "$day $month", style = RosaryType.supportingLabel, color = palette.dim)
            Text(text = item.feast.shortTitle, style = RosaryType.body, color = palette.ink)
        }
    } else {
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(44.dp).padding(end = RosarySpace.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = day, style = RosaryType.headingSecondary, color = palette.ink)
            Text(text = month, style = RosaryType.caption, color = palette.dim)
        }
        Text(text = item.feast.shortTitle, style = RosaryType.body, color = palette.ink, modifier = Modifier.weight(1f))
    }
    }
}


@Composable
private fun WeekGlanceRow(
    date: java.time.LocalDate,
    assignment: app.rosaryguide.core.model.MysteryAssignment,
    isToday: Boolean,
    prayed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val weekday = date.format(java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.getDefault()))
    val dayMonth = date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault()))
    val shape = RoundedCornerShape(RosarySpace.md)
    val ax = isAccessibilitySize()
    val feastTitle = assignment.feast?.feast?.shortTitle
    val description = buildString {
        append(weekday)
        append(", ")
        append(dayMonth)
        append(", ")
        append(assignment.set.shortName)
        if (feastTitle != null) {
            append(", ")
            append(feastTitle)
        }
        if (prayed) append(", prayed")
        if (isToday) append(", today")
    }
    val rowMod = modifier
        .fillMaxWidth()
        .then(
            if (isToday) Modifier
                .background(
                    if (palette.isDark) palette.ink.copy(alpha = 0.07f) else palette.surface,
                    shape,
                )
                .padding(horizontal = RosarySpace.md)
            else Modifier
        )
        .clickable(onClick = onClick)
        .semantics { contentDescription = description }
        .padding(vertical = RosarySpace.md)
    if (ax) {
        Column(modifier = rowMod) {
            Text(text = "$weekday  $dayMonth", style = RosaryType.body, color = palette.ink)
            feastTitle?.let { Text(text = it, style = RosaryType.caption, color = palette.dim) }
            Text(
                text = assignment.set.shortName + if (prayed) "  ✓" else "",
                style = RosaryType.body,
                color = if (isToday) palette.ink else palette.dim,
            )
        }
    } else {
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = weekday,
            style = RosaryType.body,
            color = palette.ink,
            modifier = Modifier.width(44.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dayMonth,
                style = RosaryType.supportingLabel,
                color = if (isToday) palette.ink else palette.dim,
            )
            feastTitle?.let { feast ->
                Text(text = feast, style = RosaryType.caption, color = palette.dim)
            }
        }
        Text(
            text = assignment.set.shortName,
            style = RosaryType.body,
            color = if (isToday) palette.ink else palette.dim,
        )
        Spacer(Modifier.width(RosarySpace.sm))
        Text(
            text = "✓",
            style = RosaryType.body,
            color = palette.accent.copy(alpha = if (prayed) 1f else 0f),
            modifier = Modifier.width(22.dp),
        )
    }
    }
}

@Composable
private fun WeekFeastSheet(
    item: DatedFeast,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val dateText = item.date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("en-AU")))
    val description = NavigationIa.weekFeastDescription(item.feast)
    // iOS: ScrollView padded xxl on top (the grabber overlays it) with the pill pinned in a
    // safeAreaInset footer (padding lg, guideFooterBackdrop); bottom 48 pt from the sheet edge.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(RosarySpace.weekFeastSheetHeight(item.feast.shortTitle.length, description.length) + 8.dp - SheetGrabberHeight),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .guideScreenMargins()
                // −2.5 dp: Android's caption line box puts the ink lower than iOS's (measured).
                .padding(top = RosarySpace.xxl - SheetGrabberHeight - 2.5.dp, bottom = SheetFooterPillHeight + RosarySpace.xl),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RosarySpace.sm),
            ) {
                FeastRankCrown()
                Text(
                    "${item.feast.rank.title} · $dateText",
                    style = RosaryType.caption,
                    color = palette.textSecondary,
                )
            }
            Spacer(Modifier.height(RosarySpace.sm))
            Text(item.feast.shortTitle, style = RosaryType.headingPrimary, color = palette.ink)
            // xl less the taller Android heading line box (title ink to body ink 57.4 on iOS).
            Spacer(Modifier.height(RosarySpace.xl - 1.6.dp))
            Text(
                description,
                // iOS body + lineSpacing(5): 24 pt line pitch.
                style = RosaryType.body.copy(lineHeight = 23.8.sp),
                color = palette.ink,
            )
        }
        GuideSecondaryButton(
            title = "Explore this feast",
            onClick = onExplore,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .guideFooterBackdrop(palette.bg, palette.isDark)
                .guideScreenMargins()
                .padding(top = RosarySpace.lg, bottom = SheetFooterBottom)
                .height(SheetPillHeight),
        )
    }
}

/** Mystery sheet footer: md + dots 6 + md + pill 52 + bottom. */
/** iOS mystery-detail art: (440 pt frame - 2 x 16 pt gutter) / mysteryCardArtAspect (1.3). */
private val MysterySheetArtHeight = ((440f - 32f) / 1.3f).dp
private val MysteryFooterHeight = 12.dp + 6.dp + 12.dp + 50.dp + 56.dp

/** The footer pill in iOS's custom-detent sheets measures 50 pt (52 elsewhere). */
private val SheetPillHeight = 50.dp

/** GuideSheetDragHandle height (5 pt top padding + 4 pt grabber); iOS overlays it on content. */
private val SheetGrabberHeight = 9.dp

/** Pill bottom to the screen bottom on iOS: 48 pt inside the floating sheet + its 8 pt inset. */
private val SheetFooterBottom = 56.dp

/** Footer pill (52) + its lg top padding + the bottom inset: the content's bottom safe area. */
private val SheetFooterPillHeight = 50.dp + 16.dp + 56.dp

@Composable
private fun FeastRankCrown(modifier: Modifier = Modifier) {
    val color = LocalThemePalette.current.feastIndicator
    // iOS crown.fill at guideSymbol(size: 12): ink 14.3 × 10.7 pt on the refs.
    Canvas(modifier = modifier.size(14.3.dp, 10.7.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, h * 0.42f)
            lineTo(w * 0.18f, h * 0.68f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.82f, h * 0.68f)
            lineTo(w, h * 0.42f)
            lineTo(w * 0.88f, h * 0.92f)
            lineTo(w * 0.12f, h * 0.92f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
private fun AppearanceChipIcon(dark: Boolean, tint: Color, modifier: Modifier = Modifier) {
    // SF `sun.max.fill` / `moon.fill` at the 12 pt medium label: about 12.5 pt of ink.
    Canvas(modifier = modifier.size(13.5.dp)) {
        val d = size.minDimension
        if (dark) {
            val r = d * 0.46f
            val disc = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(center.x - r, center.y - r, center.x + r, center.y + r))
            }
            val bite = Path().apply {
                val br = r * 0.86f
                val bx = center.x + r * 0.55f
                val by = center.y - r * 0.42f
                addOval(androidx.compose.ui.geometry.Rect(bx - br, by - br, bx + br, by + br))
            }
            val moon = Path().apply {
                op(disc, bite, androidx.compose.ui.graphics.PathOperation.Difference)
            }
            drawPath(moon, tint)
        } else {
            drawCircle(color = tint, radius = d * 0.23f, center = center)
            val inner = d * 0.35f
            val ray = d * 0.47f
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0).toFloat()
                drawLine(
                    color = tint,
                    start = androidx.compose.ui.geometry.Offset(center.x + kotlin.math.cos(a) * inner, center.y + kotlin.math.sin(a) * inner),
                    end = androidx.compose.ui.geometry.Offset(center.x + kotlin.math.cos(a) * ray, center.y + kotlin.math.sin(a) * ray),
                    strokeWidth = 1.3.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun MysteryDetailPagerSheet(
    set: MysterySetKind,
    initialIndex: Int,
    onIndexChanged: (Int) -> Unit,
    onPrayDecade: (Int) -> Unit,
    modifier: Modifier = Modifier,
    language: PrayerLanguage = PrayerLanguage.English,
    translation: BibleTranslation = BibleTranslation.DEFAULT,
) {
    val palette = LocalThemePalette.current
    val mysteries = MysteryCatalog.mysteries(set)
    val start = initialIndex.coerceIn(0, (mysteries.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = start, pageCount = { mysteries.size })
    LaunchedEffect(pagerState.currentPage) { onIndexChanged(pagerState.currentPage) }
    val current = mysteries.getOrNull(pagerState.currentPage)
    // The art is now a fixed iOS-sized height; on a frame narrower than iOS's 440 pt that is
    // taller than width / 1.3, so grow the detent by the difference to keep Fruit above the footer.
    val frameWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val extraArtHeight = (MysterySheetArtHeight - (frameWidth - 32.dp) / RosarySpace.mysteryCardArtAspect)
        .coerceAtLeast(0.dp)
    // iOS: horizontal paging ScrollView with a safeAreaInset footer (dots, md, pill; padded
    // md top / lg bottom over guideFooterBackdrop). Content scrolls under the footer.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(RosarySpace.mysteryDetailSheetHeight() + 5.dp + 8.dp - SheetGrabberHeight + extraArtHeight),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            MysteryDetailPage(mystery = mysteries[page], contextName = ArtCatalog.heroName(set), language = language, translation = translation)
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .guideFooterBackdrop(palette.bg, palette.isDark)
                .guideScreenMargins()
                .padding(top = RosarySpace.md, bottom = SheetFooterBottom),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RosarySpace.md),
        ) {
            GuidePageDots(current = pagerState.currentPage, count = mysteries.size)
            GuideSecondaryButton(
                title = "Pray this decade",
                onClick = { current?.let { onPrayDecade(it.number) } },
                modifier = Modifier.fillMaxWidth().height(SheetPillHeight),
            )
        }
    }
}

@Composable
private fun MysteryDetailPage(
    mystery: Mystery,
    contextName: String,
    language: PrayerLanguage = PrayerLanguage.English,
    translation: BibleTranslation = BibleTranslation.DEFAULT,
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val resId = mysteryPlateDrawableId(context, mystery.artSlug).takeIf { it != 0 }
        ?: drawableIdByName(context, contextName)
    val tightCaption = RosaryType.caption.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val tightTitle = RosaryType.headingPrimary.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val tightBody = RosaryType.body.copy(
        // iOS body line pitch in the sheet is 23.8 pt.
        lineHeight = 23.8.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    // iOS stacks art, title, scripture, and Fruit with Space.xl (24). The true
    // iOS Fruit line is at 0.855, just above the pager dots.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .guideScreenMargins()
            // iOS: padding top xxl under the overlaid grabber; bottom xl + the footer inset.
            .padding(top = RosarySpace.xxl - SheetGrabberHeight, bottom = MysteryFooterHeight + RosarySpace.xl),
    ) {
        if (resId != 0) {
            Image(
                painter = painterResource(resId),
                contentDescription = mystery.title.primary(language),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    // iOS sizes the sheet art for its 440 pt frame (408 pt column / 1.3); the
                    // sheet detent is fixed, so keep that height on narrower frames too.
                    .height(MysterySheetArtHeight)
                    .clip(RoundedCornerShape(RosarySpace.containerRadius)),
            )
            Spacer(Modifier.height(RosarySpace.xl - 1.dp))
        }
        val ordinal = runCatching { OrdinalWord.english(mystery.number) }.getOrDefault(mystery.number.toString())
        Text(
            "$ordinal mystery · ${mystery.set.titleText.primary(language)}",
            style = tightCaption,
            color = palette.dim,
        )
        // Ink-to-ink gaps measured against iOS: Android's line boxes run ~1–2 dp taller,
        // so each stack gap is trimmed by that amount.
        Spacer(Modifier.height(RosarySpace.sm - 1.dp))
        Text(mystery.title.primary(language), style = tightTitle, color = palette.ink)
        Spacer(Modifier.height(RosarySpace.xl - 1.8.dp))
        val excerpt = MysteryScripture.display(mystery, translation, language)
        if (excerpt.isNotBlank()) {
            Text(
                excerpt,
                style = tightBody,
                color = palette.ink,
            )
            Spacer(Modifier.height(RosarySpace.sm - 1.dp))
        }
        Text(mystery.scriptureReference, style = tightCaption, color = palette.dim)
        val fruit = mystery.fruit.primary(language)
        if (fruit.isNotBlank()) {
            Spacer(Modifier.height(RosarySpace.xl - 1.3.dp))
            MysteryFruitLine(fruit = fruit)
        }
    }
}

@Composable
private fun MysteryFruitLine(fruit: String) {
    val palette = LocalThemePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.sm)) {
        HorizontalDivider(color = palette.hair, thickness = Hairline.thickness)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(RosarySpace.sm)) {
            Text(
                "Fruit",
                style = RosaryType.body.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary,
            )
            Text(fruit, style = RosaryType.body, color = palette.ink)
        }
    }
}
