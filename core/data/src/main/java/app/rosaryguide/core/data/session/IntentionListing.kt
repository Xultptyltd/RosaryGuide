package app.rosaryguide.core.data.session

import app.rosaryguide.core.model.MysterySetKind

/**
 * Order of the intention picker and Offer lists, matching iOS `IntentionListing`
 * (655f915). Pinned and same-set suggestions stay first (including a saved Holy
 * Father intention). After that, sort by the most recent of last prayed and
 * created, descending, so a new intention goes to the top without being pinned.
 * Title is the final tie-break.
 */
object IntentionListing {
    /** Most recent of last prayed and created, so a newly added intention rises to the top without being pinned. */
    fun recency(item: OfferIntention): Long {
        val prayed = item.lastCarriedAtEpochMs
        return if (prayed != null) maxOf(prayed, item.createdAtEpochMs) else item.createdAtEpochMs
    }

    fun precedes(a: OfferIntention, b: OfferIntention, suggestedOn: MysterySetKind): Boolean {
        if (a.isPinned != b.isPinned) return a.isPinned && !b.isPinned
        val aSuggested = a.isSuggested(on = suggestedOn)
        val bSuggested = b.isSuggested(on = suggestedOn)
        if (aSuggested != bSuggested) return aSuggested && !bSuggested
        val aRecency = recency(a)
        val bRecency = recency(b)
        if (aRecency != bRecency) return aRecency > bRecency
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
