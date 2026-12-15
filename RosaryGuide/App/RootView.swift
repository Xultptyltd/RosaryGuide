import SwiftUI
import Observation

enum PrayLaunch: Identifiable, Hashable {
    case fresh(MysterySetKind, intentionId: UUID? = nil, startingDecade: Int? = nil)
    case resume(PrayerSession)

    var id: String {
        switch self {
        case .fresh(let set, let intentionId, let decade):
            let suffix = intentionId?.uuidString ?? "none"
            return "fresh-\(set.rawValue)-\(suffix)-\(decade ?? 0)"
        case .resume:
            return "resume"
        }
    }

    func startIndex(in steps: [RosaryStep]) -> Int {
        guard case .fresh(_, _, let decade) = self, let decade else { return 0 }
        return steps.firstIndex { $0.decadeNumber == decade && $0.kind == .mysteryAnnouncement } ?? 0
    }

    var mysterySet: MysterySetKind {
        switch self {
        case .fresh(let set, _, _): set
        case .resume(let session): session.mysterySet
        }
    }

    var intentionId: UUID? {
        switch self {
        case .fresh(_, let intentionId, _): intentionId
        case .resume(let session): session.intentionId
        }
    }
}


enum AppTab: String, CaseIterable, Identifiable, Hashable {
    case today, pray, calendar, intentions

    var id: String { rawValue }

    var title: String {
        switch self {
        case .today: "Today"
        case .pray: "Learn"
        case .calendar: "Feasts"
        case .intentions: "Profile"
        }
    }

    var iconAsset: String {
        switch self {
        case .today: "TabTodayOutline"
        case .pray: "TabLearnOutline"
        case .calendar: "TabFeastsOutline"
        case .intentions: "TabProfileOutline"
        }
    }

    var selectedIconAsset: String {
        switch self {
        case .today: "TabTodayFilled"
        case .pray: "TabLearnFilled"
        case .calendar: "TabFeastsFilled"
        case .intentions: "TabProfileFilled"
        }
    }
}

struct RootView: View {
    /// False while the splash or the sign-in cover is up, so the tour waits for the tabs.
    var allowsTour = true
    @State private var guideTour = GuideTourStore.shared
    @Environment(SettingsStore.self) private var settings
    @Environment(SessionStore.self) private var session
    @Environment(OfferStore.self) private var offer
    @Environment(AuthStore.self) private var auth
    @Environment(\.palette) private var palette
    @Environment(NotificationDeepLink.self) private var deepLink
    @Environment(ProfileHistoryNavigation.self) private var profileHistory
    @State private var prayLaunch: PrayLaunch?
    @State private var completedFromHome = false
    @State private var homeScrollReset = 0
    @State private var tab: AppTab = DebugHooks.once("-RGDebugProfileTab") ? .intentions : (DebugHooks.once("-RGDebugPrayTab") ? .pray : (DebugHooks.once("-RGDebugFeastsTab") ? .calendar : .today))

