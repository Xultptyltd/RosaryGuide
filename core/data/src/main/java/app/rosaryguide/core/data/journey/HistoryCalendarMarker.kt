package app.rosaryguide.core.data.journey

/**
 * iOS `JourneyCalendarCell` marker (commit 26019b1).
 *
 * Completed Rosary days and today share the 2pt Marian-blue outline with an ink
 * numeral. Partial (decade-only) days use the 2pt secondary-grey outline.
 * Unmarked days draw no ring.
 */
enum class HistoryCalendarMarker {
    /** Blue outline, ink numeral. Completed Rosary, or today. */
    BlueOutline,
    /** Secondary-grey outline (#5C5C5C light / #AEAEAE dark), ink numeral. */
    GreyOutline,
    /** No ring. */
    None,
    ;

    companion object {
        fun resolve(prayed: Boolean, partial: Boolean, isToday: Boolean): HistoryCalendarMarker {
            // A completed Rosary on a day wins over a partial marking of the same day.
            if (prayed || isToday) return BlueOutline
            if (partial) return GreyOutline
            return None
        }

        /** Legend swatches: "Completed" is the blue outline, "Partial" the grey outline. */
        fun legend(completed: Boolean): HistoryCalendarMarker = if (completed) BlueOutline else GreyOutline
    }
}
