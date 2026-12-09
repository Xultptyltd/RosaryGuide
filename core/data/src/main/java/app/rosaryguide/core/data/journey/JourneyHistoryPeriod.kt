package app.rosaryguide.core.data.journey

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * History list group (iOS `JourneyHistoryPeriod`, OfferView.swift): Today, Yesterday,
 * This week, This month, Last month, then "N months ago". Groups sort newest first by
 * [sortDate].
 */
data class JourneyHistoryPeriod(
    val id: String,
    val title: String,
    val sortDate: LocalDate,
) {
    companion object {
        /** [firstWeekday] uses the iOS numbering (1 = Sunday, 2 = Monday). */
        fun of(date: LocalDate, today: LocalDate, firstWeekday: Int): JourneyHistoryPeriod {
            val yesterday = today.minusDays(1)
            val first = PrayerRhythm.dayOfWeekFromIos(firstWeekday)
            var weekStart = today
            while (weekStart.dayOfWeek != first) weekStart = weekStart.minusDays(1)
            val weekEnd = weekStart.plusDays(7)
            val thisMonth = YearMonth.from(today)
            val lastMonth = thisMonth.minusMonths(1)
            val month = YearMonth.from(date)
            return when {
                date == today -> JourneyHistoryPeriod("today", "Today", today)
                date == yesterday -> JourneyHistoryPeriod("yesterday", "Yesterday", yesterday)
                !date.isBefore(weekStart) && date.isBefore(weekEnd) ->
                    JourneyHistoryPeriod("this-week", "This week", weekStart)
                month == thisMonth -> JourneyHistoryPeriod("this-month", "This month", thisMonth.atDay(1))
                month == lastMonth -> JourneyHistoryPeriod("last-month", "Last month", lastMonth.atDay(1))
                else -> {
                    val monthStart = month.atDay(1)
                    val delta = maxOf(2, ChronoUnit.MONTHS.between(monthStart, thisMonth.atDay(1)).toInt())
                    JourneyHistoryPeriod(
                        id = "month-$monthStart",
                        title = if (delta == 1) "1 month ago" else "$delta months ago",
                        sortDate = monthStart,
                    )
                }
            }
        }
    }
}
