import AuthenticationServices
import CryptoKit
import DeviceCheck
import Foundation
import FirebaseAppCheck
import FirebaseAuth
import FirebaseCore
import GoogleSignIn
import Observation
import Security
import UIKit

@MainActor
@Observable
final class AuthStore: NSObject {
    enum Provider: String {
        case apple = "Apple"
        case google = "Google"
        case anonymous = "Not signed in"
    }

    private(set) var userID: String?
    private(set) var provider: Provider = .anonymous
    /// Name from the sign-in provider, when it shared one.
    private(set) var displayName: String?
    private(set) var isWorking = false
    private(set) var activeSignInProvider: Provider?
    var errorMessage: String?
    /// Sign-ins (or new accounts) completed by tapping a button this launch. A session
    /// restored at launch does not count. The app lands on Home after each one.
    private(set) var interactiveSignIns = 0

    var isSigningInWithApple: Bool { activeSignInProvider == .apple }
    var isSigningInWithGoogle: Bool { activeSignInProvider == .google }

    private var authHandle: AuthStateDidChangeListenerHandle?
    private var currentNonce: String?
    /// One-time Apple authorization code from the most recent re-authentication.
    /// Used only to revoke Sign in with Apple tokens during account deletion; never stored.
    private var pendingAppleAuthorizationCode: String?
    private var appleAuthPurpose: AppleAuthPurpose?
    private weak var presentationWindow: UIWindow?

    var isSignedIn: Bool { userID != nil }

    private enum AppleAuthPurpose {
        case signIn
        case reauthenticate(@MainActor @Sendable (Bool) -> Void)
    }

    override init() {
        super.init()
        configureFirebaseIfNeeded()
        apply(user: FirebaseApp.app() == nil ? nil : Auth.auth().currentUser)
        observeAuthState()
    }

