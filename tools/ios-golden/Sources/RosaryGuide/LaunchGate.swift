import Foundation
enum LaunchGate {
    /// Leaving an account (sign out or delete) shows onboarding again.
    static func returnsToOnboarding(previousUserID: String?, userID: String?) -> Bool {
        previousUserID != nil && userID == nil
    }

    /// A sign-in made on the onboarding screen keeps that screen up for its tick; the
    /// app opens when onboarding completes.
    static func showsApp(didCompleteOnboarding: Bool, isSignedIn: Bool, signedInThisLaunch: Bool = false) -> Bool {
        didCompleteOnboarding || (isSignedIn && !signedInThisLaunch)
    }
}
