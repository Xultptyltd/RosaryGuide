package app.rosaryguide.core.data.session

import app.rosaryguide.core.model.MysterySetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Intention picker and Offer list order: last prayed, most recent first;
 * never-prayed intentions follow, newest created first. Pinned and same-set
 * suggestions stay ahead of that (Holy Father / month handling is unchanged).
 * Mirrors iOS `IntentionListingTests` from 9f91fa3.
 */
class IntentionListingTest {
    private val t0 = 1_800_000_000_000L

    private fun item(
        title: String,
        last: Long?,
        created: Long,
        pinned: Boolean = false,
        suggestOn: List<String> = emptyList(),
        sourceId: String? = null,
    ) = OfferIntention(
        id = title,
        title = title,
        isPinned = pinned,
        createdAtEpochMs = created,
        lastCarriedAtEpochMs = last,
        suggestOn = suggestOn,
        sourceId = sourceId,
    )

    private fun titles(items: List<OfferIntention>, on: MysterySetKind = MysterySetKind.Joyful): List<String> =
        IntentionListing.sorted(items, on, nowEpochMs = t0).map { it.title }

    @Test
    fun prayedMostRecentFirstThenNeverPrayedNewestCreated() {
        val olderPrayed = item("Older prayed", last = t0 - 100_000, created = t0)
        val newerPrayed = item("Newer prayed", last = t0, created = t0 - 50_000)
        val olderNever = item("Older never", last = null, created = t0 - 10_000)
        val newerNever = item("Newer never", last = null, created = t0 - 1_000)
        assertEquals(
            listOf("Newer prayed", "Older prayed", "Newer never", "Older never"),
            titles(listOf(olderNever, olderPrayed, newerNever, newerPrayed)),
        )
    }

    @Test
    fun aNeverPrayedIntentionDoesNotJumpAheadOfAnOlderPrayedOne() {
        // The previous rule mixed lastCarriedAt with createdAt, so a brand-new
        // unused intention could sort above one prayed last week.
        val week = 86_400_000L
        val prayedLastWeek = item("Prayed last week", last = t0 - week * 7, created = t0 - week * 30)
        val createdToday = item("Created today", last = null, created = t0)
        assertEquals(
            listOf("Prayed last week", "Created today"),
            titles(listOf(createdToday, prayedLastWeek)),
        )
    }

    @Test
    fun pinnedAndSuggestedStayAheadOfRecency() {
        val pinned = item("Pinned never", last = null, created = t0, pinned = true)
        val suggested = item("Suggested never", last = null, created = t0, suggestOn = listOf("joyful"))
        val prayed = item("Recently prayed", last = t0, created = t0)
        assertEquals(
            listOf("Pinned never", "Suggested never", "Recently prayed"),
            titles(listOf(prayed, suggested, pinned), on = MysterySetKind.Joyful),
        )
        // A suggestion for a different set does not jump the queue.
        assertEquals(
            listOf("Recently prayed", "Suggested never"),
            titles(listOf(prayed, suggested), on = MysterySetKind.Sorrowful),
        )
    }

    @Test
    fun papalPickerKeepsTheListingOrder() {
        val prayed = item("For Grandma", last = t0, created = t0)
        val never = item("Peace", last = null, created = t0)
        val papal = item(
            "For the Pope’s intention",
            last = t0 - 10_000,
            created = t0,
            sourceId = "pope-2026-12",
        )
        val saved = titles(listOf(never, papal, prayed))
        assertEquals(listOf("For Grandma", "For the Pope’s intention", "Peace"), saved)
        assertFalse(papal.isPinned)
    }

    @Test
    fun expiredAndArchivedAreOmitted() {
        val live = item("Live", last = t0, created = t0)
        val archived = live.copy(id = "arch", title = "Archived", archivedAtEpochMs = t0)
        val expired = live.copy(id = "exp", title = "Expired", expiresAtEpochMs = t0 - 1)
        assertEquals(listOf("Live"), titles(listOf(expired, archived, live)))
    }
}