    func signInWithApple() {
        guard FirebaseApp.app() != nil else {
            errorMessage = "Accounts are not set up in this build yet"
            return
        }

        let nonce = Self.randomNonceString()
        currentNonce = nonce
        appleAuthPurpose = .signIn

        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.nonce = Self.sha256(nonce)

        beginWork(signInProvider: .apple)

        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    func signInWithGoogle() {
        guard FirebaseApp.app() != nil else {
            errorMessage = "Accounts are not set up in this build yet"
            return
        }
        guard let clientID = FirebaseApp.app()?.options.clientID else {
            errorMessage = "Google sign-in is not set up in this build yet"
            return
        }
        guard let root = Self.rootViewController() else {
            errorMessage = "Google sign-in could not open, please try again"
            return
        }

        beginWork(signInProvider: .google)
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        GIDSignIn.sharedInstance.signIn(withPresenting: root) { [weak self] result, error in
            Task { @MainActor in
                guard let self else { return }
                if let error {
                    self.finishWith(Self.isCancellation(error) ? nil : Self.signInMessage(for: error))
                    return
                }
                guard
                    let user = result?.user,
                    let idToken = user.idToken?.tokenString
                else {
                    self.finishWith("Google Sign-In did not return an identity token.")
                    return
                }

                let credential = GoogleAuthProvider.credential(
                    withIDToken: idToken,
                    accessToken: user.accessToken.tokenString
                )
                self.signIn(with: credential)
            }
        }
    }

    func signOut() {
        do {
            try Auth.auth().signOut()
            GIDSignIn.sharedInstance.signOut()
            apply(user: nil)
        } catch {
            // Never surface raw SDK text: it can carry internal detail.
            errorMessage = "Sign-out did not finish, please try again"
        }
    }

    /// Deletes the Firebase Auth account. Call only after `reauthenticateForSensitiveOperation`
    /// succeeded and the user's cloud data has been deleted.
    ///
    /// Order: revoke Sign in with Apple tokens (needs the signed-in user), delete the Auth user,
    /// then revoke the Google grant and sign out of Google locally.
    func deleteAccount(completion: @escaping @MainActor @Sendable (Bool) -> Void) {
        guard let user = Auth.auth().currentUser else {
            errorMessage = "No account is signed in"
            completion(false)
            return
        }

        let deletedProvider = provider
        let appleCode = pendingAppleAuthorizationCode
        pendingAppleAuthorizationCode = nil
        beginWork()

        Task { @MainActor in
            if deletedProvider == .apple {
                if let appleCode {
                    // Firebase calls Apple's /auth/revoke endpoint server-side. This only works when the
                    // Apple provider in the Firebase console has the Services ID, Team ID, Key ID and
                    // private key filled in. A failure must not block deletion, so it is logged only.
                    do {
                        try await Auth.auth().revokeToken(withAuthorizationCode: appleCode)
                    } catch {
                        #if DEBUG
                        print("Sign in with Apple token revocation failed: \(error.localizedDescription)")
                        #endif
                    }
                } else {
                    #if DEBUG
                    print("Sign in with Apple token revocation skipped: no authorization code.")
                    #endif
                }
            }

            do {
                try await user.delete()
            } catch {
                guard Self.shouldReauthenticateAndRetryDeletion(after: error) else {
                    self.finishWith(Self.deleteAccountMessage(for: error))
                    completion(false)
                    return
                }
                // The sign-in is too old for Firebase to delete the account (for example the
                // first confirmation was long ago). Confirm the sign-in once more and retry once.
                self.endWork()
                self.reauthenticateForSensitiveOperation { reauthenticated in
                    self.pendingAppleAuthorizationCode = nil
                    guard reauthenticated else {
                        completion(false)
                        return
                    }
                    self.beginWork()
                    Task { @MainActor in
                        do {
                            try await (Auth.auth().currentUser ?? user).delete()
                        } catch {
                            self.finishWith(Self.deleteAccountMessage(for: error))
                            completion(false)
                            return
                        }
                        self.finishDeletedAccount(provider: deletedProvider, completion: completion)
                    }
                }
                return
            }

            self.finishDeletedAccount(provider: deletedProvider, completion: completion)
        }
    }

    /// After the Auth user is gone: revoke the Google grant (or sign out of Google locally)
    /// and drop the signed-in state.
    private func finishDeletedAccount(provider deletedProvider: Provider,
                                      completion: @escaping @MainActor @Sendable (Bool) -> Void) {
        if deletedProvider == .google, GIDSignIn.sharedInstance.currentUser != nil {
            // Revokes this app's Google OAuth grant and clears Google Sign-In's keychain entry.
            Task { try? await GIDSignIn.sharedInstance.disconnect() }
        } else {
            GIDSignIn.sharedInstance.signOut()
        }
        apply(user: nil)
        endWork()
        completion(true)
    }

    /// `user.delete()` failed only because the sign-in is too old
    /// (FIRAuthErrorCodeRequiresRecentLogin, or an expired token): re-authenticate, then retry.
    nonisolated static func shouldReauthenticateAndRetryDeletion(after error: Error) -> Bool {
        let nsError = error as NSError
        guard nsError.domain == AuthErrorDomain else { return false }
        switch AuthErrorCode(rawValue: nsError.code) {
        case .requiresRecentLogin, .userTokenExpired:
            return true
        default:
            return false
        }
    }

    /// Clears anything kept for a deletion that will not go ahead.
    func cancelPendingAccountDeletion() {
        pendingAppleAuthorizationCode = nil
        endWork()
    }

    func reauthenticateForSensitiveOperation(completion: @escaping @MainActor @Sendable (Bool) -> Void) {
        guard FirebaseApp.app() != nil else {
            errorMessage = "Accounts are not set up in this build yet"
            completion(false)
            return
        }
        guard Auth.auth().currentUser != nil else {
            errorMessage = "No account is signed in"
            completion(false)
            return
        }

        switch provider {
        case .apple:
            reauthenticateWithApple(completion: completion)
        case .google:
            reauthenticateWithGoogle(completion: completion)
        case .anonymous:
            errorMessage = "No account is signed in"
            completion(false)
        }
    }

    func handleOpenURL(_ url: URL) -> Bool {
        GIDSignIn.sharedInstance.handle(url)
    }

    private func configureFirebaseIfNeeded() {
        guard FirebaseApp.app() == nil else { return }
        guard Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil else {
            return
        }
        #if DEBUG
        AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
        #else
        AppCheck.setAppCheckProviderFactory(RosaryGuideAppCheckProviderFactory())
        // Release builds keep Firebase's own console logging to errors only.
        FirebaseConfiguration.shared.setLoggerLevel(.error)
        #endif
        FirebaseApp.configure()
        // Firestore's offline copy is downloaded again after a restore: keep it out of backups.
        BackupExclusions.apply()
    }

    private func observeAuthState() {
        guard FirebaseApp.app() != nil else { return }
        authHandle = Auth.auth().addStateDidChangeListener { [weak self] _, user in
            Task { @MainActor in
                self?.apply(user: user)
            }
        }
    }

    private func signIn(with credential: AuthCredential) {
        Auth.auth().signIn(with: credential) { [weak self] result, error in
            Task { @MainActor in
                guard let self else { return }
                if let error {
                    self.finishWith(Self.isCancellation(error) ? nil : Self.signInMessage(for: error))
                    return
                }
                if result?.user != nil { self.interactiveSignIns += 1 }
                self.apply(user: result?.user)
                self.endWork()
            }
        }
    }

    private func reauthenticateWithApple(completion: @escaping @MainActor @Sendable (Bool) -> Void) {
        let nonce = Self.randomNonceString()
        currentNonce = nonce
        pendingAppleAuthorizationCode = nil
        appleAuthPurpose = .reauthenticate(completion)

        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.nonce = Self.sha256(nonce)

        beginWork(signInProvider: .apple)

        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    private func reauthenticateWithGoogle(completion: @escaping @MainActor @Sendable (Bool) -> Void) {
        guard let clientID = FirebaseApp.app()?.options.clientID else {
            errorMessage = "Google sign-in is not set up in this build yet"
            completion(false)
            return
        }
        guard let root = Self.rootViewController() else {
            errorMessage = "Google sign-in could not open, please try again"
            completion(false)
            return
        }

        beginWork(signInProvider: .google)
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        GIDSignIn.sharedInstance.signIn(withPresenting: root) { [weak self] result, error in
            Task { @MainActor in
                guard let self else { return }
                if let error {
                    self.finishWith(Self.isCancellation(error) ? nil : Self.signInMessage(for: error))
                    completion(false)
                    return
                }
                guard
                    let googleUser = result?.user,
                    let idToken = googleUser.idToken?.tokenString,
                    let firebaseUser = Auth.auth().currentUser
                else {
                    self.finishWith("Google did not return a usable identity token.")
                    completion(false)
                    return
                }

                let credential = GoogleAuthProvider.credential(
                    withIDToken: idToken,
                    accessToken: googleUser.accessToken.tokenString
                )
                firebaseUser.reauthenticate(with: credential) { [weak self] _, error in
                    Task { @MainActor in
                        guard let self else { return }
                        if let error {
                            self.finishWith(Self.reauthenticationMessage(for: error))
                            completion(false)
                            return
                        }

                        self.endWork()
                        completion(true)
                    }
                }
            }
        }
    }

    private func beginWork(signInProvider: Provider? = nil) {
        isWorking = true
        activeSignInProvider = signInProvider
        errorMessage = nil
    }

    private func endWork() {
        isWorking = false
        activeSignInProvider = nil
    }

    private func finishWith(_ message: String?) {
        errorMessage = message
        endWork()
    }

    #if DEBUG
    /// Debug builds only: flips the signed-in state without Firebase, to reproduce transitions.
    func debugSetSignedIn(_ signedIn: Bool, interactive: Bool) {
        if signedIn && interactive { interactiveSignIns += 1 }
        userID = signedIn ? "debug-user" : nil
    }
    #endif

    private func apply(user: User?) {
        userID = user?.uid
        // Guests never call Firebase, so App Check stays idle for them (Info.plist turns
        // auto-refresh off at launch). Signed in, tokens refresh ahead of Auth/Firestore calls;
        // either way a request still fetches a token on demand.
        if FirebaseApp.app() != nil {
            AppCheck.appCheck().isTokenAutoRefreshEnabled = user != nil
        }
        provider = Self.provider(for: user)
        let name = (user?.displayName ?? user?.providerData.compactMap(\.displayName).first)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        displayName = (name?.isEmpty ?? true) ? nil : name
    }

    private static func provider(for user: User?) -> Provider {
        guard let providerID = user?.providerData.first?.providerID else { return .anonymous }
        if providerID == "apple.com" { return .apple }
        if providerID == "google.com" { return .google }
        return .anonymous
    }

    private static func rootViewController() -> UIViewController? {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first { $0.isKeyWindow }?
            .rootViewController
            .map(topmost(from:))
    }

    /// Google presents from the top of the stack; from the root it silently fails when
    /// Settings (a sheet) is already showing, so re-authentication never finished.
    private static func topmost(from controller: UIViewController) -> UIViewController {
        var top = controller
        while let presented = top.presentedViewController, !presented.isBeingDismissed {
            top = presented
        }
        return top
    }

    private static func randomNonceString(length: Int = 32) -> String {
        precondition(length > 0)
        let charset = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        var result = ""
        var remainingLength = length

        while remainingLength > 0 {
            var randoms = [UInt8](repeating: 0, count: 16)
            let status = SecRandomCopyBytes(kSecRandomDefault, randoms.count, &randoms)
            guard status == errSecSuccess else {
                fatalError("Unable to generate nonce. SecRandomCopyBytes failed with OSStatus \(status)")
            }

            randoms.forEach { random in
                if remainingLength == 0 { return }
                if Int(random) < charset.count {
                    result.append(charset[Int(random)])
                    remainingLength -= 1
                }
            }
        }
        return result
    }

    private static func sha256(_ input: String) -> String {
        let data = Data(input.utf8)
        let hashed = SHA256.hash(data: data)
        return hashed.map { String(format: "%02x", $0) }.joined()
    }

    /// User-facing deletion failure text. Never the raw SDK message.
    nonisolated static func deleteAccountMessage(for error: Error) -> String {
        let nsError = error as NSError
        guard nsError.domain == AuthErrorDomain else { return "Your account could not be deleted, please try again" }
        switch AuthErrorCode(rawValue: nsError.code) {
        case .requiresRecentLogin, .userTokenExpired, .invalidUserToken:
            return "For your security, confirm your sign-in again, then try Delete account once more"
        case .networkError:
            return "You appear to be offline, connect to the internet and try again"
        case .tooManyRequests:
            return "Too many attempts, wait a few minutes and try again"
        default:
            return "Your account could not be deleted, please try again"
        }
    }

    private static func reauthenticationMessage(for error: Error) -> String {
        let nsError = error as NSError
        if nsError.domain == AuthErrorDomain {
            switch AuthErrorCode(rawValue: nsError.code) {
            case .userMismatch:
                return "That sign-in belongs to a different account, choose the account you’re signed in with"
            case .networkError:
                return "You appear to be offline, connect to the internet and try again"
            default:
                break
            }
        }
        return "Your sign-in could not be confirmed, please try again"
    }

    /// Friendly sign-in failure text (sentence case, no full stop). Offline and rate limits get
    /// their own line; anything else asks to try again rather than showing SDK wording.
    static func signInMessage(for error: Error) -> String {
        let nsError = error as NSError
        let networkCodes: Set<Int> = [NSURLErrorNotConnectedToInternet, NSURLErrorNetworkConnectionLost,
                                      NSURLErrorTimedOut, NSURLErrorCannotConnectToHost, NSURLErrorDataNotAllowed]
        if nsError.domain == NSURLErrorDomain, networkCodes.contains(nsError.code) {
            return "You appear to be offline, connect to the internet and try again"
        }
        if nsError.domain == AuthErrorDomain {
            switch AuthErrorCode(rawValue: nsError.code) {
            case .networkError:
                return "You appear to be offline, connect to the internet and try again"
            case .tooManyRequests:
                return "Too many attempts, wait a few minutes and try again"
            default:
                break
            }
        }
        if let underlying = nsError.userInfo[NSUnderlyingErrorKey] as? NSError, underlying.domain == NSURLErrorDomain {
            return signInMessage(for: underlying)
        }
        return "Sign-in did not finish, please try again"
    }

    /// The user closed the Apple or Google sheet; not an error worth showing.
    private static func isCancellation(_ error: Error) -> Bool {
        let nsError = error as NSError
        if nsError.domain == ASAuthorizationError.errorDomain, nsError.code == ASAuthorizationError.canceled.rawValue {
            return true
        }
        if nsError.domain == kGIDSignInErrorDomain, nsError.code == GIDSignInError.canceled.rawValue {
            return true
        }
        return false
    }
}

/// Release App Check: App Attest where the device supports it (iOS 14+ with a Secure Enclave),
/// DeviceCheck on older devices, and no provider where neither exists (the simulator), so
/// requests go out without a token instead of failing on an unsupported attestation.
private final class RosaryGuideAppCheckProviderFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        if DCAppAttestService.shared.isSupported {
            return AppAttestProvider(app: app)
        }
        if DCDevice.current.isSupported {
            return DeviceCheckProvider(app: app)
        }
        return nil
    }
}

