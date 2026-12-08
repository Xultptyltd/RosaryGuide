package app.rosaryguide.core.data.journey

import org.junit.Assert.assertEquals
import org.junit.Test

/** iOS 26019b1: completed and today are blue outlines, partial is a grey outline. */
class HistoryCalendarMarkerTest {
    @Test
    fun completedDayIsBlueOutline() {
        assertEquals(HistoryCalendarMarker.BlueOutline, HistoryCalendarMarker.resolve(prayed = true, partial = false, isToday = false))
    }

    @Test
    fun partialDayIsGreyOutline() {
        assertEquals(HistoryCalendarMarker.GreyOutline, HistoryCalendarMarker.resolve(prayed = false, partial = true, isToday = false))
    }

    @Test
    fun todayIsBlueOutline() {
        assertEquals(HistoryCalendarMarker.BlueOutline, HistoryCalendarMarker.resolve(prayed = false, partial = false, isToday = true))
    }

    @Test
    fun todayWithPartialDecadeStaysBlue() {
        assertEquals(HistoryCalendarMarker.BlueOutline, HistoryCalendarMarker.resolve(prayed = false, partial = true, isToday = true))
    }

    @Test
    fun completedWinsOverPartial() {
        assertEquals(HistoryCalendarMarker.BlueOutline, HistoryCalendarMarker.resolve(prayed = true, partial = true, isToday = false))
    }

    @Test
    fun unmarkedDayHasNoRing() {
        assertEquals(HistoryCalendarMarker.None, HistoryCalendarMarker.resolve(prayed = false, partial = false, isToday = false))
    }

    @Test
    fun legendMatchesMarkers() {
        assertEquals(HistoryCalendarMarker.BlueOutline, HistoryCalendarMarker.legend(completed = true))
        assertEquals(HistoryCalendarMarker.GreyOutline, HistoryCalendarMarker.legend(completed = false))
    }
}
