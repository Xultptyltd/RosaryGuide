import SwiftUI

private struct HomeCTABottomPreferenceKey: PreferenceKey {
    static var defaultValue: CGFloat = 0

    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = nextValue()
    }
}

struct HomeView: View {
    @State private var guideTour = GuideTourStore.shared
    @Environment(SettingsStore.self) private var settings
    @Environment(SessionStore.self) private var session
    @Environment(OfferStore.self) private var offer
    @Environment(\.palette) private var palette
    @Environment(\.guideLayout) private var guideLayout
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Binding var prayLaunch: PrayLaunch?
    var completionScrollReset = 0
    /// Opens the Feasts tab ("View all" on Upcoming feast days).
    var onViewAllFeasts: () -> Void = {}

    @State private var selectedSet: MysterySetKind?
    @State private var showIntentionSheet = false
    @State private var chosenIntentionId: UUID?
    /// Pinned intention filled in automatically on appear (not a user choice).
    @State private var autoPinnedIntentionId: UUID?
    @State private var chosenIntentionTitle = ""
    @State private var chosenIntentionNote = ""
    @State private var intentionSelectionExplicit = false
    @AppStorage("offer.hideIntentionText") private var hideIntentionText = false
    @State private var openFeastID: String?
    @State private var weekFeastInfo: DatedFeast?
    @State private var pendingFeastDetail: DatedFeast?
    @State private var selectedMysteryDetail: Mystery?
    @State private var pendingMysteryPrayer: PrayLaunch?
    @State private var mysteryScrollID: String?
    /// Visible page in the opened mystery sheet; swiping moves through the set in order.
    @State private var mysteryDetailPageID: String?
    @State private var selectedLiturgicalVerse: LiturgicalVerse?
    @State private var navigationPath = NavigationPath()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    // Archived pending a product decision: keep the Home Daily Scripture implementation
    // and its detail sheet recoverable without showing the section in the current Home UI.
    private static let showDailyScriptureOnHome = false

    @Environment(DayClock.self) private var dayClock
    /// Reads the day clock so Home redraws when the day rolls over.
    private var today: Date { _ = dayClock.today; return Date() }
    private var assignment: MysteryAssignment {
        MysteryCalendar.assignment(on: today)
    }
    /// A hand-picked set wins; otherwise a feast's recommended set, or the weekday set.
    private var currentSet: MysterySetKind {
        #if DEBUG
        if let value = UserDefaults.standard.string(forKey: "RGDebugMysterySet"),
           let set = MysterySetKind(rawValue: value) { return set }
        #endif
        return assignment.shownSet(manual: selectedSet, prefersWeekday: dayClock.prefersWeekdaySet)
    }
    private var mysteries: [Mystery] { MysteryCatalog.mysteries(for: currentSet) }
    /// Only an intention the user picked here pre-selects on the intention step.
    /// The auto-shown pinned intention does not; a new Rosary starts with none.
    private var explicitLaunchIntentionId: UUID? {
        guard let chosenIntentionId, chosenIntentionId != autoPinnedIntentionId else { return nil }
        return chosenIntentionId
    }

    private var currentIntention: OfferIntention? {
        if let chosenIntentionId {
            return offer.intention(id: chosenIntentionId)
        }
        if intentionSelectionExplicit {
            return nil
        }
        return offer.sortedIntentions.first(where: \.isPinned)
    }
    private var nextRelevantFeast: DatedFeast? {
        if let feast = assignment.feast { return feast }
        return FeastCatalog.upcoming(from: today, limit: 12).first {
            !Calendar.current.isDate($0.date, inSameDayAs: today)
        }
    }
    /// Highest-ranked FeastCatalog entry for calendar today, if any.
    private var todaysCatalogFeast: DatedFeast? {
        FeastCatalog.feasts(on: today)
            .sorted { feastRankScore($0.feast.rank) > feastRankScore($1.feast.rank) }
            .first
    }
    /// Future feasts only (excludes today) for the secondary list under the featured card.
    private var upcomingPreviewFeasts: [DatedFeast] {
        Array(
            FeastCatalog.upcoming(from: today, limit: 16)
                .filter { !Calendar.current.isDate($0.date, inSameDayAs: today) }
                .prefix(3)
        )
    }
    /// Featured card: today's feast when present, otherwise the next upcoming feast.
    private var feastDaysFeatured: DatedFeast? {
        todaysCatalogFeast ?? upcomingPreviewFeasts.first ?? nextRelevantFeast
    }
    private func feastRankScore(_ rank: FeastRank) -> Int {
        switch rank {
        case .solemnity: return 5
        case .feast: return 4
        case .memorial: return 3
        case .optionalMemorial: return 2
        case .seasonal: return 1
        }
    }

    /// Home's first-load settle. Starts shown if it has already played this launch.

    @State private var viewport = CGSize(width: 390, height: 720)
    @State private var topInset: CGFloat = 47
    @State private var bottomInset: CGFloat = 83
    @State private var measuredCTABottom: CGFloat = 0
    @State private var collapseHeroTopBand = false

