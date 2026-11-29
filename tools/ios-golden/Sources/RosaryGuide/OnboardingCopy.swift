import Foundation
enum OnboardingCopy {
    static let continueAsGuest = "Continue as guest"
    static let termsURL = "https://xult.ltd/terms/"
    static let privacyURL = "https://xult.ltd/privacy/"
    /// Sign-in footnote on two fixed lines; the two document names open the published pages.
    static var legalNotice: String { "By continuing you agree to our\nTerms & Conditions and Privacy Policy." }
    /// Rosarium Virginis Mariae §39 heading (Vatican English text).
    static let signInQuoteText = "A chain that links heaven and earth"
    /// Displayed with a fixed break so it sits on two balanced lines.
    static let signInQuote = "\u{201C}A chain that links\nheaven and earth\u{201D}"
    static let signInQuoteAuthor = "St Thérèse of Lisieux"
    static let signInQuoteAttribution = "Attributed to " + signInQuoteAuthor
    static let signInQuoteAccessibilityLabel = signInQuoteText + ", attributed to " + signInQuoteAuthor
}

