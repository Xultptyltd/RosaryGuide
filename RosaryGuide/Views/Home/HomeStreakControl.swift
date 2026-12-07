import SwiftUI

/// Compact prayer-streak control for the Home hero, opposite the appearance chip.
/// A quiet empty state shows only the flame; a current run adds "N days".
/// Tapping opens a small popover (or a sheet at accessibility sizes) with
/// current and best for both the prayer streak and the app-open streak.
struct HomeStreakControl: View {
    @Environment(SessionStore.self) private var session
    @Environment(AppOpenStreakStore.self) private var appOpenStreaks
    @Environment(DayClock.self) private var dayClock
    @Environment(\.palette) private var palette
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    @State private var showDetail = false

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

    var body: some View {
        Button {
            showDetail = true
        } label: {
            HStack(spacing: AppTheme.Space.sm) {
                Image(systemName: "flame.fill")
                    .guideSymbol(size: 17, weight: .semibold)
                    .foregroundStyle(palette.accentText)
                    .opacity(prayer.current > 0 ? 1 : 0.55)
                    .accessibilityHidden(true)
                if let label = prayer.compactCurrentLabel {
                    Text(label)
                        .font(AppTheme.TypeRole.label(weight: .medium))
                        .foregroundStyle(palette.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(dynamicTypeSize.isAccessibilitySize ? 1 : 0.85)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, prayer.compactCurrentLabel == nil ? 0 : 14)
            .frame(minWidth: AppTheme.Accessibility.minHitTarget, minHeight: AppTheme.Accessibility.minHitTarget)
            .background {
                Capsule()
                    .fill(.clear)
                    .guideFloatingGlass(in: Capsule(), palette: palette)
            }
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .guidePressable()
        .accessibilityLabel(accessibilityLabel)
        .accessibilityHint("Shows prayer and app-open streaks.")
        .accessibilityAddTraits(.isButton)
        .popover(isPresented: $showDetail, attachmentAnchor: .rect(.bounds), arrowEdge: .bottom) {
            StreaksDetailPopover(prayer: prayer, appOpen: appOpen)
                .presentationCompactAdaptation(dynamicTypeSize.isAccessibilitySize ? .sheet : .popover)
        }
        #if DEBUG
        .task {
            guard DebugHooks.has("-RGDebugOpenStreaks") else { return }
            try? await Task.sleep(for: .seconds(0.4))
            showDetail = true
        }
        #endif
    }

    private var accessibilityLabel: String {
        if let label = prayer.compactCurrentLabel {
            return "Prayer streak, \(label)"
        }
        return "Prayer streak, none yet"
    }
}

/// Current and best runs for both streaks. Wording matches the former History card.
struct StreaksDetailPopover: View {
    @Environment(\.palette) private var palette
    var prayer: StreakStats
    var appOpen: StreakStats

    var body: some View {
        VStack(alignment: .leading, spacing: AppTheme.Space.md) {
            streakLine(title: "Days with a Rosary", stats: prayer)
            Hairline()
            streakLine(title: "Days the app was opened", stats: appOpen)
        }
        .padding(AppTheme.Space.lg)
        .frame(minWidth: 260, alignment: .leading)
        .accessibilityElement(children: .contain)
    }

    private func streakLine(title: String, stats: StreakStats) -> some View {
        VStack(alignment: .leading, spacing: AppTheme.Space.xs) {
            Text(title)
                .font(AppTheme.TypeRole.caption)
                .foregroundStyle(palette.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
            Text(stats.detailValueText)
                .font(AppTheme.TypeRole.body(weight: .regular))
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
        .accessibilityLabel(stats.detailAccessibilityLabel(title: title))
    }
}
