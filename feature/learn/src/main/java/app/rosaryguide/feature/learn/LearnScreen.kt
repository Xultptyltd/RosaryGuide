package app.rosaryguide.feature.learn

import app.rosaryguide.core.designsystem.component.guideCard
import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rosaryguide.core.data.catalog.LearnArticle
import app.rosaryguide.core.data.catalog.LearnCopy
import app.rosaryguide.core.data.catalog.PrayerCatalog
import app.rosaryguide.core.data.catalog.RosaryPromises
import app.rosaryguide.core.data.search.localizedStandardContains
import app.rosaryguide.core.designsystem.R
import app.rosaryguide.feature.learn.R as LearnR
import app.rosaryguide.core.designsystem.component.AppPageBackground
import app.rosaryguide.core.designsystem.component.GuideLargeTopAppBar
import app.rosaryguide.core.designsystem.component.GuidePrimaryButton
import app.rosaryguide.core.designsystem.component.GuideSecondaryButton
import app.rosaryguide.core.designsystem.component.GuideSectionLabel
import app.rosaryguide.core.designsystem.component.SectionBand
import app.rosaryguide.core.designsystem.component.GuideRowChevron
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.PageStyle
import app.rosaryguide.core.designsystem.theme.Hairline
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.designsystem.theme.isAccessibilitySize
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.Prayer