    var body: some View {
        NavigationStack(path: $navigationPath) {
            ScrollViewReader { proxy in
                ScrollView(.vertical, showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 0) {
                        hero(topInset: topInset, viewport: viewport.height + topInset)
                            .frame(width: viewport.width)
                            .id("home-top")
                        sheet(width: viewport.width, gutter: AppTheme.gutter(for: viewport.width))
                            .padding(.top, -36)
                            .frame(width: viewport.width)
                    }
                    .frame(width: viewport.width, alignment: .top)
                }
                .task(id: guideTour.step) {
                    guard guideTour.step == .today else { return }
                    try? await Task.sleep(for: .milliseconds(150))
                    guard !Task.isCancelled else { return }
                    proxy.scrollTo(GuideTourStep.today, anchor: .center)
                }
                // System tab-bar safe area plus a content margin, so the last card can
                // scroll fully clear of the liquid tab bar.
                .guideTabBarPadding()
                // Always allow scrolling so content margins can carry the last
                // card clear of the tab bar. `.basedOnSize` treated short AX
                // layouts as fitting and pinned the mystery rail under the bar.
                .onChange(of: completionScrollReset) { _, _ in
                    // Feast details can also launch the flow from this tab; preserve that destination.
                    guard navigationPath.isEmpty else { return }
                    var transaction = Transaction()
                    transaction.disablesAnimations = true
                    withTransaction(transaction) {
                        proxy.scrollTo("home-top", anchor: .top)
                    }
                }
                #if DEBUG
                // `-RGDebugHomeMysteries`: scrolls to the mystery cards for screenshots.
                .task {
                    guard DebugHooks.has("-RGDebugHomeMysteries") else { return }
                    try? await Task.sleep(for: .seconds(3))
                    proxy.scrollTo("home-mysteries", anchor: .center)
                }
                // `-RGDebugHomeWeek`: scrolls to This week for screenshots.
                .task {
                    guard DebugHooks.has("-RGDebugHomeWeek") else { return }
                    try? await Task.sleep(for: .seconds(3))
                    proxy.scrollTo("home-week", anchor: .center)
                }
                // `-RGDebugHomeFeasts`: scrolls to Upcoming feast days for screenshots.
                .task {
                    guard DebugHooks.has("-RGDebugHomeFeasts") else { return }
                    try? await Task.sleep(for: .seconds(3))
                    proxy.scrollTo("home-feasts", anchor: .center)
                }
                #endif
                .onPreferenceChange(HomeCTABottomPreferenceKey.self) { value in
                    measuredCTABottom = value
                    updateHeroTopBandIfNeeded()
                }
            }
            .ignoresSafeArea(edges: .top)
            .guidePageChrome(ambientBackground: true)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: DatedFeast.self) { item in
                FeastDetailView(prayLaunch: $prayLaunch, item: item)
            }
        }
        .background {
            GeometryReader { geo in
                Color.clear
                    .onAppear { captureMetrics(geo) }
                    .onChange(of: geo.size) { _, _ in captureMetrics(geo) }
                    .accessibilityHidden(true)
            }
        }
        .onAppear {
            syncCurrentIntentionIfNeeded()
        }
        .onChange(of: dayClock.today) { _, _ in
            // A new day starts on its own default set.
            selectedSet = nil
        }
        .onChange(of: currentSet) { _, _ in
            mysteryScrollID = mysteries.first?.id
        }
        .onChange(of: chosenIntentionId) { _, _ in
            intentionSelectionExplicit = true
        }
        .onChange(of: showIntentionSheet) { _, showing in
            // Any choice made in the sheet counts as the user's, even the pinned one.
            if showing { autoPinnedIntentionId = nil }
        }
        .sheet(isPresented: $showIntentionSheet) {
            PrayIntentionSheet(
                chosenId: $chosenIntentionId,
                chosenTitle: $chosenIntentionTitle,
                chosenNote: $chosenIntentionNote,
                mysterySet: currentSet
            )
            .environment(offer)
            .environment(\.palette, palette)
        }
        .sheet(item: $weekFeastInfo, onDismiss: {
            if let item = pendingFeastDetail {
                pendingFeastDetail = nil
                navigationPath.append(item)
            }
        }) { item in
            weekFeastSheet(item)
                .presentationDetents([.height(weekFeastSheetHeight(for: item)), .large])
                .presentationDragIndicator(.visible)
                .presentationCornerRadius(AppTheme.containerRadius)
        }
        .sheet(item: $selectedMysteryDetail, onDismiss: {
            // Leave the Home rail on the last mystery read, so closing feels continuous.
            if let page = mysteryDetailPageID, mysteries.contains(where: { $0.id == page }) {
                mysteryScrollID = page
            }
            mysteryDetailPageID = nil
            if let launch = pendingMysteryPrayer {
                pendingMysteryPrayer = nil
                prayLaunch = launch
            }
        }) { mystery in
            mysteryDetailPager(startingAt: mystery)
                .presentationDetents([.height(mysteryDetailSheetHeight(for: mystery)), .large])
                .presentationDragIndicator(.visible)
                .presentationCornerRadius(AppTheme.containerRadius)
        }
        .sheet(item: $selectedLiturgicalVerse) { verse in
            liturgicalVerseSheet(verse)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationCornerRadius(AppTheme.containerRadius)
        }

    }

    private func captureMetrics(_ geo: GeometryProxy) {
        viewport = geo.size
        topInset = geo.safeAreaInsets.top
        bottomInset = geo.safeAreaInsets.bottom
        updateHeroTopBandIfNeeded()
    }

    private func updateHeroTopBandIfNeeded() {
        guard measuredCTABottom > 0, viewport.height > 0 else { return }
        let visibleBottom = viewport.height - bottomInset - AppTheme.tabBarContentClearance
        let shouldCollapse = measuredCTABottom > visibleBottom
        guard shouldCollapse != collapseHeroTopBand else { return }
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            collapseHeroTopBand = shouldCollapse
        }
    }

    private func hero(topInset: CGFloat, viewport: CGFloat) -> some View {
        // Top band above the artwork: 60% of the status-bar inset.
        let artworkTop = collapseHeroTopBand ? 0 : (topInset * 0.6).rounded()
        // Home is a grouped (glow) page: the hero dissolves into the grouped colour.
        return ZStack(alignment: .top) {
            palette.groupedBackground
            MysteryArtworkView(set: currentSet, kind: .heroTall)
                .frame(height: AppTheme.homeHeroHeight(viewport: viewport, capped: guideLayout.readableWidth.isFinite) + topInset)
                .clipped()
                .overlay {
                    LinearGradient(
                        stops: [
                            .init(color: palette.groupedBackground.opacity(colorScheme == .light ? 0.18 : 0.34), location: 0),
                            .init(color: .clear, location: 0.22),
                            .init(color: palette.groupedBackground.opacity(0.55), location: 0.64),
                            .init(color: palette.groupedBackground, location: 0.86),
                            .init(color: palette.groupedBackground, location: 1)
                        ],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                }
                .padding(.top, artworkTop)
            HStack(alignment: .center, spacing: AppTheme.Space.md) {
                HomeStreakControl()
                Spacer(minLength: 0)
                glassTheme
            }
            .padding(.top, topInset)
            .guideScreenMargins()
            .guideReadableColumn()
        }
        .frame(height: AppTheme.homeHeroHeight(viewport: viewport, capped: guideLayout.readableWidth.isFinite) + topInset + artworkTop)
    }

    private var glassTheme: some View {
        return Menu {
            Picker("Appearance", selection: settings.appearanceWithTransition) {
                Text("Light").tag(AppearancePreference.light)
                Text("Dark").tag(AppearancePreference.dark)
                Text("System").tag(AppearancePreference.system)
            }
        } label: {
            Label(colorScheme == .light ? "Light" : "Dark", systemImage: colorScheme == .light ? "sun.max.fill" : "moon.fill")
                .labelStyle(.titleAndIcon)
                .font(AppTheme.TypeRole.label(weight: .medium))
                .foregroundStyle(palette.ink)
                .padding(.horizontal, 14)
                .frame(minHeight: AppTheme.Accessibility.minHitTarget)
                .background {
                    Capsule()
                        .fill(.clear)
                        .guideFloatingGlass(in: Capsule(), palette: palette)
                }
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .guidePressable()
        .accessibilityLabel("Appearance")
        .accessibilityValue(colorScheme == .light ? "Light" : "Dark")
    }

    /// Small centred tertiary pill at the end of Home that opens the share sheet.
    /// Shares the App Store page once `AppStoreLinks.appID` is set, the website until then.
    private var shareAppButton: some View {
        ShareLink(
            item: AppStoreLinks.productPage ?? URL(string: "https://rosaryguide.app")!,
            subject: Text("Rosary Guide"),
            message: Text("I've been praying the Rosary with Rosary Guide. Take a look:"),
            // Share sheet header shows the blue icon (IconPreviewBlue is the same artwork as
            // the primary AppIcon) instead of the site's preview.
            preview: SharePreview("Rosary Guide", image: Image("IconPreviewBlue"))
        ) {
            HStack(spacing: AppTheme.Space.sm) {
                Image(systemName: "square.and.arrow.up")
                    .guideSymbol(size: 15, weight: .medium)
                Text("Share Rosary Guide")
                    .font(AppTheme.TypeRole.callout)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .foregroundStyle(palette.tertiaryButtonText)
            .padding(.horizontal, AppTheme.Space.lg)
            .frame(height: AppTheme.Accessibility.minHitTarget)
            .background(palette.tertiaryButtonFill, in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .simultaneousGesture(TapGesture().onEnded {
            HapticService.play(.light, enabled: settings.hapticsEnabled)
        })
        .accessibilityLabel("Share Rosary Guide")
    }

    private func sheet(width: CGFloat, gutter: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 0) {
                Text(today.formatted(.dateTime.weekday(.wide).month(.wide).day()))
                    .font(AppTheme.TypeRole.label)
                    .foregroundStyle(palette.dim)
                    .padding(.bottom, AppTheme.Space.md)

                GuideDisplayTitle(
                    text: homeMysteryTitle,
                    size: AppTheme.homeTitleSize(width: width),
                    color: palette.ink
                )
                .contentTransition(reduceMotion ? .identity : .opacity)
                .guideAnimation(MotionTokens.selection, value: currentSet)

                // On a feast with its own set, the feast paragraph takes the subtitle's place.
                // Advent and Lent Sundays use the same paragraph.
                if showsFeastLine {
                    feastOffer()
                        .padding(.top, AppTheme.Space.md)
                } else {
                    Text(currentSet.themeSummary)
                        .guideThemeSummaryStyle()
                        .padding(.top, AppTheme.Space.md)
                        .contentTransition(reduceMotion ? .identity : .opacity)
                        .guideAnimation(MotionTokens.selection, value: currentSet)
                }

                setPicker
                    .padding(.top, AppTheme.Space.xl)

                primaryTodayCTA
                    .guideTourTarget(.today)
                    .padding(.top, AppTheme.Space.lg)
                    .background {
                        GeometryReader { geometry in
                            Color.clear.preference(
                                key: HomeCTABottomPreferenceKey.self,
                                value: geometry.frame(in: .global).maxY
                            )
                        }
                    }

                // No section boundary: heading and carousel sit directly on the page.
                mysteryRail(gutter: gutter)
                    .padding(.top, AppTheme.Space.xxl)
                    .id("home-mysteries")

                if Self.showDailyScriptureOnHome {
                    liturgicalVerseSection
                        .padding(.top, AppTheme.sectionGap)
                }
            }
            .padding(.horizontal, gutter)
            .guideReadableColumn(preferred: AppTheme.Layout.articlePreferredWidth)

            // Outside the readable column so the line spans the Home sheet on iPhone and iPad.
            GuideSectionDivider()
                .padding(.vertical, AppTheme.Space.lg)

            VStack(alignment: .leading, spacing: AppTheme.sectionTitleGap) {
                GuideSectionLabel(text: "Upcoming feast days", prominence: .strong)
                comingUpSection
            }
            .id("home-feasts")
            // Tighten the gap below the last feast row before This week.
            .padding(.bottom, -AppTheme.Space.md)
            .padding(.horizontal, gutter)
            .guideReadableColumn(preferred: AppTheme.Layout.articlePreferredWidth)

            GuideSectionDivider()
                .padding(.vertical, AppTheme.Space.lg)

            VStack(alignment: .leading, spacing: AppTheme.Space.sm) {
                GuideSectionLabel(text: "This week", prominence: .strong)
                weekGlance
            }
            .id("home-week")
            .padding(.horizontal, gutter)
            .guideReadableColumn(preferred: AppTheme.Layout.articlePreferredWidth)
        }
        .padding(.top, AppTheme.Space.sm)
        .padding(.bottom, AppTheme.Space.xxl)
    }

    private func syncCurrentIntentionIfNeeded() {
        guard chosenIntentionId == nil, chosenIntentionTitle.isEmpty else { return }
        guard let pinned = offer.sortedIntentions.first(where: \.isPinned) else { return }
        chosenIntentionId = pinned.id
        autoPinnedIntentionId = pinned.id
        chosenIntentionTitle = pinned.title
        chosenIntentionNote = pinned.note ?? ""
        intentionSelectionExplicit = false
    }

    private var primaryTodayCTA: some View {
        PillButton(title: primaryPrayerTitle) {
            if let resumable = matchingResumableSession {
                prayLaunch = .resume(resumable)
            } else {
                prayLaunch = .fresh(currentSet, intentionId: explicitLaunchIntentionId)
            }
        }
    }

    private var primaryPrayerTitle: String {
        if let resumable = matchingResumableSession {
            return resumable.continueCTATitle
        }
        if session.completedToday(currentSet) {
            return "Pray again"
        }
        return isShowingTodayMysteries ? "Pray today's mysteries" : "Pray the \(currentSet.shortName) Mysteries"
    }

    private var matchingResumableSession: PrayerSession? {
        guard let resumable = session.resumableSession, resumable.mysterySet == currentSet else { return nil }
        return resumable
    }

    private var liturgicalVerseSection: some View {
        let verse = LiturgicalVerseCatalog.verse(for: today, translation: settings.rosaryConfig.translation)
        return Button {
            HapticService.play(.light, enabled: settings.hapticsEnabled)
            selectedLiturgicalVerse = verse
        } label: {
            VStack(alignment: .leading, spacing: AppTheme.Space.lg) {
                GuideSectionLabel(text: "Daily Scripture", prominence: .strong)

                Text(verse.homeDisplayExcerpt)
                    .font(AppTheme.TypeRole.body)
                    .foregroundStyle(palette.dim)
                    .lineSpacing(6)
                    .lineLimit(5)
                    .fixedSize(horizontal: false, vertical: true)

                HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                    VStack(alignment: .leading, spacing: AppTheme.Space.xs) {
                        Text(verse.reference)
                            .font(AppTheme.TypeRole.label(weight: .semibold))
                            .foregroundStyle(palette.ink)
                        if let secondaryCitation = verse.secondaryCitation {
                            Text(secondaryCitation)
                                .font(AppTheme.TypeRole.caption)
                                .foregroundStyle(palette.secondaryText)
                        }
                    }
                    Spacer(minLength: AppTheme.Space.sm)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Daily scripture. \(verse.homeExcerpt). \(verse.citationLine)")
        .accessibilityHint("Shows the fuller Scripture passage")
    }

    private func liturgicalVerseSheet(_ verse: LiturgicalVerse) -> some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: AppTheme.Space.lg) {
                GuideSectionLabel(text: "Daily Scripture", prominence: .strong)

                Text(verse.reference)
                    .font(AppTheme.TypeRole.sectionTitle)
                    .foregroundStyle(palette.ink)
                    .fixedSize(horizontal: false, vertical: true)

                if let secondaryCitation = verse.secondaryCitation {
                    Text(secondaryCitation)
                        .font(AppTheme.TypeRole.caption)
                        .foregroundStyle(palette.secondaryText)
                }

                Text(verse.fullText)
                    .font(AppTheme.TypeRole.bodySmall)
                    .foregroundStyle(palette.textPrimary)
                    .lineSpacing(7)
                    .fixedSize(horizontal: false, vertical: true)

                Spacer(minLength: 0)
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .guideScreenMargins()
            .padding(.top, AppTheme.Space.xxl)
            .padding(.bottom, AppTheme.Space.xl)
        }
        .background(palette.bg)
    }

    private var comingUpSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let featured = feastDaysFeatured {
                feastFeatureCard(featured)
            }
        }
    }

    private func feastFeatureCard(_ featured: DatedFeast) -> some View {
        let isToday = Calendar.current.isDate(featured.date, inSameDayAs: today)
        // Secondary rows are always future feasts; when today is featured, take the first two upcoming.
        let remaining = Array(
            (isToday ? upcomingPreviewFeasts : Array(upcomingPreviewFeasts.dropFirst()))
                .prefix(2)
        )
        let shape = RoundedRectangle(cornerRadius: AppTheme.containerRadius, style: .continuous)
        return VStack(alignment: .leading, spacing: 0) {
            NavigationLink {
                FeastDetailView(prayLaunch: $prayLaunch, item: featured)
            } label: {
                VStack(alignment: .leading, spacing: 0) {
                    Color.clear
                        .frame(height: 176)
                        .overlay {
                            if let path = ArtCatalog.feastHeroPath(feastId: featured.feast.id, scheme: colorScheme) {
                                FocusedRasterImage(
                                    directory: path.directory,
                                    name: path.name,
                                    ext: path.ext,
                                    coversSubject: true
                                )
                            } else {
                                MysteryArtworkView(set: featured.feast.suggestedMysterySet ?? .glorious, mysteryNumber: 5, kind: .plateWide)
                            }
                        }
                        .mask(alignment: .bottom) {
                            VStack(spacing: AppTheme.Space.none) {
                                Rectangle()
                                LinearGradient(colors: [.black, .clear], startPoint: .top, endPoint: .bottom)
                                    .frame(height: AppTheme.Space.xxl * 2)
                            }
                        }
                        .clipped()
                        .overlay(alignment: .topLeading) {
                            if isToday {
                                // Same TODAY pill as the This week calendar (colors, font, padding, Capsule).
                                Text("TODAY")
                                    .font(AppTheme.TypeRole.caption(weight: .semibold))
                                    .tracking(0.6)
                                    .foregroundStyle(palette.todayPillText)
                                    .padding(.horizontal, AppTheme.Space.sm)
                                    .padding(.vertical, AppTheme.Space.xs)
                                    .background(palette.todayPillFill, in: Capsule())
                                    .padding(AppTheme.Space.lg)
                            }
                        }

                    VStack(alignment: .leading, spacing: AppTheme.Space.xs) {
                        // Today's badge sits in the card's top-left corner (overlay above).
                        if !isToday {
                            Text("Next · \(featured.date.formatted(.dateTime.day().month(.wide)))".uppercased())
                                .font(AppTheme.TypeRole.caption(weight: .medium))
                                .tracking(AppTheme.Component.eyebrowTracking)
                                .foregroundStyle(palette.faint)
                        }
                        WordSafeText(featured.feast.shortTitle, font: AppTheme.TypeRole.headingCardUIFont, color: palette.ink)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        // Keep the navigation chevron aligned with the description.
                        HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                            Text(featured.feast.tagline)
                                .font(AppTheme.TypeRole.rhythmCaption())
                                .foregroundStyle(palette.dim)
                                .lineLimit(dynamicTypeSize.isAccessibilitySize ? 3 : 1)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            Image(systemName: "chevron.right")
                                .font(AppTheme.TypeRole.caption(weight: .medium))
                                .foregroundStyle(palette.faint)
                                .accessibilityHidden(true)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, AppTheme.Space.lg)
                    // Extra breathing room below the artwork, using the shared spacing scale.
                    .padding(.top, AppTheme.Space.lg + AppTheme.Space.xs)
                    .padding(.bottom, AppTheme.Space.lg)
                }
                .contentShape(shape)
                .guideArtCard()
            }
            .buttonStyle(.plain)
            .guidePressable()

            VStack(spacing: 0) {
                ForEach(Array(remaining.enumerated()), id: \.element.id) { index, item in
                    if index > 0 { Hairline() }
                    NavigationLink {
                        FeastDetailView(prayLaunch: $prayLaunch, item: item)
                    } label: {
                        feastListRow(item)
                    }
                    .buttonStyle(.plain)
                    .guidePressable()
                }
            }
            .padding(.top, AppTheme.Space.sm)

            // Match the black/white secondary action on Profile.
            PillButton(title: "View all feasts", filled: false) {
                onViewAllFeasts()
            }
            .padding(.top, AppTheme.Space.md)
        }
    }

    private func feastListRow(_ item: DatedFeast) -> some View {
        HStack(alignment: .center, spacing: AppTheme.Space.md) {
            VStack(spacing: 2) {
                Text(item.date.formatted(.dateTime.day(.twoDigits)))
                    .font(AppTheme.TypeRole.headingSecondary)
                    .foregroundStyle(palette.ink)
                Text(item.date.formatted(.dateTime.month(.abbreviated)).uppercased())
                    .font(AppTheme.TypeRole.caption(weight: .medium))
                    .tracking(AppTheme.Component.eyebrowTracking)
                    .foregroundStyle(palette.faint)
            }
            .frame(minWidth: 44)
            .padding(.trailing, AppTheme.Space.xs)
            .accessibilityHidden(true)
            // Later rows show date and title only; the featured card keeps the tagline.
            Text(item.feast.shortTitle)
                .font(AppTheme.TypeRole.body)
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
            Image(systemName: "chevron.right")
                .font(AppTheme.TypeRole.caption(weight: .medium))
                .foregroundStyle(palette.faint)
                .accessibilityHidden(true)
        }
        .padding(.vertical, AppTheme.Space.md)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(item.feast.shortTitle), \(item.date.formatted(.dateTime.day().month(.wide))). \(item.feast.tagline)")
    }

    private func feastDateText(_ date: Date) -> some View {
        Text(date.formatted(.dateTime.day().month(.abbreviated)))
            .font(AppTheme.TypeRole.label(weight: .medium))
            .tracking(AppTheme.Component.sectionLabelTracking)
            .textCase(.uppercase)
            .foregroundStyle(palette.dim)
    }

    private var weekGlance: some View {
        let week = MysteryCalendar.week(containing: today)
        return VStack(spacing: 0) {
            ForEach(Array(week.enumerated()), id: \.element.0) { index, entry in
                weekRow(day: entry.0, assignment: entry.1)
                if index < week.count - 1 {
                    let nextIsToday = Calendar.current.isDateInToday(week[index + 1].0)
                    let isToday = Calendar.current.isDateInToday(entry.0)
                    // Softened dividers; none against the highlighted today row.
                    Hairline()
                        .opacity(isToday || nextIsToday ? 0 : 0.6)
                }
            }
        }
    }

    private func weekRow(day: Date, assignment: MysteryAssignment) -> some View {
        let prayed = session.prayed(on: day)
        let isToday = Calendar.current.isDateInToday(day)
        // Accessibility sizes: the mystery set moves under the date instead of truncating.
        let stacked = dynamicTypeSize.isAccessibilitySize
        let rowLayout = stacked
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: AppTheme.Space.xs))
            : AnyLayout(HStackLayout(alignment: .center, spacing: AppTheme.Space.md))  // Weekday, set and check centre on the full row.

        return rowLayout {
            Text(day.formatted(.dateTime.weekday(.abbreviated)))
                .font(AppTheme.TypeRole.body(weight: .medium))
                .foregroundStyle(palette.ink)
                .lineLimit(1)
                .frame(minWidth: 44, alignment: .leading)

            VStack(alignment: .leading, spacing: 2) {
                // Today's row is marked by its surface; VoiceOver says "today" via the row label.
                Text(day.formatted(.dateTime.day().month(.abbreviated)))
                    .font(AppTheme.TypeRole.supportingLabel)
                    .foregroundStyle(isToday ? palette.ink : palette.dim)
                if let feast = assignment.feast {
                    Text(feast.feast.shortTitle)
                        .font(AppTheme.TypeRole.caption)
                        .foregroundStyle(palette.faint)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            HStack(spacing: AppTheme.Space.sm) {
                Text(assignment.set.shortName)
                    .font(isToday ? AppTheme.TypeRole.body(weight: .medium) : AppTheme.TypeRole.body)
                    .foregroundStyle(isToday ? palette.ink : palette.dim)
                    .fixedSize(horizontal: false, vertical: true)
                // Fixed trailing slot keeps set names aligned whether or not the day is prayed.
                PrayedTick(size: 18, color: palette.accent)
                    .opacity(prayed ? 1 : 0)
                    .frame(width: 22, height: 22)
                    .accessibilityHidden(true)
            }
        }
        .padding(.vertical, AppTheme.Space.md)
        .padding(.horizontal, isToday ? AppTheme.Space.md : 0)
        .background {
            if isToday {
                let shape = RoundedRectangle(cornerRadius: AppTheme.Space.md, style: .continuous)
                if colorScheme == .dark {
                    shape.fill(palette.ink.opacity(0.07))
                } else {
                    // Light: a white card on the near-white page, with the card rim.
                    shape.fill(palette.cardSurface(on: .grouped))
                        .overlay { shape.strokeBorder(palette.cardSurfaceStroke, lineWidth: AppTheme.Component.panelStrokeWidth) }
                }
            }
        }
        .padding(.horizontal, isToday ? -AppTheme.Space.md : 0)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(weekAccessibilityLabel(day: day, assignment: assignment, prayed: prayed))
    }

    private func weekAccessibilityLabel(day: Date, assignment: MysteryAssignment, prayed: Bool) -> String {
        var parts = [day.formatted(.dateTime.weekday(.wide).day().month(.wide))]
        if Calendar.current.isDateInToday(day) { parts.append("today") }
        if let feast = assignment.feast { parts.append(feast.feast.shortTitle) }
        parts.append("\(assignment.set.shortName) Mysteries")
        if prayed { parts.append("prayed") }
        return parts.joined(separator: ", ")
    }

    private func weekFeastSheet(_ item: DatedFeast) -> some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: AppTheme.Space.xl) {
                VStack(alignment: .leading, spacing: AppTheme.Space.sm) {
                    HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                        Image(systemName: "crown.fill")
                            .guideSymbol(size: 12, weight: .regular)
                            .foregroundStyle(palette.feastIndicator)
                        Text("\(item.feast.rank.title) · \(item.date.formatted(.dateTime.day().month(.wide).year()))")
                            .font(AppTheme.TypeRole.caption)
                            .foregroundStyle(palette.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Text(item.feast.shortTitle)
                        .font(AppTheme.TypeRole.headingPrimary)
                        .foregroundStyle(palette.textPrimary)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Text(weekFeastDescription(for: item.feast))
                    .font(AppTheme.TypeRole.body)
                    .lineSpacing(5)
                    .foregroundStyle(palette.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .guideScreenMargins()
            .padding(.top, AppTheme.Space.xxl)
            .padding(.bottom, AppTheme.Space.xl)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            PillButton(title: "Explore this feast", filled: false) {
                pendingFeastDetail = item
                weekFeastInfo = nil
            }
            .guideScreenMargins()
            .padding(.vertical, AppTheme.Space.lg)
            .guideFooterBackdrop()
        }
        .background(palette.bg)
    }

    private func weekFeastSheetHeight(for item: DatedFeast) -> CGFloat {
        let titleLines = item.feast.shortTitle.count > 28 ? 2 : 1
        let description = weekFeastDescription(for: item.feast)
        let descriptionLines = CGFloat(max(3, Int(ceil(Double(description.count) / 42.0))))
        let estimated = 184 + CGFloat(titleLines * 40) + descriptionLines * 25 + AppTheme.Component.pillHeight
        return dynamicTypeSize.isAccessibilitySize ? 640 : min(max(estimated, 460), 640)
    }

    private func weekFeastDescription(for feast: Feast) -> String {
        switch feast.id {
        case "michael":
            return "The Church celebrates the three archangels named in Scripture: Michael, defender against evil; Gabriel, messenger of the Annunciation; and Raphael, healer and guide. This feast honors God’s angelic servants and their work in salvation history."
        case "guardian-angels":
            return "The Church gives thanks for the guardian angels, whom God entrusts to watch over and guide His people. This memorial celebrates God’s personal care for each soul through these unseen companions."
        default:
            if let narrative = FeastNarratives.narrative(for: feast.id) {
                return narrative.about
            }
            return feast.summary
        }
    }

    private static let feastSetURL = URL(string: "rosaryguide-home://feast-set")!
    private static let weekdaySetURL = URL(string: "rosaryguide-home://weekday-set")!

    /// On a feast with its own recommended set, one paragraph that wraps naturally. With the
    /// feast's set showing it ends in "Back to today"; with the weekday set showing, the set
    /// name links back to the feast's set.
    /// The feast line shows while the feast's set or the weekday set is on screen.
    private var showsFeastLine: Bool {
        guard assignment.feastLine != nil, let suggested = assignment.feastSuggestion else { return false }
        return currentSet == suggested || currentSet == assignment.set
    }

    @ViewBuilder
    private func feastOffer() -> some View {
        if let line = assignment.feastLine, let suggested = assignment.feastSuggestion, showsFeastLine {
            let showingFeastSet = currentSet == suggested
            Text(feastLineText(line, showingFeastSet: showingFeastSet))
                .font(AppTheme.TypeRole.themeSummary)
                .foregroundStyle(palette.textSecondary)
                .lineSpacing(4)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
                .environment(\.openURL, OpenURLAction { url in
                    switch url {
                    case Self.feastSetURL: chooseFeastSet(true)
                    case Self.weekdaySetURL: chooseFeastSet(false)
                    default: return .systemAction
                    }
                    return .handled
                })
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(line.text)
                .accessibilityAction(named: showingFeastSet
                                     ? "Back to today's \(assignment.set.shortName) Mysteries"
                                     : "Pray the \(line.setName)") {
                    chooseFeastSet(!showingFeastSet)
                }
        }
    }

    private func feastLineText(_ line: FeastLine, showingFeastSet: Bool) -> AttributedString {
        var text = AttributedString(line.lead)
        var setName = AttributedString(line.setName)
        if !showingFeastSet {
            setName.link = Self.feastSetURL
            setName.foregroundColor = palette.textPrimary
            setName.underlineStyle = .single
        }
        text += setName
        text += AttributedString(line.tail)
        if showingFeastSet {
            var back = AttributedString(FeastLine.backToTodayTitle)
            back.link = Self.weekdaySetURL
            back.foregroundColor = palette.textPrimary
            back.underlineStyle = .single
            text += AttributedString(" ")
            text += back
        }
        return text
    }

    private func chooseFeastSet(_ feastSet: Bool) {
        HapticService.play(.light, enabled: settings.hapticsEnabled)
        withAnimation(Motion.animation(MotionTokens.selection, reduceMotion: reduceMotion)) {
            selectedSet = nil
            dayClock.prefersWeekdaySet = !feastSet
        }
    }

    /// The same system segmented control as the English/Latin/Both toggle (height, Liquid
    /// Glass, sliding thumb). UIKit segments are equal width, so the weekday dot is overlaid on
    /// its segment: bright while that set is showing, faint otherwise.
    private var setPicker: some View {
        GuideChoiceControl(
            title: "Mystery set",
            selection: mysterySetSelection,
            options: MysterySetKind.displayOrder,
            spokenLabel: { set in
                set == assignment.pickerDotSet ? "\(set.shortName), today" : set.shortName
            }
        ) { set in
            set.shortName
        }
        .overlay {
            // Weekday dot only fits the equal-width segmented control.
            if !dynamicTypeSize.isAccessibilitySize {
                HStack(spacing: 0) {
                    ForEach(MysterySetKind.displayOrder) { set in
                        VStack {
                            if set == assignment.pickerDotSet {
                                Circle()
                                    .fill(currentSet == set ? palette.ink : palette.faint)
                                    .frame(width: AppTheme.Space.xs, height: AppTheme.Space.xs)
                                    .padding(.top, AppTheme.Space.sm)
                            }
                            Spacer(minLength: 0)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                .allowsHitTesting(false)
                .accessibilityHidden(true)
            }
        }
        .accessibilityLabel("Mystery set")
        .accessibilityHint("Today's weekday set is the \(assignment.pickerDotSet.shortName) Mysteries")
    }

    private var mysterySetSelection: Binding<MysterySetKind> {
        Binding(
            get: { currentSet },
            set: { newValue in
                HapticService.play(.light, enabled: settings.hapticsEnabled)
                withAnimation(Motion.animation(MotionTokens.selection, reduceMotion: reduceMotion)) {
                    selectedSet = newValue
                }
            }
        )
    }

    private var homeMysteryTitle: String {
        "\(currentSet.shortName)\nMysteries"
    }


    private func mysteryRail(gutter: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            GuideSectionLabel(text: mysteryRailTitle, prominence: .strong)
                .padding(.bottom, AppTheme.sectionTitleGap)
            GeometryReader { geo in
                let cardWidth = (geo.size.width * AppTheme.Component.mysteryCardWidthFraction).rounded()
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(alignment: .top, spacing: AppTheme.Space.md) {
                        ForEach(mysteries) { mystery in
                            mysteryCard(mystery)
                                .frame(width: cardWidth)
                                .scrollTransition(.interactive, axis: .horizontal) { content, phase in
                                    content
                                        .opacity(reduceMotion || phase.isIdentity ? 1 : 0.86)
                                }
                        }
                    }
                    .scrollTargetLayout()
                    .padding(.horizontal, gutter)
                    .padding(.vertical, AppTheme.Space.xs)
                }
                .scrollTargetBehavior(.viewAligned)
                .scrollPosition(id: $mysteryScrollID)
                .frame(width: geo.size.width)
                // Let neighbouring cards extend into the iPad margins, as on iPhone.
                .scrollClipDisabled(guideLayout.readableWidth.isFinite)
            }
            .frame(height: mysteryRailHeight)
            .padding(.horizontal, -gutter)

        }
    }

    /// Art (85% width at `mysteryCardArtAspect`) plus room for caption, two title lines and the
    /// fruit row; accessibility sizes get more so nothing clips.
    private var mysteryRailHeight: CGFloat {
        let width = (min(viewport.width, guideLayout.readableWidth) * AppTheme.Component.mysteryCardWidthFraction).rounded()
        let text: CGFloat = dynamicTypeSize.isAccessibilitySize ? 380 : (dynamicTypeSize >= .xxLarge ? 160 : 104)
        return (width / AppTheme.Component.mysteryCardArtAspect).rounded() + text + AppTheme.Space.sm + AppTheme.Space.lg
    }

    private var mysteryPageDots: some View {
        // Today's dot fills in last on first load.
        GuidePageDots(current: currentMysteryIndex, count: mysteries.count, alignment: .center, activeColor: palette.ink, inactiveColor: palette.dim.opacity(0.45))
            .accessibilityLabel("Mystery card \(currentMysteryIndex + 1) of \(mysteries.count)")
    }

    private var currentMysteryIndex: Int {
        guard let mysteryScrollID,
              let index = mysteries.firstIndex(where: { $0.id == mysteryScrollID }) else {
            return 0
        }
        return index
    }

    private var mysteryRailTitle: String {
        isShowingTodayMysteries ? "Today's mysteries" : currentSet.name.primary(for: settings.language)
    }

    /// Today's set as offered by default (the feast's set, or the weekday set if chosen).
    private var todaysSet: MysterySetKind {
        assignment.defaultSet(prefersWeekday: dayClock.prefersWeekdaySet)
    }

    private var isShowingTodayMysteries: Bool {
        currentSet == todaysSet
    }

    private func mysteryCard(_ mystery: Mystery) -> some View {
        let shape = RoundedRectangle(cornerRadius: AppTheme.containerRadius, style: .continuous)
        return Button {
            HapticService.play(.light, enabled: settings.hapticsEnabled)
            openMysteryDetail(mystery)
        } label: {
            VStack(alignment: .leading, spacing: 0) {
                // Fade the artwork into the shared glass surface.
                Color.clear
                    .aspectRatio(AppTheme.Component.mysteryCardArtAspect, contentMode: .fit)
                    .frame(maxWidth: .infinity)
                    .overlay {
                        MysteryArtworkView(set: mystery.set, mysteryNumber: mystery.number, slug: mystery.artSlug, kind: .plate, bottomFade: false, cardFraming: true)
                    }
                    .mask(alignment: .bottom) {
                        VStack(spacing: AppTheme.Space.none) {
                            Rectangle()
                            LinearGradient(colors: [.black, .clear], startPoint: .top, endPoint: .bottom)
                                .frame(height: AppTheme.Space.xxl * 2)
                        }
                    }
                    .clipped()
                    .layoutPriority(1)

                VStack(alignment: .leading, spacing: AppTheme.Space.xs) {
                    Text(mysteryEyebrow(mystery))
                        .font(AppTheme.TypeRole.caption(weight: .medium))
                        .tracking(AppTheme.Component.eyebrowTracking)
                        .foregroundStyle(palette.faint)
                    WordSafeText(mystery.title.primary(for: settings.language), font: AppTheme.TypeRole.headingCardUIFont, color: palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(mystery.summary)
                        .font(AppTheme.TypeRole.rhythmCaption())
                        .foregroundStyle(palette.dim)
                        .fixedSize(horizontal: false, vertical: true)
                    HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                        Text("Fruit · \(mystery.fruit.primary(for: settings.language))")
                            .font(AppTheme.TypeRole.caption())
                            .fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.right")
                            .font(AppTheme.TypeRole.caption(weight: .medium))
                            .accessibilityHidden(true)
                    }
                    .foregroundStyle(palette.faint)
                    .opacity(0.8)
                    .padding(.top, AppTheme.Space.md)
                }
                .padding(.horizontal, AppTheme.Space.lg)
                // Move the caption down 16pt from its previous -8pt inset.
                .padding(.top, AppTheme.Space.sm)
                .padding(.bottom, AppTheme.Space.lg)
                .frame(maxWidth: .infinity, alignment: .topLeading)
                Spacer(minLength: 0)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .contentShape(shape)
            .guideArtCard()
        }
        .buttonStyle(.plain)
        .guidePressable()
        .accessibilityElement(children: .combine)
        .accessibilityLabel(mysteryAccessibilityLabel(mystery))
        .accessibilityHint("Read more about this mystery, its Scripture, and fruit")
    }

    private func mysteryAccessibilityLabel(_ mystery: Mystery) -> String {
        "\(OrdinalWord.english(mystery.number)) \(mystery.set.shortName) Mystery, \(mystery.title.primary(for: settings.language)), \(mystery.summary) Fruit: \(mystery.fruit.primary(for: settings.language).lowercased())"
    }

    /// "01 · JOYFUL MYSTERY"
    private func mysteryEyebrow(_ mystery: Mystery) -> String {
        "\(String(format: "%02d", mystery.number)) · \(mystery.set.shortName) mystery".uppercased()
    }

    /// Opens the mystery sheet on `mystery`; the sheet pages through the rest of its set.
    private func openMysteryDetail(_ mystery: Mystery) {
        mysteryDetailPageID = mystery.id
        selectedMysteryDetail = mystery
    }

    /// The opened mystery: one page per mystery of the tapped card's set, in order, starting on
    /// the tapped one. Swipe horizontally to move between them; the sheet's drag-to-close and
    /// detents are unchanged. VoiceOver reads only the visible page and the page indicator is
    /// adjustable (swipe up/down) to move between mysteries; three-finger scroll also pages.
    private func mysteryDetailPager(startingAt start: Mystery) -> some View {
        let pages = MysteryCatalog.mysteries(for: start.set)
        let current = pages.first { $0.id == mysteryDetailPageID } ?? start
        let index = pages.firstIndex { $0.id == current.id } ?? 0

        return ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(alignment: .top, spacing: 0) {
                ForEach(pages) { page in
                    mysteryDetailPage(page)
                        .containerRelativeFrame(.horizontal)
                        .id(page.id)
                        .accessibilityHidden(page.id != current.id)
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $mysteryDetailPageID)
        .scrollBounceBehavior(.basedOnSize, axes: .horizontal)
        .onAppear {
            if mysteryDetailPageID == nil { mysteryDetailPageID = start.id }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            VStack(spacing: AppTheme.Space.md) {
                GuidePageDots(current: index, count: pages.count, alignment: .center)
                    .accessibilityLabel("Mystery \(index + 1) of \(pages.count), \(current.title.primary(for: settings.language))")
                    .accessibilityHint("Swipe up or down to change mystery")
                    .accessibilityAddTraits(.updatesFrequently)
                    .accessibilityAdjustableAction { direction in
                        switch direction {
                        case .increment: showMysteryDetailPage(index + 1, in: pages)
                        case .decrement: showMysteryDetailPage(index - 1, in: pages)
                        @unknown default: break
                        }
                    }
                PillButton(title: "Pray this decade", filled: false) {
                    pendingMysteryPrayer = .fresh(current.set, intentionId: explicitLaunchIntentionId,
                                                 startingDecade: current.number)
                    selectedMysteryDetail = nil
                }
            }
            .guideScreenMargins()
            .padding(.top, AppTheme.Space.md)
            .padding(.bottom, AppTheme.Space.lg)
            .guideFooterBackdrop()
        }
        .background(palette.bg)
    }

    private func showMysteryDetailPage(_ target: Int, in pages: [Mystery]) {
        guard pages.indices.contains(target) else { return }
        if reduceMotion {
            mysteryDetailPageID = pages[target].id
        } else {
            withAnimation(.easeOut(duration: 0.25)) { mysteryDetailPageID = pages[target].id }
        }
    }

    private func mysteryDetailPage(_ mystery: Mystery) -> some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: AppTheme.Space.xl) {
                MysteryArtworkView(set: mystery.set, mysteryNumber: mystery.number, slug: mystery.artSlug, kind: .plate, bottomFade: false, cardFraming: true)
                    .aspectRatio(AppTheme.Component.mysteryCardArtAspect, contentMode: .fit)
                    .frame(maxWidth: .infinity)
                    .clipShape(RoundedRectangle(cornerRadius: AppTheme.containerRadius, style: .continuous))

                VStack(alignment: .leading, spacing: AppTheme.Space.sm) {
                    Text("\(OrdinalWord.english(mystery.number)) mystery · \(mystery.set.name.primary(for: settings.language))")
                        .font(AppTheme.TypeRole.caption)
                        .foregroundStyle(palette.dim)
                    Text(mystery.title.primary(for: settings.language))
                        .font(AppTheme.TypeRole.headingPrimary)
                        .foregroundStyle(palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }

                VStack(alignment: .leading, spacing: AppTheme.Space.sm) {
                    Text(MysteryScripture.display(for: mystery, translation: settings.rosaryConfig.translation, language: settings.language))
                        .font(AppTheme.TypeRole.body)
                        .lineSpacing(5)
                        .foregroundStyle(palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(mystery.scriptureReference)
                        .font(AppTheme.TypeRole.caption)
                        .foregroundStyle(palette.dim)
                }

                MysteryFruitLine(fruit: mystery.fruit.primary(for: settings.language), isMystery: true)
            }
            // Width first, then the equal gutters: every text block shares one column
            // that is exactly `gutter` from both sheet edges.
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .guideScreenMargins()
            .padding(.top, AppTheme.Space.xxl)
            .padding(.bottom, AppTheme.Space.xl)
        }
    }

    private func mysteryDetailSheetHeight(for mystery: Mystery) -> CGFloat {
        // One detent for the whole set, so swiping never resizes the sheet under the finger.
        // Art uses the same aspect as the home mystery card.
        let pages = MysteryCatalog.mysteries(for: mystery.set)
        let artHeight = (viewport.width - AppTheme.Space.lg - AppTheme.gutter(for: viewport.width) * 2) / AppTheme.Component.mysteryCardArtAspect
        let tallest = pages.map { page -> CGFloat in
            let title = page.title.primary(for: settings.language)
            let excerpt = MysteryScripture.display(for: page, translation: settings.rosaryConfig.translation, language: settings.language)
            let titleLines = title.count > 28 ? 2 : 1
            let excerptLines = CGFloat(max(3, Int(ceil(Double(excerpt.count) / 42.0))))
            return 240 + CGFloat(titleLines * 40) + excerptLines * 25 + AppTheme.Component.pillHeight
        }.max() ?? 460
        let estimated = tallest + artHeight + AppTheme.Space.xl + AppTheme.Space.lg
        return dynamicTypeSize.isAccessibilitySize ? 640 : min(max(estimated, 460), 760)
    }

    private var upcomingMarian: [DatedFeast] {
        Array(
            FeastCatalog.upcoming(from: today, limit: 40)
                .filter(\.feast.isMarian)
                .prefix(3)
        )
    }

    private var weekDays: [(Date, MysteryAssignment)] {
        MysteryCalendar.week(containing: today)
    }



    private var upcomingMarianSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            GuideSectionLabel(text: "Upcoming Marian feasts", prominence: .strong)
                .padding(.bottom, AppTheme.sectionTitleGap)
            VStack(spacing: 0) {
                ForEach(Array(upcomingMarian.enumerated()), id: \.element.id) { index, item in
                    let isOpen = openFeastID == item.id
                    Button {
                        do {
                            openFeastID = isOpen ? nil : item.id
                        }
                    } label: {
                        VStack(alignment: .leading, spacing: 0) {
                            HStack(alignment: .center, spacing: AppTheme.Space.lg) {
                                VStack(spacing: AppTheme.Space.xs) {
                                    Text(item.date.formatted(.dateTime.day()))
                                        .font(AppTheme.TypeRole.serifTitle)
                                        .foregroundStyle(palette.ink)
                                    Text(item.date.formatted(.dateTime.month(.abbreviated)))
                                        .font(AppTheme.TypeRole.caption(weight: .medium))
                                        .tracking(1.2)
                                        .textCase(.uppercase)
                                        .foregroundStyle(palette.faint)
                                        .fixedSize(horizontal: false, vertical: true)
                                }
                                .frame(minWidth: 44)

                                HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                                    WordSafeText(item.feast.shortTitle, font: AppTheme.TypeRole.serifBodyUIFont, color: palette.ink)
                                        .multilineTextAlignment(.leading)
                                        .lineLimit(dynamicTypeSize.isAccessibilitySize ? nil : 3)
                                        .fixedSize(horizontal: false, vertical: true)
                                    if Calendar.current.isDateInToday(item.date) {
                                        Text("Today")
                                            .font(AppTheme.TypeRole.caption(weight: .medium))
                                            .tracking(0.66)
                                            .textCase(.uppercase)
                                            .foregroundStyle(palette.todayPillText)
                                            .padding(.horizontal, AppTheme.Space.sm)
                                            .padding(.vertical, 3)
                                            .background(palette.todayPillFill, in: Capsule())
                                    }
                                }
                                Spacer(minLength: 8)
                                Image(systemName: "chevron.down")
                                    .guideSymbol(size: 12, weight: .semibold)
                                    .foregroundStyle(palette.faint)
                                    .rotationEffect(.degrees(isOpen ? 180 : 0))
                            }
                            .padding(.vertical, AppTheme.Space.md)

                            Text(item.feast.summary)
                                .font(AppTheme.TypeRole.serifBody)
                                .foregroundStyle(palette.dim)
                                .lineSpacing(5)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.bottom, AppTheme.Space.lg)
                                // Keep text mounted and reveal its height without fading.
                                .fixedSize(horizontal: false, vertical: true)
                                .frame(maxHeight: isOpen ? nil : 0, alignment: .top)
                                .clipped()
                                .accessibilityHidden(!isOpen)
                        }
                        .clipped()
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .guideAccordion(isExpanded: isOpen)
                    .accessibilityValue(isOpen ? "Expanded" : "Collapsed")
                    .accessibilityHint(isOpen ? "Hides the feast summary" : "Shows the feast summary")
                    if index < upcomingMarian.count - 1 {
                        Hairline()
                    }
                }
            }
            .padding(.horizontal, AppTheme.Space.lg)
            .guideCard(radius: AppTheme.containerRadius, fill: palette.surface)
        }
    }

    private var weekStrip: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(spacing: 0) {
                ForEach(Array(weekDays.enumerated()), id: \.element.0) { index, pair in
                    let day = pair.0
                    let dayAssignment = pair.1
                    Button {
                        selectedSet = dayAssignment.set
                    } label: {
                        HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.md) {
                            HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.xs) {
                                Text(day.formatted(.dateTime.weekday(.wide)))
                                    .font(AppTheme.TypeRole.serifBody)
                                    .foregroundStyle(palette.ink)
                                if Calendar.current.isDateInToday(day) {
                                    Text("Today")
                                        .font(AppTheme.TypeRole.caption(weight: .medium))
                                        .tracking(0.66)
                                        .textCase(.uppercase)
                                        .foregroundStyle(palette.todayPillText)
                                        .padding(.horizontal, AppTheme.Space.sm)
                                        .padding(.vertical, 3)
                                        .background(palette.todayPillFill, in: Capsule())
                                }
                                if dayAssignment.feast != nil {
                                    Image(systemName: "crown.fill")
                                        .guideSymbol(size: 12, weight: .semibold, relativeTo: .caption)
                                        .foregroundStyle(palette.feastIndicator)
                                        .accessibilityLabel(dayAssignment.feast?.feast.name.english ?? "Feast")
                                }
                            }
                            Spacer(minLength: 8)
                            Text(dayAssignment.set.shortName)
                                .font(AppTheme.TypeRole.themeSummary)
                                .foregroundStyle(Calendar.current.isDateInToday(day) ? palette.ink : palette.dim)
                            Group {
                                if session.prayed(on: day) {
                                    Image(systemName: "checkmark.circle.fill")
                                        .guideSymbol(size: 14, weight: .medium)
                                        .foregroundStyle(palette.dim)
                                        .accessibilityLabel("Prayed")
                                } else {
                                    Color.clear
                                        .frame(width: 16, height: 16)
                                        .accessibilityHidden(true)
                                }
                            }
                            .frame(width: 20, alignment: .trailing)
                        }
                        .padding(.vertical, 15)
                    }
                    .guidePressable()
                    if index < weekDays.count - 1 {
                        Hairline()
                    }
                }
            }
            .padding(.horizontal, AppTheme.Space.lg)
            .guideCard(radius: AppTheme.containerRadius, fill: palette.surface)
        }
    }
}

private struct PartialCardStroke: View {
    var edges: Edge.Set
    var radius: CGFloat
    var color: Color
    var lineWidth: CGFloat

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            Path { path in
                if edges.contains(.top) {
                    path.move(to: CGPoint(x: radius, y: lineWidth / 2))
                    path.addLine(to: CGPoint(x: size.width - radius, y: lineWidth / 2))
                }
                if edges.contains(.leading) {
                    path.move(to: CGPoint(x: lineWidth / 2, y: radius))
                    path.addLine(to: CGPoint(x: lineWidth / 2, y: size.height))
                }
                if edges.contains(.trailing) {
                    path.move(to: CGPoint(x: size.width - lineWidth / 2, y: radius))
                    path.addLine(to: CGPoint(x: size.width - lineWidth / 2, y: size.height))
                }
            }
            .stroke(color, lineWidth: lineWidth)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
