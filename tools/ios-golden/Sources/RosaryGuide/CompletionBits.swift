import Foundation
struct CompletionIntentionFace: Equatable {
    var accent: IntentionAccent
    var emoji: String
    var isPapal: Bool
}

/// One intention offered with the Rosary, frozen when the finish screen opens.
struct CompletionIntention: Identifiable, Equatable {
    var id: Int
    var title: String
    var face: CompletionIntentionFace?
}

/// Copy rules for the Offered for carousel, kept out of the view so they are testable.
enum CompletionCopy {
    static let offeredLabel = "Offered for"
    /// The quote is only the fallback for a Rosary offered without intentions.
    static func showsQuote(intentionCount: Int) -> Bool { intentionCount == 0 }
    static func cardLabel(index: Int, count: Int, title: String) -> String {
        count > 1 ? "Intention \(index + 1) of \(count): \(title)" : "Offered for \(title)"
    }
    /// Three lines fits the longest five-intention titles without the cards growing.
    static let titleLineLimit = 3
}

/// Ceremonial end-of-rosary screen: art → symbol → label → mystery title →
/// quote → calm space → Done → optional St Michael prayer.
/// No stats, X, or confetti — stillness as the emotional endpoint.