@Composable
fun LearnScreen(
    onHowToPray: () -> Unit,
    onArticle: (LearnArticle) -> Unit,
    onPrayer: (Prayer) -> Unit,
    onMysterySet: (MysterySetKind) -> Unit,
    onRosaryPrayers: () -> Unit = {},
    onAllPrayers: () -> Unit = {},
    onPromises: () -> Unit = {},
    onBeginRosary: () -> Unit = {},
    onResumeRosary: () -> Unit = onBeginRosary,
    todaySetTitle: String = "Joyful Mysteries",
    resumeCta: String? = null,
    startWalkthrough: Boolean = false,
    /** When set, the walkthrough is presented by the caller as a full-screen cover (iOS `fullScreenCover`). */
    onOpenWalkthrough: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    initialExpandedArticleId: String? = null,
    initialScrollToQuestions: Boolean = false,
    initialScrollToPrayers: Boolean = false,
    /** Screenshot hook: scroll so the mystery rows sit under the inline title (iOS learn ref). */
    initialScrollToMysteries: Boolean = false,
) {
    val palette = LocalThemePalette.current
    var query by remember { mutableStateOf(initialQuery) }
    var showWalkthrough by remember { mutableStateOf(startWalkthrough) }
    val trimmed = query.trim()
    val articles = LearnArticle.commonQuestions.filter { article ->
        trimmed.isEmpty() ||
            article.title.localizedStandardContains(trimmed) ||
            article.paragraphs.any { it.localizedStandardContains(trimmed) }
    }
    val prayers = PrayerCatalog.all.filter { prayer ->
        PrayerCatalog.matchesQuery(prayer, trimmed)
    }
    val sets = MysterySetKind.displayOrder.filter { set ->
        trimmed.isEmpty() ||
            set.shortName.localizedStandardContains(trimmed) ||
            set.titleText.english.localizedStandardContains(trimmed) ||
            set.themeSummary.localizedStandardContains(trimmed)
    }
    val showsPromises = RosaryPromises.matchesSearch(trimmed)
    val empty = trimmed.isNotEmpty() && prayers.isEmpty() && sets.isEmpty() && !showsPromises
    val searching = trimmed.isNotEmpty()

    val scroll = rememberScrollState()
    var questionsY by remember { mutableStateOf(0) }
    var prayersY by remember { mutableStateOf(0) }
    LaunchedEffect(initialScrollToQuestions, questionsY) {
        if (initialScrollToQuestions && questionsY > 0) {
            scroll.scrollTo(questionsY)
        }
    }
    LaunchedEffect(initialScrollToPrayers, prayersY) {
        if (initialScrollToPrayers && prayersY > 0) {
            scroll.scrollTo(prayersY)
        }
    }
    var mysteriesY by remember { mutableStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(initialScrollToMysteries, mysteriesY) {
        if (initialScrollToMysteries && mysteriesY > 0) {
            // iOS ref: "The mysteries" label 40 pt from the top, under the inline title.
            scroll.scrollTo(mysteriesY - with(density) { 40.dp.roundToPx() })
        }
    }
    // iOS large title scrolls with the page; once it is gone the inline "Learn" title shows.
    var largeTitleHeight by remember { mutableStateOf(0) }
    val showInlineTitle by remember {
        androidx.compose.runtime.derivedStateOf { largeTitleHeight > 0 && scroll.value >= largeTitleHeight * 3 / 4 }
    }
    Box(modifier.fillMaxSize()) {
        AppPageBackground()
        Column(
            Modifier
                .fillMaxSize()
                // iOS scroll-edge effect under the inline title: the scrolled content fades out
                // towards the top (the "The mysteries" label is almost invisible in the iOS ref),
                // while the page background and its wash stay. Mask only the content layer.
                // Dark only. Stacking it on the light scrim washed out the first tile, and replacing
                // the light scrim with it still faded the tile more than the iOS light ref.
                .then(
                    if (showInlineTitle && LocalThemePalette.current.isDark) {
                        Modifier.learnTopContentFade(
                            labelTopInWindowPx = { (mysteriesY - scroll.value).toFloat() },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(bottom = RosarySpace.tabBarContentClearance),
            ) {
            Box(Modifier.onGloballyPositioned { largeTitleHeight = it.size.height }) {
                LearnLargeTitle()
            }
            Column(
                modifier = Modifier
                    .guideScreenMargins(),
            ) {
                BoxSearch(value = query, onValueChange = { query = it }, placeholder = LearnCopy.SEARCH_PROMPT)
                Spacer(Modifier.height(RosarySpace.xl))
                if (searching) {
                    // iOS searchResults: VStack(spacing: Space.md); every prayer row is followed by a
                    // Hairline, then the matching sets as hub rows.
                    Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.md)) {
                        if (empty) {
                            Text(text = LearnCopy.EMPTY, style = RosaryType.bodyPray, color = palette.dim)
                        }
                        prayers.forEach { prayer ->
                            SearchPrayerRow(title = prayer.title.english, onClick = { onPrayer(prayer) })
                            HorizontalDivider(thickness = Hairline.thickness, color = palette.hair)
                        }
                        sets.forEach { set ->
                            SearchHubRow(
                                title = "${set.shortName} Mysteries",
                                detail = set.weekdayCaption,
                                onClick = { onMysterySet(set) },
                            )
                        }
                        if (showsPromises) {
                            SearchHubRow(
                                title = RosaryPromises.title,
                                detail = RosaryPromises.learnSubtitle,
                                iconRes = LearnR.drawable.ic_list_number,
                                onClick = onPromises,
                            )
                        }
                    }
                } else {
                    IntroCard(onWalkthrough = { if (onOpenWalkthrough != null) onOpenWalkthrough() else showWalkthrough = true })
                    SectionBand()
                    GuideSectionLabel(
                        text = LearnCopy.THE_MYSTERIES,
                        strong = true,
                        style = RosaryType.bodyPray,
                        modifier = Modifier.onGloballyPositioned { mysteriesY = it.positionInWindow().y.toInt() + scroll.value },
                    )
                    Spacer(Modifier.height(SectionTitleGapAfterLabel))
                    sets.forEach { MysteryTile(it, onClick = { onMysterySet(it) }) }
                    SectionBand()
                    Column(Modifier.onGloballyPositioned { prayersY = it.positionInParent().y.toInt() }) {
                    GuideSectionLabel(text = "Prayers", strong = true, style = RosaryType.bodyPray)
                    Spacer(Modifier.height(SectionTitleGapAfterLabel))
                    PrayersTiles(onRosaryPrayers = onRosaryPrayers, onAllPrayers = onAllPrayers)
                    PromisesLearnRow(onClick = onPromises)
                    }
                    SectionBand()
                    Column(Modifier.onGloballyPositioned { questionsY = it.positionInParent().y.toInt() }) {
                    GuideSectionLabel(text = LearnCopy.COMMON_QUESTIONS, strong = true, style = RosaryType.bodyPray)
                    QuestionsAccordion(articles, initialExpandedArticleId)
                    }
                    SectionBand()
                    PrayTodayCard(title = todaySetTitle, resumeCta = resumeCta, onPray = if (resumeCta != null) onResumeRosary else onBeginRosary)
                    if (initialScrollToQuestions) {
                        Spacer(Modifier.height(640.dp))
                    }
                }
            }
            }
        }
        if (showInlineTitle) {
            CompactLearnTitle()
        }
        if (showWalkthrough && onOpenWalkthrough == null) {
            RosaryWalkthroughScreen(
                onClose = { showWalkthrough = false },
                onBegin = {
                    showWalkthrough = false
                    onBeginRosary()
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun IntroCard(onWalkthrough: () -> Unit) {
    val palette = LocalThemePalette.current
    val ax = isAccessibilitySize()
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .guideCard(palette, shape)
            .padding(RosarySpace.xl),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = LearnCopy.INTRO_TITLE,
                style = RosaryType.headingPrimaryPray,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            if (!ax) {
                // iOS HStack(alignment: .top, spacing: Space.md).
                Spacer(Modifier.width(RosarySpace.md))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(palette.accentTint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(LearnR.drawable.ic_book_closed),
                        contentDescription = null,
                        tint = palette.accentText,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(RosarySpace.lg))
        Text(LearnCopy.INTRO_SUBTITLE, style = RosaryType.themeSummary, color = palette.dim)
        Spacer(Modifier.height(RosarySpace.lg))
        GuidePrimaryButton(title = LearnCopy.BEGIN_WALKTHROUGH, onClick = onWalkthrough)
    }
}

@Composable
private fun MysteryTile(set: MysterySetKind, onClick: () -> Unit) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = RosarySpace.md)
            .guideCard(palette, shape, outlineInDark = true)
            .clickable(onClick = onClick)
            .padding(RosarySpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MysterySetAvatar(set)
        Spacer(Modifier.width(RosarySpace.md))
        Column(Modifier.weight(1f)) {
            Text(
                text = "${set.shortName} Mysteries",
                style = RosaryType.bodyPray,
                color = palette.ink,
            )
            // iOS learnTile: VStack(spacing: Space.xs); 3 dp here gives the measured 22.3 pt
            // title-to-caption ink pitch (Compose line boxes are a little taller).
            Spacer(Modifier.height(3.dp))
            Text(text = set.weekdayCaption, style = RosaryType.captionPray, color = palette.dim)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.dim, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun PrayersTiles(onRosaryPrayers: () -> Unit, onAllPrayers: () -> Unit) {
    val ax = isAccessibilitySize()
    val modifier = Modifier.fillMaxWidth()
    if (ax) {
        Column(verticalArrangement = Arrangement.spacedBy(RosarySpace.md), modifier = modifier) {
            PrayerTile("Rosary prayers", "Used in the Rosary", onRosaryPrayers)
            PrayerTile("All prayers", "The full collection", onAllPrayers)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(RosarySpace.md), modifier = modifier) {
            Box(Modifier.weight(1f)) { PrayerTile("Rosary prayers", "Used in the Rosary", onRosaryPrayers) }
            Box(Modifier.weight(1f)) { PrayerTile("All prayers", "The full collection", onAllPrayers) }
        }
    }
}

@Composable
private fun PrayerTile(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .guideCard(palette, shape)
            .clickable(onClick = onClick)
            .padding(RosarySpace.lg),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(palette.accentTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (title.startsWith("Rosary")) LearnR.drawable.ic_prayer_rosary
                    else LearnR.drawable.ic_prayer_all,
                ),
                contentDescription = null,
                tint = palette.accentText,
                modifier = Modifier.size(30.dp),
            )
        }
        // iOS prayerTile: VStack(spacing: md) with a Spacer(minLength: sm) between the disc and
        // the title (12 + 8 + 12), then the caption with a 12 pt chevron at its bottom right.
        Spacer(Modifier.height(RosarySpace.md + RosarySpace.sm + RosarySpace.md))
        Text(title, style = RosaryType.bodyPray, color = palette.ink)
        Spacer(Modifier.height(RosarySpace.md))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(subtitle, style = RosaryType.captionPray, color = palette.dim, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(RosarySpace.sm))
            GuideRowChevron(palette.dim)
        }
    }
}

@Composable
private fun QuestionsAccordion(articles: List<LearnArticle>, initialExpandedArticleId: String? = null) {
    val palette = LocalThemePalette.current
    var expandedId by remember { mutableStateOf(initialExpandedArticleId) }
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .guideCard(palette, shape)
            .padding(horizontal = RosarySpace.lg),
    ) {
        articles.forEachIndexed { index, article ->
            val open = expandedId == article.id
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedId = if (open) null else article.id }
                        .padding(vertical = RosarySpace.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        article.title,
                        style = RosaryType.bodyPray,
                        color = palette.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (open) "Collapse" else "Expand",
                        tint = palette.dim,
                        modifier = Modifier.size(16.dp).rotate(if (open) 180f else 0f),
                    )
                }
                if (open) {
                    article.paragraphs.forEach { paragraph ->
                        Text(paragraph, style = RosaryType.themeSummary, color = palette.dim)
                        Spacer(Modifier.height(RosarySpace.md))
                    }
                    Spacer(Modifier.height(RosarySpace.sm))
                }
            }
            if (index < articles.lastIndex) HorizontalDivider(
                    thickness = Hairline.thickness, color = palette.hair)
        }
    }
}

