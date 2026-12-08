import SwiftUI

/// Compact prayer-streak mark in the Home hero, top-left. A plain flame and
/// number — no capsule — opens a native sheet with both streaks, the weeks
/// run, days prayed this year, and this week's strip.
struct HomeStreakControl: View {
    @Environment(SessionStore.self) private var session
    @Environment(DayClock.self) private var dayClock
    @Environment(\.palette) private var palette

    @State private var showingDetail = false

    private var prayer: StreakStats {
        #if DEBUG
        if let sample = StreakStats.debugSample() { return sample.prayer }
        #endif
        return StreakStats.from(dayKeys: session.completedDayKeys, now: dayClock.today)
    }

    var body: some View {
        Button {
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
        .sheet(isPresented: $showingDetail) {
            StreaksDetailSheet()
                .guideHalfSheetPresentation()
        }
        #if DEBUG
        .task {
            if DebugHooks.has("-RGDebugOpenStreaks") {
                try? await Task.sleep(for: .milliseconds(400))
                showingDetail = true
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

/// YouVersion-style streak sheet: a centred habit headline, two outlined
/// current/best cards, the Rhythm weeks run, days prayed this year, and
/// a Mon–Sun week strip for the current week.
private struct StreaksDetailSheet: View {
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
            VStack(spacing: AppTheme.Space.xl) {
                Text("Streaks help you build a daily prayer habit.")
                    .font(AppTheme.TypeRole.display)
                    .foregroundStyle(palette.ink)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
                    .accessibilityAddTraits(.isHeader)

                cards

                VStack(spacing: AppTheme.Space.sm) {
                    Text(StreakStats.weeksInARowLabel(weeksRhythm.weekRun))
                    Text(StreakStats.daysPrayingThisYearLabel(daysThisYear))
                }
                .font(AppTheme.TypeRole.body)
                .foregroundStyle(palette.ink)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)

                weekStrip
            }
            .frame(maxWidth: .infinity)
            .guideSheetInsets()
            .guideReadableColumn()
        }
        .background(palette.bg)
        .guideLayoutScope()
    }

    @ViewBuilder
    private var cards: some View {
        let layout = cardsStack
            ? AnyLayout(VStackLayout(spacing: AppTheme.Space.md))
            : AnyLayout(HStackLayout(alignment: .top, spacing: AppTheme.Space.md))
        layout {
            streakCard(
                title: "Prayer streak",
                stats: prayer,
                icon: "flame.fill"
            )
            streakCard(
                title: "App streak",
                stats: appOpen,
                icon: "bolt.fill"
            )
        }
    }

    private func streakCard(title: String, stats: StreakStats, icon: String) -> some View {
        VStack(alignment: .leading, spacing: AppTheme.Space.sm) {
            Text(title)
                .font(AppTheme.TypeRole.supportingLabel)
                .foregroundStyle(palette.dim)
                .fixedSize(horizontal: false, vertical: true)

            HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.sm) {
                Text("\(stats.current)")
                    .font(AppTheme.TypeRole.display)
                    .foregroundStyle(palette.ink)
                    .monospacedDigit()
                    .minimumScaleFactor(0.6)
                    .lineLimit(1)
                Image(systemName: icon)
                    .guideSymbol(size: 22, weight: .semibold, relativeTo: .title2)
                    .foregroundStyle(palette.accentText)
                    .accessibilityHidden(true)
            }

            Text("Best: \(stats.best)")
                .font(AppTheme.TypeRole.caption)
                .foregroundStyle(palette.dim)
                .monospacedDigit()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .guideCardPadding()
        .guideCard(radius: AppTheme.nestedRadius, fill: Color.clear, stroke: true)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(stats.cardAccessibilityLabel(title: title))
    }

    private var weekStrip: some View {
        let labels = weeksRhythm.weekdayLabels
        let days = weeksRhythm.currentWeek
        let rosaryDays = rosaryWeek.currentWeek
        return HStack(spacing: 0) {
            ForEach(Array(days.indices), id: \.self) { index in
                let day = days[index]
                let prayedRosary = index < rosaryDays.count && rosaryDays[index].prayed
                let weekday = index < labels.count ? labels[index] : ""
                weekDayCell(label: weekday, day: day, prayedRosary: prayedRosary)
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("This week")
    }

    private func weekDayCell(label: String, day: PrayerRhythm.Day, prayedRosary: Bool) -> some View {
        let numberColor: Color = {
            if day.isToday { return palette.onAccent }
            if day.isFuture { return palette.faint }
            return palette.ink
        }()
        let weekdayColor = day.isFuture ? palette.faint : palette.dim
        // The marker sits below the date, on the sheet, so it stays Marian blue even on today.
        let dotColor = palette.accent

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
                            .fill(palette.accent)
                    }
                }

            Circle()
                .fill(dotColor)
                .frame(width: 5, height: 5)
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
