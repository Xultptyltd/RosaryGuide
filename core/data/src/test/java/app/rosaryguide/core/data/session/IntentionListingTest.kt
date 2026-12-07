package app.rosaryguide.core.data.session

import app.rosaryguide.core.model.MysterySetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Intention picker and Offer list order: after pinned and same-set suggestions,
 * sort by the most recent of last prayed and created, descending. A newly
 * added intention therefore goes to the top without being pinned. Title is
 * the final tie-break. Holy Father / month handling is unchanged.
 * Mirrors iOS `IntentionListingTests` from 655f915.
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
    fun sortsByMostRecentOfLastPrayedAndCreated() {
        val olderPrayed = item("Older prayed", last = t0 - 100_000, created = t0 - 200_000)
        val newerPrayed = item("Newer prayed", last = t0 - 20_000, created = t0 - 80_000)
        val olderNever = item("Older never", last = null, created = t0 - 10_000)
        val newerNever = item("Newer never", last = null, created = t0)
        assertEquals(
            listOf("Newer never", "Older never", "Newer prayed", "Older prayed"),
            titles(listOf(olderNever, olderPrayed, newerNever, newerPrayed)),
        )
    }

    @Test
    fun aNewlyAddedIntentionGoesToTheTopWithoutBeingPinned() {
        val week = 86_400_000L
        val prayedLastWeek = item("Prayed last week", last = t0 - week * 7, created = t0 - week * 30)
        val createdToday = item("Created today", last = null, created = t0)
        assertEquals(
            listOf("Created today", "Prayed last week"),
            titles(listOf(createdToday, prayedLastWeek)),
        )
        assertFalse(createdToday.isPinned)
    }

    @Test
    fun recencyUsesTheLaterOfCreatedAndLastPrayed() {
        // Prayed recently, even if created earlier, still beats an older never-prayed row.
        val day = 86_400_000L
        val prayedYesterday = item("Prayed yesterday", last = t0 - day, created = t0 - day * 30)
        val createdLastWeek = item("Created last week", last = null, created = t0 - day * 7)
        assertEquals(
            listOf("Prayed yesterday", "Created last week"),
            titles(listOf(createdLastWeek, prayedYesterday)),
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
    fun screenshotFixturesSortPeacePatienceGrandma() {
        // iOS 655f915 debug samples: Peace newly created, Patience prayed 1h ago, Grandma prayed 7d ago.
        val day = 86_400_000L
        val peace = item("Peace in the world", last = null, created = t0)
        val grandma = item("For Grandma's recovery", last = t0 - day * 7, created = t0 - day * 30)
        val patience = item("Patience with my family", last = t0 - 3_600_000L, created = t0 - day * 30)
        assertEquals(
            listOf("Peace in the world", "Patience with my family", "For Grandma's recovery"),
            titles(listOf(peace, grandma, patience)),
        )
    }

    @Test
    fun inMemoryPrefsRoundTripKeepsLastCarriedAndSorts() {
        val day = 86_400_000L
        val items = listOf(
            item("Peace in the world", last = null, created = t0),
            item("For Grandma's recovery", last = t0 - day * 7, created = t0 - day * 30),
            item("Patience with my family", last = t0 - 3_600_000L, created = t0 - day * 30),
        )
        val prefs = InMemorySessionPreferences(intentions = items)
        val loaded = prefs.loadIntentions()
        assertEquals(items[1].lastCarriedAtEpochMs, loaded[1].lastCarriedAtEpochMs)
        assertEquals(items[2].lastCarriedAtEpochMs, loaded[2].lastCarriedAtEpochMs)
        assertEquals(
            listOf("Peace in the world", "Patience with my family", "For Grandma's recovery"),
            titles(loaded),
        )
    }

    @Test
    fun expiredAndArchivedAreOmitted() {
        val live = item("Live", last = t0, created = t0)
        val archived = live.copy(id = "arch", title = "Archived", archivedAtEpochMs = t0)
        val expired = live.copy(id = "exp", title = "Expired", expiresAtEpochMs = t0 - 1)
        assertEquals(listOf("Live"), titles(listOf(expired, archived, live)))
    }
}