    var body: some View {
        rootTabs
            .allowsHitTesting(!guideTour.isActive)
            .accessibilityHidden(guideTour.isActive)
            .overlayPreferenceValue(GuideTourTargets.self) { targets in
                if allowsTour, let step = guideTour.step {
                    GeometryReader { proxy in
                        GuideTourOverlay(
                            step: step, target: targets[step].map { proxy[$0] },
                            size: proxy.size, safeInsets: proxy.safeAreaInsets,
                            onBack: guideTour.back, onNext: guideTour.next, onFinish: guideTour.finish
                        )
                        .id(step)
                    }
                    .ignoresSafeArea()
                }
            }
            .task(id: allowsTour) {
                guard allowsTour, prayLaunch == nil else { return }
                // DEBUG -RGDebugTour (with -RGDebugTourStep n): opens the tour on step n for screenshots.
                if DebugHooks.has("-RGDebugTour") {
                    let index = UserDefaults.standard.integer(forKey: "RGDebugTourStep")
                    guideTour.start(at: GuideTourStep(rawValue: index) ?? .today)
                } else {
                    // The explicit -onboarding.completed launch argument (UI tests, screenshots) skips it.
                    guideTour.startIfNeeded(explicitSkip: DebugHooks.has("-onboarding.completed"))
                }
            }
            .onChange(of: guideTour.step) { _, step in
                tab = step?.tab ?? .today
                if step == nil { homeScrollReset += 1 }
            }
            .onChange(of: deepLink.pending, initial: true) { _, pending in
                if case .feast = pending { tab = .calendar }
            }
            .onChange(of: profileHistory.requestID) { _, requestID in
                if requestID > 0 { tab = .intentions }
            }
            // The cover is modal, but the audit still walks the tab tree
            // behind it and flags leftover decorative nodes. Hide that tree
            // from accessibility while a Rosary is open.
            .accessibilityHidden(prayLaunch != nil)
            .task {
                // Screenshot hook (DebugHooks is DEBUG-only): opens the Rosary's settings sheet.
                guard DebugHooks.has("-RGDebugRosaryFlowSettings") || DebugHooks.has("-RGDebugRosaryFlow") else { return }
                try? await Task.sleep(for: .seconds(3))
                prayLaunch = .fresh(.joyful)
            }
            .fullScreenCover(item: $prayLaunch, onDismiss: {
                guard completedFromHome else { return }
                completedFromHome = false
                homeScrollReset += 1
            }) { launch in
                ThemedRoot {
                    PrayView(launch: launch, onCompleted: {
                        completedFromHome = tab == .today
                    })
                }
                .environment(settings)
                .environment(session)
                .environment(offer)
                .environment(auth)
                .preferredColorScheme(settings.appearance.colorScheme)
                // VoiceOver stays inside the prayer flow, not on Home behind it.
                .accessibilityAddTraits(.isModal)
            }
    }

    @ViewBuilder
    private var rootTabs: some View {
        let tabs = TabView(selection: $tab) {
            HomeView(prayLaunch: $prayLaunch, completionScrollReset: homeScrollReset, onViewAllFeasts: { tab = .calendar })
                .tabItem { tabLabel(.today) }
                .tag(AppTab.today)

            PrayHubView(prayLaunch: $prayLaunch)
                .tabItem { tabLabel(.pray) }
                .tag(AppTab.pray)

            FeastsView(prayLaunch: $prayLaunch)
                .tabItem { tabLabel(.calendar) }
                .tag(AppTab.calendar)

            OfferView(prayLaunch: $prayLaunch)
                .tabItem { tabLabel(.intentions) }
                .tag(AppTab.intentions)
        }

        if #available(iOS 18.0, *) {
            tabs.tabViewStyle(.sidebarAdaptable)
        } else {
            tabs
        }
    }

    @ViewBuilder
    private func tabLabel(_ item: AppTab) -> some View {
        Label {
            Text(item.title)
        } icon: {
            Image(tab == item ? item.selectedIconAsset : item.iconAsset)
                .renderingMode(.template)
        }
        .accessibilityLabel(item.title)
    }
}

#Preview {
    ThemedRoot {
        RootView()
    }
    .environment(SettingsStore())
    .environment(SessionStore())
    .environment(OfferStore())
    .environment(AuthStore())
    .environment(DayClock())
    .environment(NotificationDeepLink.shared)
    .environment(ProfileHistoryNavigation.shared)
}

/// Cross-tab request: the Home streaks sheet asks Profile to open its History tab.
/// `requestID` only increases, so Root can switch tabs and Profile can push History
/// without either side clearing a flag the other still needs.
@MainActor
@Observable
final class ProfileHistoryNavigation {
    static let shared = ProfileHistoryNavigation()

    private(set) var requestID = 0

    func requestProfileHistory() {
        requestID += 1
    }
}

/// Launch-argument hooks for reproducing transitions in the simulator. Always false in release.
enum DebugHooks {
    static func has(_ flag: String) -> Bool {
        #if DEBUG
        ProcessInfo.processInfo.arguments.contains(flag)
        #else
        false
        #endif
    }

    #if DEBUG
    nonisolated(unsafe) private static var used: Set<String> = []
    #endif
    /// True only the first time it's asked, so a rebuilt view starts from its real default.
    static func once(_ flag: String) -> Bool {
        #if DEBUG
        guard has(flag), !used.contains(flag) else { return false }
        used.insert(flag)
        return true
        #else
        false
        #endif
    }
}