extension AuthStore: ASAuthorizationControllerDelegate {
    nonisolated func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        Task { @MainActor in
            guard
                let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
                let nonce = currentNonce,
                let tokenData = credential.identityToken,
                let tokenString = String(data: tokenData, encoding: .utf8)
            else {
                finishWith("Apple Sign-In did not return a usable identity token.")
                if case .reauthenticate(let completion) = appleAuthPurpose {
                    appleAuthPurpose = nil
                    completion(false)
                }
                return
            }

            let firebaseCredential = OAuthProvider.appleCredential(
                withIDToken: tokenString,
                rawNonce: nonce,
                fullName: nil
            )
            switch appleAuthPurpose {
            case .signIn, nil:
                signIn(with: firebaseCredential)
            case .reauthenticate(let completion):
                guard let user = Auth.auth().currentUser else {
                    appleAuthPurpose = nil
                    finishWith("No account is signed in")
                    completion(false)
                    return
                }
                let authorizationCode = credential.authorizationCode.flatMap { String(data: $0, encoding: .utf8) }
                user.reauthenticate(with: firebaseCredential) { [weak self] _, error in
                    Task { @MainActor in
                        guard let self else { return }
                        if let error {
                            self.appleAuthPurpose = nil
                            self.finishWith(Self.reauthenticationMessage(for: error))
                            completion(false)
                            return
                        }

                        self.pendingAppleAuthorizationCode = authorizationCode
                        self.appleAuthPurpose = nil
                        self.endWork()
                        completion(true)
                    }
                }
            }
        }
    }

    nonisolated func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        Task { @MainActor in
            let message = Self.isCancellation(error) ? nil : Self.signInMessage(for: error)
            if case .reauthenticate(let completion) = appleAuthPurpose {
                appleAuthPurpose = nil
                finishWith(message)
                completion(false)
                return
            }
            finishWith(message)
        }
    }
}

extension AuthStore: ASAuthorizationControllerPresentationContextProviding {
    nonisolated func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        MainActor.assumeIsolated {
            let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
            let window = Self.rootViewController()?.view.window
                ?? scene?.windows.first { $0.isKeyWindow }
                ?? scene.map { UIWindow(windowScene: $0) }
                ?? ASPresentationAnchor(frame: .zero)
            presentationWindow = window
            return window
        }
    }
}
