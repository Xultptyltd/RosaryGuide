package app.rosaryguide.feature.pray

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.data.catalog.QuoteCatalog
import app.rosaryguide.core.data.journey.PrayerTiming
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import app.rosaryguide.core.data.sequence.RosaryHaptics
import app.rosaryguide.core.data.sequence.RosarySequenceBuilder
import app.rosaryguide.core.data.session.IntentionListing
import app.rosaryguide.core.data.session.OfferIntention
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.feature.profile.IntentionEditorScreen
import app.rosaryguide.core.model.CompletionQuote
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.PrayTrackStage
import app.rosaryguide.core.model.PrayerLanguage
import app.rosaryguide.core.model.RosaryConfig
import app.rosaryguide.core.model.RosaryStep
import app.rosaryguide.core.model.RosaryStepKind
import app.rosaryguide.feature.settings.CustomiseRosaryScreen
import androidx.compose.runtime.snapshotFlow
import app.rosaryguide.core.data.motion.ScrollMorph
import app.rosaryguide.core.designsystem.component.LocalReduceMotion
import app.rosaryguide.core.designsystem.theme.MotionTokens
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animate

data class PrayLaunch(
    val mysterySet: MysterySetKind,
    val startStep: Int? = null,
    val showIntentions: Boolean = false,
    val showCompletion: Boolean = false,
    val showCompletionNotes: Boolean = false,
    val showSaintMichael: Boolean = false,
    val showCustomise: Boolean = false,
    val forceFresh: Boolean = false,
    val isResume: Boolean = false,
    val showReplaceDialog: Boolean = false,
    val config: RosaryConfig = RosaryConfig.default,
    val seedIntentions: List<Pair<String, String>> = emptyList(),
    val completionQuoteId: String? = null,
    /** Pre-selects this saved intention on the intention step (iOS `.fresh(set, intentionId:)`). */
    val intentionId: String? = null,
    /** Opens at this decade's mystery (iOS `.fresh(set, startingDecade:)`). */
    val startingDecade: Int? = null,
    /** Scroll the mystery plate to the end so Fruit sits above the scroll circle. */
    val scrollPlateToEnd: Boolean = false,
    /** Screenshot hook: with [showCustomise], open the Bible translation menu. */
    val showTranslationMenu: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayScreen(
    launch: PrayLaunch,
    sessionStore: SessionStore,
    quotePreferences: app.rosaryguide.core.data.catalog.QuotePreferences,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    settingsConfig: RosaryConfig = launch.config,
    onRosaryConfigChange: (RosaryConfig) -> Unit = {},
    onReadyForReview: () -> Unit = {},
    /** Prayer language from Settings (iOS `settings.language`); the chips change it there. */
    language: PrayerLanguage = PrayerLanguage.English,
    onLanguageChange: (PrayerLanguage) -> Unit = {},
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    val haptics = remember { HapticPlayer(context) }
    val saved by sessionStore.session.collectAsState()
    val savedIntentions by sessionStore.intentions.collectAsState()
    val listedIntentions = remember(savedIntentions, launch.mysterySet) {
        IntentionListing.sorted(savedIntentions, launch.mysterySet)
    }

    var config by remember { mutableStateOf(launch.config) }
    var steps by remember { mutableStateOf(RosarySequenceBuilder.build(launch.mysterySet, launch.config)) }
    var index by remember { mutableIntStateOf(launch.startStep ?: 0) }
    var showingIntentionStep by remember { mutableStateOf(launch.showIntentions) }
    var showingCompletion by remember { mutableStateOf(launch.showCompletion || launch.showSaintMichael) }
    var showingMichael by remember { mutableStateOf(launch.showSaintMichael) }
    var celebrated by remember { mutableStateOf(setOf<Int>()) }
    var selectedIds by remember { mutableStateOf(listOf<String>()) }
    var selectedTitles by remember { mutableStateOf(listOf<String>()) }
    var completionQuote by remember { mutableStateOf<CompletionQuote?>(null) }
    var lastAdvanceAt by remember { mutableStateOf(0L) }
    var showCustomise by remember { mutableStateOf(launch.showCustomise) }
    var showComposer by remember { mutableStateOf(false) }
    var confirmReplace by remember { mutableStateOf(launch.showReplaceDialog) }
    val prayerScroll = rememberScrollState()
    val reduceMotion = LocalReduceMotion.current
    var actionLocked by remember { mutableStateOf(false) }
    var arrowArmed by remember { mutableStateOf(false) }
    var lastDragAtMs by remember { mutableStateOf(0L) }
    val showScrollCircle = prayerScroll.maxValue > ScrollMorph.minimumOffset && !actionLocked
    val scope = rememberCoroutineScope()


    // Timing, ported from iOS PrayView (see PrayerTiming): runs while a prayer step is on
    // screen and the app is in the foreground, banks time on every step change, autosaves
    // every 10 s, keeps running through lock / background, and pauses on leaving.
    val timing = remember(sessionStore) { PrayerTiming(sessionStore) }
    var didConfigure by remember { mutableStateOf(false) }
    var didRecordCarry by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    // Debug screenshot launches open straight onto the finish screen; they never record a Rosary.
    val isDebugFinishLaunch = launch.showCompletion || launch.showSaintMichael

    /**
     * Replace prompt confirmed, but the new Rosary is still on its first step: the saved
     * Rosary stays as it is (and resumable) until the new one moves on. Fixed in both apps
     * (user decision, 30 Nov 2026); iOS replaced it on confirm.
     */
    var pendingReplace by remember { mutableStateOf(false) }

    fun canTime(): Boolean =
        didConfigure && !confirmReplace && !showingCompletion && steps.getOrNull(index)?.isFinis != true && isForeground

    fun playArrival(at: RosaryStep, from: RosaryStep?, viaCompleteDecade: Boolean = false) {
        val arrival = RosaryHaptics.arrival(at, from, viaCompleteDecade, celebrated)
        arrival.celebratedDecade?.let { decade -> celebrated = celebrated + decade }
        haptics.play(arrival.kind, hapticEnabled)
    }

    fun intentionById(id: String): OfferIntention? = savedIntentions.firstOrNull { it.id == id }

    /** A removed step that closed its decade (e.g. Fatima switched off while on it) still counts it. */
    fun recordDecadeIfRemoved(step: RosaryStep?, rebuilt: List<RosaryStep>) {
        val decade = step?.takeIf { it.closesDecade }?.decadeNumber ?: return
        if (rebuilt.any { it.identity == step.identity }) return
        sessionStore.recordCompletedDecadeIfNeeded(decade)
    }

    /** Writes the new Rosary's session (replacing any saved one). */
    fun startNewSession() {
        val first = selectedIds.firstOrNull()?.let(::intentionById)
        sessionStore.start(
            launch.mysterySet,
            language,
            intentionIds = selectedIds,
            intentionTitles = selectedTitles,
            intentionCategory = first?.category,
            intentionSourceId = first?.sourceId,
            config = config,
        )
    }

    /** The new Rosary moved past its first step: now it replaces the saved one. */
    fun commitPendingReplace() {
        if (!pendingReplace) return
        pendingReplace = false
        startNewSession()
        timing.attach()
    }

    fun configureFresh(deferReplace: Boolean = false) {
        config = launch.config
        steps = RosarySequenceBuilder.build(launch.mysterySet, launch.config)
        index = launch.startStep?.coerceIn(0, steps.lastIndex)
            ?: launch.startingDecade?.let { decade ->
                steps.indexOfFirst { it.decadeNumber == decade && it.kind == RosaryStepKind.MysteryAnnouncement }
                    .takeIf { it >= 0 }
            }
            ?: 0
        // A launch from an intention pre-selects it on the intention step.
        selectedIds = listOfNotNull(launch.intentionId?.takeIf { intentionById(it) != null })
        selectedTitles = selectedIds.map { intentionById(it)?.title ?: "" }
        showingIntentionStep = launch.showIntentions
        celebrated = emptySet()
        didRecordCarry = false
        completionQuote = null
        showingCompletion = false
        // Deferred only when the new Rosary opens on its first step. A launch that starts further
        // on ("Pray this decade") has already moved past it, so confirming replaces the saved one
        // straight away, as on iOS (user decision, 30 Nov 2026).
        if (deferReplace && app.rosaryguide.core.data.journey.ReplacePrompt.defersReplacement(index)) {
            pendingReplace = true
            timing.detach()
        } else {
            startNewSession()
            sessionStore.updateStep(index)
            timing.reset()
        }
    }

    fun configureResume(session: app.rosaryguide.core.data.session.PrayerSession) {
        // Rebuild with the saved config, then carry the position into current Settings.
        val saved = RosarySequenceBuilder.build(session.mysterySet, session.rosaryConfig)
        val savedIndex = minOf(session.stepIndex, maxOf(saved.size - 1, 0))
        config = launch.config
        steps = RosarySequenceBuilder.build(session.mysterySet, config)
        index = RosarySequenceBuilder.remap(savedIndex, saved, steps)
        if (config != session.rosaryConfig) {
            recordDecadeIfRemoved(saved.getOrNull(savedIndex), steps)
            sessionStore.updateRosaryConfig(config)
            sessionStore.updateStep(index)
        }
        sessionStore.updateSession { s ->
            val id = s.intentionId
            s.copy(
                language = language,
                intentionSourceId = s.intentionSourceId ?: id?.let { intentionById(it)?.sourceId },
                intentionCategory = s.intentionCategory ?: id?.let { intentionById(it)?.category },
            )
        }
        selectedIds = session.intentionIds
        selectedTitles = session.intentionIds.mapIndexed { i, id ->
            session.intentionTitles.getOrNull(i) ?: intentionById(id)?.title ?: ""
        }
        showingIntentionStep = false
        didRecordCarry = false
        completionQuote = null
        showingCompletion = false
        // Carry on the persisted clock (lock, background or a relaunch mid-Rosary).
        timing.adoptSavedClock()
    }

    /** iOS `configure()`: set up the Rosary, then the arrival haptic and a timing checkpoint. */
    fun configure(resume: app.rosaryguide.core.data.session.PrayerSession?, deferReplace: Boolean = false) {
        if (resume != null) configureResume(resume) else configureFresh(deferReplace)
        steps.getOrNull(index)?.let { playArrival(it, null) }
        timing.stepChange(canTime())
    }

    /** iOS `markRosaryCompletedIfNeeded`: timing stops and the Rosary is recorded once. */
    fun markRosaryCompletedIfNeeded() {
        commitPendingReplace()
        timing.save(continueTiming = false)
        if (!didRecordCarry && selectedIds.isNotEmpty()) {
            selectedIds.forEach { sessionStore.recordCarry(it) }
            didRecordCarry = true
        }
        if (sessionStore.current != null) sessionStore.complete()
    }

    fun finishRosary() {
        if (!isDebugFinishLaunch) markRosaryCompletedIfNeeded()
        onClose()
    }

    /** Close (X) or leaving the Rosary: banks the time and pauses the clock. */
    fun closePrayerFlow() {
        timing.save(continueTiming = false)
        onClose()
    }

    fun showCompletionScreen() {
        if (completionQuote == null) completionQuote = QuoteCatalog.freshCompletionQuote(quotePreferences)
        showingCompletion = true
    }

    LaunchedEffect(launch) {
        haptics.prepare(hapticEnabled)
        launch.seedIntentions.forEach { (id, title) ->
            if (savedIntentions.none { it.id == id || it.title == title }) {
                sessionStore.addIntention(title)
            }
        }
        val existing = sessionStore.resumableSession()
        didConfigure = true
        val shouldAsk = existing != null &&
            !launch.forceFresh &&
            !launch.isResume &&
            !launch.showCompletion &&
            !launch.showSaintMichael &&
            !launch.showCustomise &&
            launch.startStep == null
        if (shouldAsk || launch.showReplaceDialog) {
            // Keep the opening step visible under the dimmed alert, like iOS.
            config = launch.config
            steps = RosarySequenceBuilder.build(launch.mysterySet, launch.config)
            index = 0
            confirmReplace = true
        } else {
            val resume = if (launch.isResume && !launch.forceFresh && !isDebugFinishLaunch) {
                sessionStore.current?.takeIf { it.isResumable(System.currentTimeMillis()) }
            } else null
            configure(resume)
        }
        if (isDebugFinishLaunch) {
            completionQuote = launch.completionQuoteId?.let { id ->
                QuoteCatalog.all.firstOrNull { it.id == id }
            } ?: QuoteCatalog.freshCompletionQuote(quotePreferences)
            showingCompletion = true
        }
        showingMichael = launch.showSaintMichael
        showCustomise = launch.showCustomise
        timing.startIfNeeded(canTime())
    }

    // Lock, the app switcher or another app keep the clock running (time banked, anchors saved);
    // coming back counts as an interaction. Leaving the Rosary pauses it.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isForeground = true
                    if (didConfigure) timing.stepChange(canTime())
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isForeground = false
                    timing.save(continueTiming = true)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            timing.save(continueTiming = false)
        }
    }

    // Autosave every 10 s while the app is in the foreground.
    LaunchedEffect(isForeground) {
        while (isForeground) {
            delay(PrayerTiming.AUTOSAVE_INTERVAL_MS)
            timing.save(continueTiming = true)
        }
    }

    // The Rosary is recorded as complete on reaching the finish screen: timing stops here, so
    // the finish screen and Saint Michael are not counted, and closing the app now keeps it.
    LaunchedEffect(showingCompletion) {
        if (showingCompletion && !isDebugFinishLaunch) {
            timing.save(continueTiming = false)
            markRosaryCompletedIfNeeded()
        }
    }

    // Rosary settings changed while praying: rebuild from here on, keeping the place.
    var appliedSettingsConfig by remember { mutableStateOf(settingsConfig) }
    LaunchedEffect(settingsConfig) {
        if (settingsConfig == appliedSettingsConfig) return@LaunchedEffect
        appliedSettingsConfig = settingsConfig
        val next = settingsConfig
        if (!didConfigure || next == config || steps.isEmpty() || showingCompletion || showingMichael ||
            steps.getOrNull(index)?.isFinis == true
        ) return@LaunchedEffect
        val rebuilt = RosarySequenceBuilder.build(launch.mysterySet, next)
        val newIndex = RosarySequenceBuilder.remap(index, steps, rebuilt)
        // Replace prompt still open: the session is created later with this config.
        val ownsSession = !confirmReplace && !pendingReplace
        if (ownsSession) recordDecadeIfRemoved(steps.getOrNull(index), rebuilt)
        config = next
        steps = rebuilt
        index = newIndex
        if (ownsSession) {
            sessionStore.updateRosaryConfig(next)
            sessionStore.updateStep(newIndex)
        }
    }

    LaunchedEffect(index, showingIntentionStep, launch.scrollPlateToEnd) {
        actionLocked = false
        arrowArmed = false
        // Keep the debug plate shot at its leftover scroll; a reset to 0 here
        // races the scroll-to-end effect and pins Fruit too high.
        if (!launch.scrollPlateToEnd) {
            prayerScroll.scrollTo(0)
        }
    }

    LaunchedEffect(prayerScroll) {
        var lastY = prayerScroll.value
        snapshotFlow { prayerScroll.value to prayerScroll.maxValue }.collect { (value, max) ->
            val y = value.toFloat()
            val maxOffset = max.toFloat()
            if (kotlin.math.abs(value - lastY) > 0.5f && !arrowArmed) {
                lastDragAtMs = System.currentTimeMillis()
            }
            lastY = value
            if (!launch.scrollPlateToEnd) {
                val next = ScrollMorph.resolve(actionLocked, arrowArmed, y, maxOffset)
                if (next.locked != actionLocked) actionLocked = next.locked
                if (next.armed != arrowArmed) arrowArmed = next.armed
            }
        }
    }


    fun move(target: Int, viaCompleteDecade: Boolean = false) {
        val previous = steps.getOrNull(index)
        timing.stepChange(canTime())
        timing.persist()
        val clamped = target.coerceIn(0, steps.lastIndex)
        if (pendingReplace && clamped != index) commitPendingReplace()
        showingIntentionStep = false
        index = clamped
        if (clamped > 0 && !pendingReplace) sessionStore.updateStep(clamped)
        playArrival(steps[clamped], previous, viaCompleteDecade)
    }

    /** Leaving a decade's closing prayer records the decade (iOS `recordCompletedDecadeIfNeeded`). */
    fun recordCompletedDecadeIfNeeded() {
        val current = steps.getOrNull(index) ?: return
        if (!current.closesDecade) return
        val decade = current.decadeNumber ?: return
        timing.stepChange(canTime())
        sessionStore.recordCompletedDecadeIfNeeded(decade)
    }

    fun advance() {
        // A double tap on Next moves one step, not two.
        val now = System.currentTimeMillis()
        if (now - lastAdvanceAt <= 300) return
        lastAdvanceAt = now
        val current = steps.getOrNull(index)
        if (showingIntentionStep) {
            // Intention is optional: Next always moves on to the next prayer.
            move(index + 1)
            return
        }
        if (current?.kind == RosaryStepKind.SignOfTheCross &&
            current.stage == PrayTrackStage.Opening &&
            config.intentionsStep &&
            index < steps.lastIndex
        ) {
            // The intention step is past the first step: the new Rosary now replaces the saved one.
            commitPendingReplace()
            showingIntentionStep = true
            playArrival(current, null)
            return
        }
        if (current?.isFinis == true) {
            finishRosary()
            return
        }
        if (current?.isLastPrayer == true) {
            // With the closing group off, the last prayer can also close decade five.
            recordCompletedDecadeIfNeeded()
            showCompletionScreen()
            return
        }
        if (index >= steps.lastIndex) {
            finishRosary()
            return
        }
        recordCompletedDecadeIfNeeded()
        move(index + 1)
    }

    fun goBack() {
        if (showingCompletion) return
        if (showingIntentionStep) {
            showingIntentionStep = false
            // Same haptic as every other step change.
            steps.getOrNull(index)?.let { playArrival(it, null) }
            return
        }
        if (index <= 0) return
        val previous = index - 1
        move(previous)
        // Stepping back from the Creed lands on the intention step, not past it.
        val landed = steps.getOrNull(previous)
        if (config.intentionsStep && landed?.kind == RosaryStepKind.SignOfTheCross && landed.stage == PrayTrackStage.Opening) {
            showingIntentionStep = true
        }
    }

    /** Complete decade: on to this decade's Glory Be, celebrating the decade once. */
    fun completeDecade() {
        val current = steps.getOrNull(index) ?: return
        val decade = current.decadeNumber ?: return
        val target = steps.indexOfFirst {
            it.decadeNumber == decade && it.kind == RosaryStepKind.GloryBe && it.id > current.id
        }
        if (target >= 0) move(target, viaCompleteDecade = true)
    }

    fun jumpTo(stage: PrayTrackStage) {
        val target = steps.indexOfFirst { it.stage == stage }
        if (target >= 0) move(target)
    }

    fun toggleIntention(intention: OfferIntention) {
        val ids = selectedIds.toMutableList()
        val titles = selectedTitles.toMutableList()
        val pos = ids.indexOf(intention.id)
        if (pos >= 0) {
            ids.removeAt(pos)
            if (pos < titles.size) titles.removeAt(pos)
        } else if (ids.size < 5) {
            ids += intention.id
            titles += intention.title
        }
        selectedIds = ids
        selectedTitles = titles
        if (!pendingReplace) sessionStore.updateIntentions(ids, titles, intention.category, intention.sourceId)
        haptics.selection(hapticEnabled)
    }

    val current = steps.getOrNull(index)
    val isPlate = current?.isPlate == true
    val canRetreat = index > 0 || showingIntentionStep
    val showCompleteDecade = current?.kind == RosaryStepKind.HailMary &&
        (current.hailMaryNumber ?: 0) in 1..9 &&
        current.decadeNumber != null &&
        !showingIntentionStep &&
        !showingCompletion
    val showBeads = config.showBeads &&
        language != PrayerLanguage.Bilingual &&
        !showingIntentionStep &&
        !isPlate &&
        current?.isFinis != true
    val progressLabel = when {
        showingIntentionStep -> current?.progressLabel ?: "Opening prayers"
        else -> current?.progressLabel ?: launch.mysterySet.titleText.english
    }
    val nextTitle = current?.nextLabel ?: "Next"
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // iOS `plateHeroImage`: art starts at rosaryMysteryArtworkTopInset (104 pt)
    // and ends at rosaryMysteryArtworkBottomFraction (0.58 of screen height).
    // The nearly-square window, plus bandFocus fill, shows the whole
    // Annunciation (angel, dove, Mary) with a small margin — unlike a 0.62H
    // y=0 crop, which zooms until the figures are clipped.
    val plateArtTopInset = RosarySpace.rosaryMysteryArtworkTopInset
    val plateArtBottom = screenHeight * RosarySpace.rosaryMysteryArtworkBottomFraction
    val plateArtHeight = (plateArtBottom - plateArtTopInset).coerceAtLeast(0.dp)
    // iOS textTop = imageBottom + Space.xl; reading already starts with Space.md.
    val plateHeroSpacer = plateArtBottom + RosarySpace.xl - RosarySpace.md
    // iOS plateEndSpacer + text padding: last line (Fruit) sits
    // `prayerReadingContentToActionGap` (48) above the floating action
    // (pill 52 + Space.lg). Android also clears navigationBars because the
    // footer is padded by them. ScrollMorph.tailPadding then guarantees at
    // least a 56 dp scroll range so the collapsed circle can appear.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Action clearance + 48 dp reading gap + nav, plus ScrollMorph.minimumRange
    // so a Pixel 7's slightly taller frame still overflows like the iPhone ref.
    val plateTail = 52.dp + RosarySpace.lg + 48.dp + navBottom + ScrollMorph.minimumRange.dp
    val plateTailForShot = plateTail
    val plateDensity = androidx.compose.ui.platform.LocalDensity.current
    // ~120 dp leftover places Fruit beside the collapsed circle, matching
    // iOS Fruit last ink at 0.899–0.915.
    val plateScrollLeftoverPx = with(plateDensity) { 120.dp.toPx() }

    // Reproduce the iOS plate ref: Fruit is visible above a collapsed scroll
    // circle. Scrolling all the way to max would trip ScrollMorph.expandGap and
    // morph the control into the Next pill, so stop just short of that threshold.
    // Re-apply whenever maxValue grows (fonts / first layout), otherwise the
    // first emission can be a tiny overflow and leftover is lost.
    LaunchedEffect(isPlate, launch.scrollPlateToEnd, index, showingIntentionStep, plateScrollLeftoverPx) {
        if (!launch.scrollPlateToEnd || !isPlate) return@LaunchedEffect
        snapshotFlow { prayerScroll.maxValue }
            .collect { max ->
                if (max <= ScrollMorph.minimumOffset.toInt()) return@collect
                actionLocked = false
                val target = (max - plateScrollLeftoverPx).toInt().coerceAtLeast(0)
                if (prayerScroll.value != target) {
                    prayerScroll.scrollTo(target)
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.prayBg),
    ) {

        if (confirmReplace) {
            AlertDialog(
                containerColor = palette.bg,
                tonalElevation = 0.dp,
                onDismissRequest = {
                    confirmReplace = false
                    closePrayerFlow()
                },
                title = { Text("Start a new rosary?") },
                text = {
                    Text("You already have a rosary in progress today. Starting fresh will replace it once you move past the first step.")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmReplace = false
                            configure(null, deferReplace = true)
                        },
                    ) { Text("Replace saved place") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        confirmReplace = false
                        closePrayerFlow()
                    }) { Text("Cancel") }
                },
            )
        }

        when {
            showingMichael -> {
                SaintMichaelScreen(
                    onDone = { showingMichael = false },
                    onClose = { showingMichael = false },
                    initialLanguage = language,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            showingCompletion -> {
                CompletionScreen(
                    mysterySet = launch.mysterySet,
                    quote = completionQuote ?: QuoteCatalog.all.first(),
                    intentionTitles = selectedTitles,
                    includeSaintMichael = true,
                    onDone = { finishRosary() },
                    onMichael = { showingMichael = true },
                    // iOS `isStillSettled: { !showingMichael }`: never ask over Saint Michael.
                    onReadyForReview = { if (!showingMichael) onReadyForReview() },
                    initiallyShowSetNotes = launch.showCompletionNotes,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                val header: @Composable () -> Unit = {
                    Column(Modifier.statusBarsPadding()) {
                        PrayFlowHeader(
                            progressLabel = progressLabel,
                            canRetreat = canRetreat,
                            onBack = { goBack() },
                            onSettings = { showCustomise = true },
                            onClose = { closePrayerFlow() },
                        )
                        current?.stage?.let { stage ->
                            SevenStageTrack(current = stage, onJump = { jumpTo(it) })
                        }
                    }
                }
                val footer: @Composable () -> Unit = {
                    if (showingIntentionStep) {
                        IntentionActionFooter(
                            onAdd = { showComposer = true },
                            onNext = { advance() },
                            modifier = Modifier.navigationBarsPadding(),
                        )
                    } else {
                        PrayActionFooter(
                            nextTitle = nextTitle,
                            showCompleteDecade = showCompleteDecade,
                            showLanguage = !isPlate,
                            language = language,
                            onNext = { advance() },
                            onCompleteDecade = { completeDecade() },
                            onLanguageChange = { next ->
                                if (next != language) {
                                    haptics.selection(hapticEnabled)
                                    onLanguageChange(next)
                                    if (!pendingReplace) sessionStore.updateSession { it.copy(language = next) }
                                }
                            },
                            modifier = Modifier.navigationBarsPadding(),
                            showScroll = showScrollCircle,
                            resetKey = index,
                            onScroll = {
                                val now = System.currentTimeMillis()
                                if (now - lastDragAtMs > 250L) {
                                    val maxOffset = prayerScroll.maxValue
                                    arrowArmed = (maxOffset - prayerScroll.value) > ScrollMorph.minimumOffset
                                    actionLocked = true
                                    scope.launch {
                                        prayerScroll.animateScrollTo(maxOffset)
                                        arrowArmed = false
                                    }
                                }
                            },
                        )
                    }
                }

                if (isPlate && current != null) {
                    Box(Modifier.fillMaxSize()) {
                        // Fixed hero, matching iOS plateHeroImage. Only the
                        // reading scrolls, so Fruit can rise without the
                        // painting leaving the top of the frame.
                        MysteryPlateArt(
                            step = current,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = plateArtTopInset)
                                .height(plateArtHeight),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(prayerScroll),
                        ) {
                            Spacer(Modifier.height(plateHeroSpacer))
                            MysteryPlateReading(
                                step = current,
                                language = language,
                            )
                            Spacer(Modifier.height(plateTailForShot))
                        }
                        header()
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) { footer() }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        header()
                        if (showingIntentionStep) {
                            PrayIntentionSheet(
                                intentions = listedIntentions,
                                selectedIds = selectedIds,
                                onToggle = { toggleIntention(it) },
                                onClear = {
                                    selectedIds = emptyList()
                                    selectedTitles = emptyList()
                                    if (!pendingReplace) sessionStore.updateIntentions(emptyList(), emptyList())
                                },
                                onAdd = { _ -> showComposer = true },
                                // iOS intentionStepLayer: the stage track's own bottom room (its
                                // 44 pt hit row plus 14 pt) plus prayerTitleTopPadding (4) put
                                // "Offer this Rosary for" 49.6 pt below the bars (iOS 1b97d1c
                                // capture, 7 Dec). Android's track box ends 14 dp below the bars,
                                // so add 36 dp here. (The -21 dp offset from c0545a4 pulled the
                                // title up onto the track.)
                                modifier = Modifier.weight(1f).padding(top = 36.dp),
                            )
                        } else {
                            val pinTop = current?.kind == RosaryStepKind.Creed
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = if (pinTop) Alignment.TopStart else Alignment.CenterStart,
                            ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(prayerScroll)
                                    .guideScreenMargins(),
                            ) {
                                current?.let { step ->
                                    // iOS column: padding(.top, prayerTitleTopPadding) = 4 (the
                                    // track already clears 48 pt), then locus padding.top 2, then
                                    // "1 of 10" / title with Space.sm + 4 pt under the count.
                                    Spacer(Modifier.height(4.dp + 2.dp))
                                    if (step.kind == RosaryStepKind.HailMary &&
                                        step.decadeNumber != null &&
                                        step.hailMaryNumber != null
                                    ) {
                                        Text(
                                            text = "${step.hailMaryNumber} of 10",
                                            style = RosaryType.captionMediumPray,
                                            color = palette.dim,
                                        )
                                        Spacer(Modifier.height(RosarySpace.sm + RosarySpace.xs))
                                    }
                                    step.title.resolved(language).takeIf { it.isNotBlank() }?.let { title ->
                                        Text(text = title, style = RosaryType.modalTitlePray, color = palette.ink)
                                    }
                                    if (language == PrayerLanguage.Bilingual) {
                                        step.title.latin.takeIf { it.isNotBlank() && it != step.title.english }?.let { latin ->
                                            Spacer(Modifier.height(RosarySpace.sm))
                                            Text(text = latin, style = RosaryType.bodyPray, color = palette.dim)
                                        }
                                    }
                                    val titleGap = if (step.kind == RosaryStepKind.SignOfTheCross) {
                                        RosarySpace.lg
                                    } else {
                                        RosarySpace.prayerTitleBodyGap
                                    }
                                    Spacer(Modifier.height(titleGap))
                                    step.body.let { body ->
                                        PrayerBody(
                                            text = body.primary(language),
                                            style = RosaryType.prayerTextReading,
                                            color = palette.ink,
                                        )
                                        body.secondary(language)?.let { latin ->
                                            Spacer(Modifier.height(RosarySpace.xl))
                                            PrayerBody(
                                                text = latin,
                                                style = RosaryType.prayerTextReading,
                                                color = palette.dim,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(RosarySpace.lg))
                            }
                            }
                        }
                        if (showBeads) {
                            BeadRail(
                                current = current?.bead,
                                // iOS beadShelf: padding(.horizontal, md) so the loop and
                                // crucifix sit inside the margins, padding(.top, xl) and
                                // padding(.bottom, sm); the prayer centres above that shelf.
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RosarySpace.md)
                                    .padding(top = RosarySpace.xl, bottom = RosarySpace.sm),
                            )
                        }
                        footer()
                    }
                }
            }
        }

        if (showComposer) {
            val paletteSheet = LocalThemePalette.current
            ModalBottomSheet(
                onDismissRequest = { showComposer = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = paletteSheet.bg,
                // The editor draws its own grabber; M3's default handle doubled it.
                dragHandle = null,
            ) {
                IntentionEditorScreen(
                    existing = null,
                    onBack = { showComposer = false },
                    onSave = { draft ->
                        val added = sessionStore.addIntention(
                            title = draft.title,
                            note = draft.note,
                            category = draft.category,
                            accent = draft.accent,
                            emoji = draft.emoji,
                            pin = draft.isPinned,
                        )
                        toggleIntention(added)
                        showComposer = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (showCustomise) {
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            // Modal windows in the Roborazzi harness may not see the test
            // status-bar inset (0 dp); fall back to the real Pixel 7 value
            // so the large detent sits just below 9:41, like iOS.
            val sheetTopGap = if (statusTop > 0.dp) statusTop else 52.57.dp
            ModalBottomSheet(
                onDismissRequest = { showCustomise = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                modifier = Modifier.padding(top = sheetTopGap),
                containerColor = palette.groupedBackground,
                contentColor = palette.ink,
                tonalElevation = 0.dp,
            ) {
                // iOS uses presentationDetents([.large]) — just below the
                // status bar — not a 75% peek.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(bottom = RosarySpace.md),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .guideScreenMargins(),
                    ) {
                        Text(
                            text = "Customise rosary",
                            style = RosaryType.navigationTitlePray,
                            color = palette.ink,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        TextButton(
                            onClick = { showCustomise = false },
                            modifier = Modifier.align(Alignment.CenterEnd),
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                contentColor = palette.accentText,
                            ),
                        ) {
                            Text("Done")
                        }
                    }
                    CustomiseRosaryScreen(
                        config = settingsConfig.copy(showBeads = config.showBeads),
                        // Settings change; the flow rebuilds from here on (see settingsConfig above).
                        onConfigChange = { next -> onRosaryConfigChange(next) },
                        onBack = { showCustomise = false },
                        showChrome = false,
                        initialTranslationMenu = launch.showTranslationMenu,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }
    }
}