@Composable
private fun PrayTodayCard(title: String, resumeCta: String?, onPray: () -> Unit) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    val heading = if (resumeCta != null) "Resume your Rosary" else LearnCopy.PRAY_TODAY_HEADING
    val subtitle = if (resumeCta != null) "Pick up where you left off" else LearnCopy.PRAY_TODAY_SUBTITLE
    val cta = resumeCta ?: LearnCopy.PRAY_TODAY_TITLE_FRESH
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .guideCard(palette, shape)
            .padding(RosarySpace.xl),
    ) {
        Text(heading, style = RosaryType.headingPrimaryPray, color = palette.ink)
        Spacer(Modifier.height(RosarySpace.sm))
        Text(subtitle, style = RosaryType.bodyPray, color = palette.dim)
        Spacer(Modifier.height(RosarySpace.lg))
        GuideSecondaryButton(title = cta, onClick = onPray)
    }
}

@Composable
private fun LearnLinkRow(title: String, caption: String? = null, onClick: () -> Unit, showDivider: Boolean = false) {
    val palette = LocalThemePalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = RosarySpace.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (caption != null) {
                    Text(caption, style = RosaryType.captionPray, color = palette.accentText)
                }
                Text(title, style = RosaryType.bodyPray, color = palette.ink)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.dim)
        }
        if (showDivider) HorizontalDivider(
                    thickness = Hairline.thickness, color = palette.hair)
    }
}

