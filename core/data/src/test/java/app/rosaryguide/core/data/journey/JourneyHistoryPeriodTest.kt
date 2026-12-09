package app.rosaryguide.core.data.journey

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** iOS `JourneyHistoryPeriod` groups (OfferView.swift, audit-sprint-native 1b97d1c). */
class JourneyHistoryPeriodTest {
    // Wednesday 9 December 2026, weeks starting Monday (en-AU).
    private val today = LocalDate.of(2026, 12, 9)
    private fun title(date: LocalDate) = JourneyHistoryPeriod.of(date, today, firstWeekday = 2).title

    @Test fun todayAndYesterday() {
        assertEquals("Today", title(today))
        assertEquals("Yesterday", title(today.minusDays(1)))
    }

    @Test fun thisWeekStartsOnTheLocaleFirstWeekday() {
        assertEquals("This week", title(LocalDate.of(2026, 12, 7)))
        assertEquals("This month", title(LocalDate.of(2026, 12, 6)))
        // Sunday-first week: Sunday 6 December is this week.
        assertEquals("This week", JourneyHistoryPeriod.of(LocalDate.of(2026, 12, 6), today, firstWeekday = 1).title)
    }

    @Test fun lastMonthThenMonthsAgo() {
        assertEquals("Last month", title(LocalDate.of(2026, 11, 30)))
        assertEquals("2 months ago", title(LocalDate.of(2026, 10, 1)))
        assertEquals("5 months ago", title(LocalDate.of(2026, 7, 15)))
    }

    @Test fun groupsSortNewestFirst() {
        val periods = listOf(
            LocalDate.of(2026, 10, 1), today, LocalDate.of(2026, 11, 3), today.minusDays(1), LocalDate.of(2026, 12, 1),
        ).map { JourneyHistoryPeriod.of(it, today, 2) }
        assertEquals(
            listOf("Today", "Yesterday", "This month", "Last month", "2 months ago"),
            periods.sortedByDescending { it.sortDate }.map { it.title },
        )
    }
}
