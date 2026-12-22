import SwiftUI

/// Compact prayer-streak mark in the Home hero, top-left. A plain flame and
/// number — no capsule — opens a native sheet with both streaks, the weeks
/// run, days prayed this year, and this week's strip.
struct HomeStreakControl: View {
    @Environment(SessionStore.self) private var session
    @Environment(DayClock.self) private var dayClock
    @Environment(ProfileHistoryNavigation.self) private var profileHistory
    @Environment(\.palette) private var palette
    @Environment(\.horizontalSizeClass) private var hostSizeClass

    @State private var showingDetail = false
    /// Set by "See all history"; the Profile History push waits until this sheet has closed.
    @State private var openHistoryAfterDismiss = false
    /// The opening stop fits the summary through View prayer history; drag up for stats.
    @State private var previewDetent: PresentationDetent = .medium
    @State private var detent: PresentationDetent = .medium

    private var prayer: StreakStats {
        #if DEBUG
        if let sample = StreakStats.debugSample() { return sample.prayer }
        #endif
        return StreakStats.from(dayKeys: session.completedDayKeys, now: dayClock.today)
    }

    var body: some View {
        Button {
            detent = previewDetent
            showingDetail = true
        } label: {
            HStack(spacing: 3) {
                Image(systemName: "flame.fill")
                    .guideSymbol(size: 15, weight: .semibold, relativeTo: .subheadline)
                if prayer.current > 0 {
                    Text("\(prayer.current)")
                        .font(AppTheme.sans(17, weight: .semibold, relativeTo: .body))
                        .monospacedDigit()
                }
            }
            .foregroundStyle(palette.accentText)
            .guideHitTarget()
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(headerAccessibilityLabel)
        .accessibilityHint("Shows your prayer and app streaks.")
        .accessibilityAddTraits(.isButton)
        .popover(isPresented: $showingDetail, attachmentAnchor: .rect(.bounds), arrowEdge: .top) {
            StreaksDetailSheet(onSeeAllHistory: {
                openHistoryAfterDismiss = true
                showingDetail = false
            }, onPreviewHeightChange: { height in
                guard !AppTheme.Layout.usesUtilityPopover(sizeClass: hostSizeClass, isPad: AppTheme.Layout.isPadIdiom), height > 0 else { return }
                let next = PresentationDetent.height(height)
                guard next != previewDetent else { return }
                let followsPreview = detent != .large
                previewDetent = next
                if followsPreview { detent = next }
            })
            .modifier(StreaksPresentation(
                detent: $detent,
                previewDetent: previewDetent,
                usesPopover: AppTheme.Layout.usesUtilityPopover(sizeClass: hostSizeClass, isPad: AppTheme.Layout.isPadIdiom)
            ))
            .presentationCompactAdaptation(.sheet)
            .onDisappear {
                guard openHistoryAfterDismiss else { return }
                openHistoryAfterDismiss = false
                profileHistory.requestProfileHistory()
            }
        }
        #if DEBUG
        .task {
            if DebugHooks.has("-RGDebugOpenStreaks") {
                try? await Task.sleep(for: .milliseconds(400))
                showingDetail = true
                // `-RGDebugStreaksSeeHistory`: taps "View prayer history" for the History screenshot.
                if DebugHooks.has("-RGDebugStreaksSeeHistory") {
                    try? await Task.sleep(for: .seconds(2))
                    openHistoryAfterDismiss = true
                    showingDetail = false
                }
            }
        }
        #endif
    }

    private var headerAccessibilityLabel: String {
        if let label = prayer.compactCurrentLabel {
            return "Prayer streak, \(label)"
        }
        return "Prayer streak, none yet"
    }
}

/// Streak sheet, laid out like the reference: a centred "Prayer streaks" title,
/// two current/best cards, the Mon–Sun week strip, a "View prayer history" link,
/// a divider, and the weeks-in-a-row and days-prayed-this-year counts, with a
/// pinned Done button at the bottom.
private struct StreaksDetailSheet: View {
    var onSeeAllHistory: () -> Void = {}
    var onPreviewHeightChange: (CGFloat) -> Void = { _ in }

