import Foundation
enum AppStoreLinks {
    /// The numeric App Store Connect Apple ID (App Information > Apple ID).
    /// If this is ever emptied, every App Store link hides itself.
    static let appID = "6814299309"

    static var productPage: URL? {
        appID.isEmpty ? nil : URL(string: "https://apps.apple.com/app/id\(appID)")
    }

    /// Opens the App Store's "Write a Review" sheet directly.
    static var writeReview: URL? {
        appID.isEmpty ? nil : URL(string: "https://apps.apple.com/app/id\(appID)?action=write-review")
    }
}

/// When the system review prompt may be asked for: from the 3rd finished Rosary on,
/// at most once per app version.
struct ReviewPromptGate {
    static let minimumCompletedRosaries = 3
    static let lastPromptedVersionKey = "review.lastPromptedVersion"

    var defaults: UserDefaults = .standard
    var currentVersion: String = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""

    func shouldPrompt(completedRosaries: Int) -> Bool {
        guard !currentVersion.isEmpty, completedRosaries >= Self.minimumCompletedRosaries else { return false }
        return defaults.string(forKey: Self.lastPromptedVersionKey) != currentVersion
    }

    func markPrompted() {
        defaults.set(currentVersion, forKey: Self.lastPromptedVersionKey)
    }
}

