import Foundation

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

