package app.rosaryguide.core.data.notify

import java.time.LocalDate

/**
 * Device-only store for the calendar day that maps to the first quote in the
 * rotation. Kept out of synced settings so rescheduling does not reshuffle
 * already-planned days, and so Firestore rules stay unchanged.
 */
interface QuoteAnchorPreferences {
    fun getAnchorDay(): LocalDate?
    fun setAnchorDay(day: LocalDate)
}

class MapQuoteAnchorPreferences(
    private var day: LocalDate? = null,
) : QuoteAnchorPreferences {
    override fun getAnchorDay(): LocalDate? = day
    override fun setAnchorDay(day: LocalDate) { this.day = day }
}