private val rosaryPrayerIds = setOf(
    "sign-of-the-cross", "apostles-creed", "our-father", "hail-mary",
    "glory-be", "hail-holy-queen", "concluding",
)



/** Device height of the trimmed 44 sp large-title text box. */
private val LargeTitleTextHeight = 54.dp

@Composable
private fun LearnLargeTitle() {
    val palette = LocalThemePalette.current
    // iOS large-title cap is 127.7 dp (0.1335). Status 52.57 + 56 dp targets that after Trim.Both.
    val title = RosaryType.h1Navigation.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both,
        ),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .guideScreenMargins()
            // Fixed text box: device font metrics and Robolectric differ in the trimmed
            // box height, which moved the search field by 24 dp between them. The 32 dp
            // gap puts the 52 dp search pill's top at the iOS 194 pt.
            .padding(top = 56.dp, bottom = 32.dp),
    ) {
        Text("Learn", style = title, color = palette.ink, modifier = Modifier.height(LargeTitleTextHeight))
    }
}

@Composable
private fun CompactLearnTitle() {
    val palette = LocalThemePalette.current
    // iOS inline navigation title. Light: a page-coloured scrim fades the content under the
    // status bar and title. Dark: the content itself is faded by [learnTopContentFade], so no
    // scrim is painted over the ambient blue wash.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (palette.isDark) Modifier else Modifier.background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to palette.groupedBackground,
                        0.55f to palette.groupedBackground.copy(alpha = 0.85f),
                        1f to palette.groupedBackground.copy(alpha = 0f),
                    ),
                ),
            )
            .statusBarsPadding()
            .padding(top = 10.dp, bottom = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("Learn", style = RosaryType.navigationTitle, color = palette.ink)
    }
}