    @Environment(\.dismiss) private var dismiss
    @Environment(SessionStore.self) private var session
    @Environment(AppOpenStreakStore.self) private var appOpenStreaks
    @Environment(DayClock.self) private var dayClock
    @Environment(\.palette) private var palette
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var prayer: StreakStats {
        #if DEBUG
        if let sample = StreakStats.debugSample() { return sample.prayer }
        #endif
        return StreakStats.from(dayKeys: session.completedDayKeys, now: dayClock.today)
    }

    private var appOpen: StreakStats {
        #if DEBUG
        if let sample = StreakStats.debugSample() { return sample.appOpen }
        #endif
        return appOpenStreaks.stats(now: dayClock.today)
    }

    /// Same day set as the Profile Rhythm card, so "weeks in a row" agrees with it.
    private var rhythmPrayerDays: Set<TimeInterval> {
        session.completedDayStarts.union(session.completedDecades.map {
            Calendar.current.startOfDay(for: $0.completedAt).timeIntervalSince1970
        })
    }

    private var weeksRhythm: PrayerRhythm {
        PrayerRhythm(prayedDayStarts: rhythmPrayerDays, now: dayClock.today)
    }

    private var daysThisYear: Int {
        StreakStats.completedDaysThisYear(dayKeys: session.completedDayKeys, now: dayClock.today)
    }

    private var cardsStack: Bool {
        dynamicTypeSize.isAccessibilitySize
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 0) {
                VStack(alignment: .leading, spacing: AppTheme.Space.xl) {
                    Text("Prayer streaks")
                        .font(AppTheme.TypeRole.headline(weight: .medium))
                        .foregroundStyle(palette.ink)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                        .accessibilityAddTraits(.isHeader)

                    cards

                    // Heading style matches Home's "This week"; the row is the Profile "Your prayer"
                    // week row, reused so both places mark days the same way.
                    VStack(alignment: .leading, spacing: AppTheme.Space.md) {
                        GuideSectionLabel(text: "This week", prominence: .strong)
                            .accessibilityAddTraits(.isHeader)
                        PrayerRhythmWeekStrip(rhythm: weeksRhythm)
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("This week. " + zip(weeksRhythm.weekdayLabels, weeksRhythm.currentWeek).map { label, day in
                        "\(label): \(day.prayed ? "prayed" : day.isToday ? "today" : day.isFuture ? "upcoming" : "no prayer recorded")"
                    }.joined(separator: ". "))

                    GuideTextButton(title: "View prayer history", alignment: .leading, action: onSeeAllHistory)
                        .accessibilityHint("Opens History in Profile.")
                }
                .guideSheetInsets()
                .background {
                    GeometryReader { proxy in
                        Color.clear.preference(key: StreaksPreviewHeightKey.self, value: proxy.size.height)
                    }
                }

                VStack(alignment: .leading, spacing: AppTheme.Space.lg) {
                    GuideSectionDivider()
                        .guideScreenMargins(multiplier: -1)
                    stats
                }
                .guideScreenMargins()
                .padding(.bottom, AppTheme.Space.lg)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .guideReadableColumn()
            .guideSheetHeightMeasurement()
        }
        .scrollBounceBehavior(.basedOnSize)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            streaksFooter
        }
        .onPreferenceChange(StreaksPreviewHeightKey.self, perform: onPreviewHeightChange)
        .background(palette.bg)
        .guideLayoutScope()
    }

    /// Pinned to the bottom of the sheet, the same way "Reset to default" is pinned on
    /// Customise rosary: the content scrolls behind this bar.
    private var streaksFooter: some View {
        PillButton(title: "Done") { dismiss() }
            .accessibilityLabel("Done")
            .accessibilityHint("Closes the streaks sheet.")
            .guideScreenMargins()
            .padding(.top, AppTheme.Space.md)
            .padding(.bottom, AppTheme.Space.md)
            .guideReadableColumn()
            .guideSheetHeightMeasurement()
            .background {
                GeometryReader { proxy in
                    Color.clear.preference(key: StreaksPreviewHeightKey.self, value: proxy.size.height)
                }
            }
            .background {
                palette.bg
                    .ignoresSafeArea(edges: .bottom)
            }
            .guideFooterBackdrop()
    }

