package app.rosaryguide.core.data.session

import app.rosaryguide.core.model.MysterySetKind

/**
 * Order of the intention picker and Offer lists, matching iOS `IntentionListing`
 * (9f91fa3). Pinned and same-set suggestions stay first (including a saved Holy
 * Father intention). After that, last prayed (most recent first); never-prayed
 * intentions follow, newest created first, then title as the final tie-break.
 */
object IntentionListing {
    fun precedes(a: OfferIntention, b: OfferIntention, suggestedOn: MysterySetKind): Boolean {
        if (a.isPinned != b.isPinned) return a.isPinned && !b.isPinned
        val aSuggested = a.isSuggested(on = suggestedOn)
        val bSuggested = b.isSuggested(on = suggestedOn)
        if (aSuggested != bSuggested) return aSuggested && !bSuggested
        val aPrayed = a.lastCarriedAtEpochMs
        val bPrayed = b.lastCarriedAtEpochMs
        when {
            aPrayed != null && bPrayed != null -> if (aPrayed != bPrayed) return aPrayed > bPrayed
            aPrayed != null && bPrayed == null -> return true
            aPrayed == null && bPrayed != null -> return false
            else -> if (a.createdAtEpochMs != b.createdAtEpochMs) return a.createdAtEpochMs > b.createdAtEpochMs
        }
        return String.CASE_INSENSITIVE_ORDER.compare(a.title, b.title) < 0
    }

    fun sorted(
        items: Iterable<OfferIntention>,
        suggestedOn: MysterySetKind,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<OfferIntention> =
        items
            .filter { !it.isArchived && !it.isExpired(nowEpochMs) }
            .sortedWith { a, b ->
                when {
                    precedes(a, b, suggestedOn) -> -1
                    precedes(b, a, suggestedOn) -> 1
                    else -> 0
                }
            }
}