/**
 * Vertical alpha mask for the Learn scroll content (iOS scroll-edge fade), anchored to the
 * scrolled content and measured from the "The mysteries" label. The content is fully opaque from
 * [LearnLabelOpaqueGap] below the label top down, and fades to transparent over
 * [LearnTopFadeLength] above that point.
 *
 * At scroll 0 the label is far below the top, so the whole ramp is off-screen and nothing is
 * faded. In the scrolled iOS-parity render the label top is at ~44 dp: opaque from ~78 dp,
 * above the first tile's top edge (~80 dp), while the label itself (~44-59 dp) is inside the
 * ramp and fades out like the iOS ref.
 * Drawn with DstIn on an offscreen layer so only this content fades.
 */
@Composable
private fun Modifier.learnTopContentFade(labelTopInWindowPx: () -> Float): Modifier {
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val opaqueFrom = labelTopInWindowPx() + LearnLabelOpaqueGap.toPx()
            val transparentTo = opaqueFrom - LearnTopFadeLength.toPx()
            if (opaqueFrom <= 0f) return@drawWithContent
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black,
                    startY = transparentTo,
                    endY = opaqueFrom,
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, opaqueFrom.coerceAtMost(size.height)),
                blendMode = BlendMode.DstIn,
            )
        }
}

/** Length of the Learn top fade ramp (fully transparent to fully opaque). */
private val LearnTopFadeLength = 24.dp

/**
 * Distance below the "The mysteries" label top where the Learn content is fully opaque:
 * label ~15 dp + 20 dp gap to the first tile = 35 dp, kept at 34 dp so it ends above the tile.
 */
private val LearnLabelOpaqueGap = 34.dp

@Composable
private fun MysterySetAvatar(set: MysterySetKind, size: androidx.compose.ui.unit.Dp = 56.dp) {
    val palette = LocalThemePalette.current
    val icon = when (set) {
        MysterySetKind.Joyful -> LearnR.drawable.ic_mystery_joyful
        MysterySetKind.Luminous -> LearnR.drawable.ic_mystery_luminous
        MysterySetKind.Sorrowful -> LearnR.drawable.ic_mystery_sorrowful
        MysterySetKind.Glorious -> LearnR.drawable.ic_mystery_glorious
    }
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(palette.accent),
        )
        val glyph = if (set == MysterySetKind.Sorrowful) size * 0.96f else size * 0.78f
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = palette.onAccent,
            modifier = Modifier.size(glyph),
        )
    }
}

