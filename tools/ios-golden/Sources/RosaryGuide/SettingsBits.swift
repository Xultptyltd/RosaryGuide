import Foundation
enum TimeOfDay {
    static func date(fromMinutes minutes: Int) -> Date {
        var components = DateComponents()
        components.year = 2001
        components.month = 1
        components.day = 1
        components.hour = max(0, min(23, minutes / 60))
        components.minute = max(0, min(59, minutes % 60))
        return Calendar.current.date(from: components) ?? Date()
    }

    static func minutes(from date: Date) -> Int {
        let parts = Calendar.current.dateComponents([.hour, .minute], from: date)
        return (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
    }
}

/// Rosary settings: prayer text, scripture, optional prayers and intentions.
/// Changes also apply live to a Rosary in progress (see `RosarySequenceBuilder.remap`).
enum AccountDeletion {
    struct TimedOut: Error {}

    /// Runs `work`, throwing `TimedOut` if it has not finished in time.

    static func withTimeout(seconds: Double, _ work: @escaping () async throws -> Void) async throws {
        try await withThrowingTaskGroup(of: Void.self) { group in
            group.addTask {  try await work() }
            group.addTask {
                try await Task.sleep(for: .seconds(seconds))
                throw TimedOut()
            }
            try await group.next()
            group.cancelAll()
        }
    }
}

/// The native confirmation shown before signing out.
enum SignOutAlert {
    static let title = "Sign Out"
    static let message = "Are you sure you want to sign out?"
    static let cancel = "Cancel"
    static let confirm = "Sign out"
    /// Time for the alert to close before the app swaps to onboarding.
    static let settle: Double = 0.35
}
