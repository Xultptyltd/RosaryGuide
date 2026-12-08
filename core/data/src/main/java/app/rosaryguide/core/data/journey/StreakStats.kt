package app.rosaryguide.core.data.journey

import app.rosaryguide.core.data.sync.SyncedProgress
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Current and best run of consecutive local calendar days.
 *
 * Current stays alive until local midnight: it is the run ending today if today
 * is in the set, otherwise the run ending yesterday. Best is the longest run
 * in the set, and is never less than current. Days are compared by `yyyy-MM-dd`
 * keys, not by 24-hour intervals, so time-zone travel and DST do not invent a gap.
 *
 * Port of iOS `StreakStats`.
 */
data class StreakStats(
    val current: Int,
    val best: Int,
) {
    /** iOS `JourneyStreaksRow.valueText`. */
    fun displayValue(): String {
        if (current <= 0) return "None yet"
        return "${days(current)} now · ${days(best)} best"
    }

    /** iOS `JourneyStreaksRow.accessibilityValue`. */
    fun accessibilityValue(): String {
        if (current <= 0) return "none yet"
        return "${days(current)} now, ${days(best)} best"
    }

    companion object {
        val empty = StreakStats(current = 0, best = 0)

        /** Fixed, representative numbers for History screenshots (`-RGDebugSampleStreaks`). */
        val DEBUG_SAMPLE_PRAYER = StreakStats(current = 4, best = 12)
        val DEBUG_SAMPLE_APP_OPEN = StreakStats(current = 7, best = 21)

        fun from(
            dayKeys: Set<String>,
            nowEpochMs: Long,
            zone: ZoneId,
        ): StreakStats {
            val today = LocalDate.ofInstant(Instant.ofEpochMilli(nowEpochMs), zone)
            return from(dayKeys, today)
        }

        fun from(dayKeys: Set<String>, today: LocalDate): StreakStats {
            val todayKey = today.toString()
            val yesterdayKey = today.minusDays(1).toString()
            val current = when {
                todayKey in dayKeys -> runEndingOn(todayKey, dayKeys)
                yesterdayKey in dayKeys -> runEndingOn(yesterdayKey, dayKeys)
                else -> 0
            }
            return StreakStats(current = current, best = maxOf(current, longestRun(dayKeys)))
        }

        /** How many consecutive days, walking backwards from [endKey], are present in [dayKeys]. */
        fun runEndingOn(endKey: String, dayKeys: Set<String>): Int {
            var count = 0
            var key: String? = endKey
            while (key != null && key in dayKeys) {
                count += 1
                key = previousDayKey(key)
            }
            return count
        }

        /** The longest consecutive run anywhere in the set. Invalid keys are skipped. */
        fun longestRun(dayKeys: Set<String>): Int {
            val sorted = dayKeys.mapNotNull { SyncedProgress.dateForDayKey(it) }.sorted()
            var best = 0
            var run = 0
            var previous: LocalDate? = null
            for (date in sorted) {
                run = if (previous != null && date == previous.plusDays(1)) run + 1 else 1
                if (run > best) best = run
                previous = date
            }
            return best
        }

        fun previousDayKey(key: String): String? =
            SyncedProgress.dateForDayKey(key)?.minusDays(1)?.toString()

        fun days(count: Int): String = if (count == 1) "1 day" else "$count days"

        /** Distinct completed-Rosary calendar days in the same year as [today], on or before today. */
        fun completedDaysThisYear(dayKeys: Set<String>, today: LocalDate): Int {
            val year = today.year
            return dayKeys.count { key ->
                val day = SyncedProgress.dateForDayKey(key) ?: return@count false
                day.year == year && !day.isAfter(today)
            }
        }

        fun weeksInARowLabel(n: Int): String =
            if (n == 1) "1 week in a row" else "$n weeks in a row"

        fun weeksInARowPhrase(n: Int): String =
            if (n == 1) "week in a row" else "weeks in a row"

        fun daysPrayingThisYearLabel(n: Int): String =
            if (n == 1) "1 day praying this year" else "$n days praying this year"

        fun daysPrayedThisYearPhrase(n: Int): String =
            if (n == 1) "day prayed this year" else "days prayed this year"

        fun bestDaysLabel(n: Int): String = "Best · ${days(n)}"
    }

    /** Short label for the Home control. Null when there is no current run. */
    val compactCurrentLabel: String?
        get() = if (current > 0) days(current) else null

    fun headerAccessibilityLabel(): String {
        val label = compactCurrentLabel
        return if (label != null) "Prayer streak, $label" else "Prayer streak, none yet"
    }

    fun cardAccessibilityLabel(title: String): String =
        "$title, ${days(current)}, ${bestDaysLabel(best)}"
}