private fun mysteryThumb(set: MysterySetKind): Int = when (set) {
    MysterySetKind.Joyful -> R.drawable.mystery_01_annunciation
    MysterySetKind.Sorrowful -> R.drawable.mystery_01_agony_in_the_garden
    MysterySetKind.Glorious -> R.drawable.mystery_01_resurrection
    MysterySetKind.Luminous -> R.drawable.mystery_01_baptism_of_jesus_in_the_jordan
}

@Composable
private fun BoxSearch(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(percent = 50)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = RosaryType.bodyPray.copy(color = palette.ink),
        cursorBrush = SolidColor(palette.accent),
        modifier = Modifier
            .fillMaxWidth()
            .guideCard(palette, shape)
            // iOS InlinePrayerSearch: Space.lg sides, Component.pillHeight (52) minimum.
            .heightIn(min = SearchPillHeight)
            .padding(horizontal = RosarySpace.lg),
        decorationBox = { inner ->
            Row(
                modifier = Modifier.heightIn(min = SearchPillHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // SF `magnifyingglass` at body size: a 16.3 pt glyph. Material's glyph fills
                // 73% of its box, so a 22 dp box gives the same ink.
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = palette.dim,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        // UITextField prompt: the system placeholder grey, not the dim text colour.
                        Text(
                            text = placeholder,
                            style = RosaryType.bodyPray,
                            color = if (palette.isDark) Color(0xFF5A5A5E) else Color(0xFFC5C5C7),
                            maxLines = 1,
                        )
                    }
                    inner()
                }
                if (value.isNotEmpty()) {
                    // iOS `xmark.circle.fill` (17 pt) centred in a 44 pt hit frame.
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onValueChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier.size(17.dp).clip(CircleShape).background(palette.dim),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = if (palette.isDark) Color.Black else Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}

private val SearchPillHeight = 52.dp

/** iOS `sectionTitleGap` (20) minus the 4 dp GuideSectionLabel already reserves below itself. */
private val SectionTitleGapAfterLabel = RosarySpace.sectionTitleGap

/** iOS `prayerNavRow`: Space.xl above and below, 72 pt minimum, 12 pt chevron. */
@Composable
private fun SearchPrayerRow(title: String, onClick: () -> Unit) {
    val palette = LocalThemePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .padding(vertical = RosarySpace.xl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = RosaryType.bodyPray, color = palette.ink, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(RosarySpace.sm))
        GuideRowChevron(palette.textSecondary)
    }
}

/** iOS `hubRow`: 52 pt tinted symbol disc, title over caption, Space.lg above and below. */
@Composable
private fun SearchHubRow(
    title: String,
    detail: String?,
    onClick: () -> Unit,
    iconRes: Int = R.drawable.ic_milestone_sparkles,
) {
    val palette = LocalThemePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = RosarySpace.lg)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(palette.accentTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(iconRes), contentDescription = null, tint = palette.accentText, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(RosarySpace.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = RosaryType.bodyPray, color = palette.ink)
            if (detail != null) {
                Spacer(Modifier.height(RosarySpace.xs))
                Text(detail, style = RosaryType.captionPray, color = palette.dim)
            }
        }
        Spacer(Modifier.width(RosarySpace.md))
        GuideRowChevron(palette.dim)
    }
}

/** iOS Learn promises row under the prayer tiles: title, caption, chevron, card, Space.md above. */
@Composable
private fun PromisesLearnRow(onClick: () -> Unit) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Spacer(Modifier.height(RosarySpace.md))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .guideCard(palette, shape)
            .clickable(onClick = onClick)
            .padding(RosarySpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = RosaryPromises.title,
                style = RosaryType.bodyPray,
                color = palette.ink,
            )
            Spacer(Modifier.height(RosarySpace.xs))
            Text(
                text = RosaryPromises.learnSubtitle,
                style = RosaryType.captionPray,
                color = palette.dim,
            )
        }
        Spacer(Modifier.width(RosarySpace.md))
        GuideRowChevron(palette.dim)
    }
}
