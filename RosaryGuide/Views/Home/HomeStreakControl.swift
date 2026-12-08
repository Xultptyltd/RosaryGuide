import SwiftUI

/// Compact prayer-streak mark in the Home hero, top-left. A plain flame and
/// number — no capsule — opens a native sheet with both streaks, the weeks
/// run, days prayed this year, and this week's strip.
struct HomeStreakControl: View {
    @Environment(SessionStore.self) private var session
    @Environment(DayClock.self) private var dayClock
    @Environment(ProfileHistoryNavigation.self) private var profileHistory
    @Environment(\.palette) private var palette

    @State private var showingDetail = false
    /// Set by "See all history"; the Profile History push waits until this sheet has closed.
    @State private var openHistoryAfterDismiss = false
    /// Opens at large so the cards, stats, week strip and history button all fit with room.
    /// Medium stays available as a drag stop, where the content scrolls.
    @State private var detent: PresentationDetent = .large

    private var prayer: StreakStats {
        #if DEBUG
        if let sample = StreakStats.debugSample() { return sample.prayer }
        #endif
        return StreakStats.from(dayKeys: session.completedDayKeys, now: dayClock.today)
    }

    var body: some View {
        Button {
            detent = .large
            showingDetail = true
        } label: {
            HStack(spacing: 3) {
                Image(systemName: "flame.fill")
                    .guideSymbol(size: 15, weight: .semibold, relativeTo: .subheadline)
                Text("\(prayer.current)")
                    .font(AppTheme.sans(17, weight: .semibold, relativeTo: .body))
                    .monospacedDigit()
            }
            .foregroundStyle(palette.accentText)
            .guideHitTarget()
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(headerAccessibilityLabel)
        .accessibilityHint("Shows your prayer and app streaks.")
        .accessibilityAddTraits(.isButton)
        .sheet(isPresented: $showingDetail, onDismiss: {
            guard openHistoryAfterDismiss else { return }
            openHistoryAfterDismiss = false
            profileHistory.requestProfileHistory()
        }) {
            StreaksDetailSheet {
                openHistoryAfterDismiss = true
                showingDetail = false
            }
            .presentationDetents([.medium, .large], selection: $detent)
            .presentationDragIndicator(.visible)
            .presentationCornerRadius(AppTheme.containerRadius)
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

/// Streak sheet, laid out like the "Prayer rhythm" reference: a centred title,
/// two current/best cards, the Mon–Sun week strip, a "View prayer history" link,
/// a divider, and the weeks-in-a-row and days-prayed-this-year counts, with a
/// pinned Done button at the bottom.
private struct StreaksDetailSheet: View {
    var onSeeAllHistory: () -> Void = {}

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

    /// Completed-Rosary days only, for the week-strip markers.
    private var rosaryWeek: PrayerRhythm {
        PrayerRhythm(prayedDayStarts: session.completedDayStarts, now: dayClock.today)
    }

    private var daysThisYear: Int {
        StreakStats.completedDaysThisYear(dayKeys: session.completedDayKeys, now: dayClock.today)
    }

    private var cardsStack: Bool {
        dynamicTypeSize.isAccessibilitySize
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: AppTheme.Space.xl) {
                Text("Prayer rhythm")
                    .font(AppTheme.TypeRole.headline(weight: .medium))
                    .foregroundStyle(palette.ink)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                    .accessibilityAddTraits(.isHeader)

                cards

                VStack(alignment: .leading, spacing: AppTheme.Space.md) {
                    Text("This week")
                        .font(AppTheme.TypeRole.headline(weight: .medium))
                        .foregroundStyle(palette.ink)
                        .accessibilityAddTraits(.isHeader)
                    weekStrip
                }

                Button(action: onSeeAllHistory) {
                    Text("View prayer history")
                        .font(AppTheme.TypeRole.body(weight: .medium))
                        .foregroundStyle(palette.accentText)
                        .frame(minHeight: AppTheme.Accessibility.minHitTarget, alignment: .leading)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("View prayer history")
                .accessibilityHint("Opens History in Profile.")

                Hairline()

                stats
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .guideSheetInsets()
            .guideReadableColumn()
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            streaksFooter
        }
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
                        .font(AppTheme.TypeRole.body)
                        .foregroundStyle(palette.ink)
                }
                Text("Prayed at least once each week")
                    .font(AppTheme.TypeRole.caption)
                    .foregroundStyle(palette.dim)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(StreakStats.weeksInARowLabel(weeksRhythm.weekRun)). Prayed at least once each week")

            HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                Text("\(daysThisYear)")
                    .font(AppTheme.TypeRole.display)
                    .foregroundStyle(palette.ink)
                    .monospacedDigit()
                Text(StreakStats.daysPrayedThisYearPhrase(daysThisYear))
                    .font(AppTheme.TypeRole.body)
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
                .font(AppTheme.TypeRole.supportingLabel)
                .foregroundStyle(palette.dim)
                .fixedSize(horizontal: false, vertical: true)

            Text(StreakStats.dayCount(stats.current))
                .font(AppTheme.TypeRole.display)
                .foregroundStyle(palette.ink)
                .monospacedDigit()
                .minimumScaleFactor(0.6)
                .lineLimit(1)

            Text(StreakStats.bestDaysLabel(stats.best))
                .font(AppTheme.TypeRole.caption)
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

    private var weekStrip: some View {
        let labels = weeksRhythm.weekdayLabels
        let days = weeksRhythm.currentWeek
        let rosaryDays = rosaryWeek.currentWeek
        return HStack(spacing: 0) {
            ForEach(Array(days.indices), id: \.self) { index in
                let day = days[index]
                let prayedRosary = index < rosaryDays.count && rosaryDays[index].prayed
                let full = index < labels.count ? labels[index] : ""
                // Accessibility sizes: one letter per day, as on the Rhythm card, so labels don't collide.
                let weekday = dynamicTypeSize.isAccessibilitySize ? String(full.prefix(1)) : full
                weekDayCell(label: weekday, day: day, prayedRosary: prayedRosary)
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("This week")
    }

    private func weekDayCell(label: String, day: PrayerRhythm.Day, prayedRosary: Bool) -> some View {
        let numberColor: Color = day.isFuture ? palette.faint : palette.ink
        let weekdayColor = day.isFuture ? palette.faint : palette.dim

        return VStack(spacing: AppTheme.Space.xs) {
            Text(label)
                .font(AppTheme.TypeRole.calendarCaption)
                .foregroundStyle(weekdayColor)
                .lineLimit(1)
                .minimumScaleFactor(0.7)

            Text("\(day.number)")
                .font(AppTheme.TypeRole.calendarDay(weight: day.isToday ? .medium : .regular))
                .foregroundStyle(numberColor)
                .monospacedDigit()
                .frame(minWidth: 32, minHeight: 32)
                .background {
                    if day.isToday {
                        Circle()
                            .strokeBorder(palette.accent, lineWidth: AppTheme.Component.panelStrokeWidth)
                    }
                }

            Image(systemName: "checkmark")
                .guideSymbol(size: 11, weight: .semibold, relativeTo: .caption)
                .foregroundStyle(palette.accentText)
                .opacity(prayedRosary ? 1 : 0)
                .accessibilityHidden(true)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(weekDayAccessibilityLabel(label: label, day: day, prayedRosary: prayedRosary))
    }

    private func weekDayAccessibilityLabel(label: String, day: PrayerRhythm.Day, prayedRosary: Bool) -> String {
        var parts: [String] = []
        if !label.isEmpty { parts.append(label) }
        parts.append("\(day.number)")
        if day.isToday { parts.append("today") }
        if prayedRosary { parts.append("prayed") }
        return parts.joined(separator: ", ")
    }
}