    private var stats: some View {
        VStack(alignment: .leading, spacing: AppTheme.Space.lg) {
            VStack(alignment: .leading, spacing: AppTheme.Space.xs) {
                HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                    Text("\(weeksRhythm.weekRun)")
                        .font(AppTheme.TypeRole.display)
                        .foregroundStyle(palette.ink)
                        .monospacedDigit()
                    Text(StreakStats.weeksInARowPhrase(weeksRhythm.weekRun))
                        .guideFont(.body)
                        .foregroundStyle(palette.ink)
                }
                Text("Prayed at least once each week")
                    .guideFont(.caption)
                    .foregroundStyle(palette.dim)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(StreakStats.weeksInARowLabel(weeksRhythm.weekRun)). Prayed at least once each week")

            Hairline()
                .accessibilityHidden(true)

            HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                Text("\(daysThisYear)")
                    .font(AppTheme.TypeRole.display)
                    .foregroundStyle(palette.ink)
                    .monospacedDigit()
                Text(StreakStats.daysPrayedThisYearPhrase(daysThisYear))
                    .guideFont(.body)
                    .foregroundStyle(palette.ink)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(daysThisYear) \(StreakStats.daysPrayedThisYearPhrase(daysThisYear))")
        }
    }

    @ViewBuilder
    private var cards: some View {
        let layout = cardsStack
            ? AnyLayout(VStackLayout(spacing: AppTheme.Space.lg))
            : AnyLayout(HStackLayout(alignment: .top, spacing: AppTheme.Space.md))
        layout {
            streakCard(
                title: "Rosary prayed",
                stats: prayer,
                icon: "flame.fill",
                tinted: true
            )
            streakCard(
                title: "App opened",
                stats: appOpen,
                icon: "bolt.fill",
                tinted: false
            )
        }
    }

    private func streakCard(title: String, stats: StreakStats, icon: String, tinted: Bool) -> some View {
        VStack(alignment: .leading, spacing: AppTheme.Space.sm) {
            Image(systemName: icon)
                .guideSymbol(size: 22, weight: .semibold, relativeTo: .title2)
                .foregroundStyle(palette.accentText)
                .accessibilityHidden(true)

            Text(title)
                .guideFont(.supportingLabel)
                .foregroundStyle(palette.dim)
                .fixedSize(horizontal: false, vertical: true)

            Text(StreakStats.dayCount(stats.current))
                .font(AppTheme.TypeRole.display)
                .foregroundStyle(palette.ink)
                .monospacedDigit()
                .minimumScaleFactor(0.6)
                .lineLimit(1)

            Text(StreakStats.bestDaysLabel(stats.best))
                .guideFont(.caption)
                .foregroundStyle(palette.dim)
                .monospacedDigit()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(AppTheme.Space.lg)
        .guideCard(
            radius: AppTheme.containerRadius,
            fill: tinted ? palette.stepNumberFill : nil,
            stroke: true
        )
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(title), \(StreakStats.dayCount(stats.current)), \(StreakStats.bestDaysLabel(stats.best))")
    }
}

/// Utility sheets use the shared content-sizing policy; iPhone keeps its detents.
private struct StreaksPresentation: ViewModifier {
    @Binding var detent: PresentationDetent
    var previewDetent: PresentationDetent
    var usesPopover: Bool

    @ViewBuilder
    func body(content: Content) -> some View {
        if usesPopover {
            content.guideContentSizedSheet()
        } else {
            content
                .presentationDetents([previewDetent, .large], selection: $detent)
                .presentationContentInteraction(.resizes)
                .presentationDragIndicator(.visible)
                .presentationCornerRadius(AppTheme.containerRadius)
        }
    }
}

/// Natural summary plus pinned footer; independent of the sheet's current viewport.
private struct StreaksPreviewHeightKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value += nextValue() }
}
