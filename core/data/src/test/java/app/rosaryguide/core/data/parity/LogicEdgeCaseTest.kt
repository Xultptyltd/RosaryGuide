package app.rosaryguide.core.data.parity

import app.rosaryguide.core.data.calendar.LiturgicalCalendar
import app.rosaryguide.core.data.calendar.WeekStart
import app.rosaryguide.core.data.journey.PapalIntention
import app.rosaryguide.core.data.journey.PopeMonthIntention
import app.rosaryguide.core.data.journey.PrayerTiming
import app.rosaryguide.core.data.session.InMemorySessionPreferences
import app.rosaryguide.core.data.session.OfferIntention
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.model.MysterySetKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Date, time-zone and DST edge cases for rules ported from iOS (docs/parity-v2/logic-parity.md). */
class LogicEdgeCaseTest {

    @Test fun easter2025To2035() {
        val expected = mapOf(
            2025 to "2025-04-20", 2026 to "2026-04-05", 2027 to "2027-03-28", 2028 to "2028-04-16",
            2029 to "2029-04-01", 2030 to "2030-04-21", 2031 to "2031-04-13", 2032 to "2032-03-28",
            2033 to "2033-04-17", 2034 to "2034-04-09", 2035 to "2035-03-25",
        )
        expected.forEach { (year, date) -> assertEquals("Easter $year", LocalDate.parse(date), LiturgicalCalendar.easter(year)) }
    }

    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    /** Steps keep the 10-minute idle cap from applying (see ActivePrayerClock). */
    /** Times are wall-clock-independent: a DST jump mid-Rosary neither adds nor drops an hour. */
    @Test fun dstSpringForwardDoesNotChangeTheDuration() {
        val sydney = ZoneId.of("Australia/Sydney") // 5 Oct 2025, 02:00 -> 03:00
        var now = at(sydney, 2025, 10, 5, 1, 50)
        val store = SessionStore(InMemorySessionPreferences(), sydney) { now }
        val timing = PrayerTiming(store) { now }
        store.start(MysterySetKind.Glorious, nowEpochMs = now)
        timing.reset(); timing.startIfNeeded(canTime = true)
        repeat(20) { now += 60_000; timing.stepChange(canTime = true) } // 20 real minutes, a step a minute
        timing.stepChange(canTime = true)
        timing.save(continueTiming = false); timing.persist()
        store.complete(now)
        assertEquals(1200.0, store.completed.first().duration, 0.05)
        assertTrue(store.completedToday(MysterySetKind.Glorious, at(sydney, 2025, 10, 5, 12, 0)))
        assertEquals(setOf("2025-10-05"), store.prayerTimeByDay.keys)
    }

    @Test fun dstFallBackDoesNotChangeTheDuration() {
        val ny = ZoneId.of("America/New_York") // 2 Nov 2025, 02:00 -> 01:00
        var now = at(ny, 2025, 11, 2, 0, 50)
        val store = SessionStore(InMemorySessionPreferences(), ny) { now }
        val timing = PrayerTiming(store) { now }
        store.start(MysterySetKind.Glorious, nowEpochMs = now)
        timing.reset(); timing.startIfNeeded(canTime = true)
        repeat(15) { now += 60_000; timing.stepChange(canTime = true) } // 15 real minutes
        timing.stepChange(canTime = true)
        timing.save(continueTiming = false); timing.persist()
        store.complete(now)
        assertEquals(900.0, store.completed.first().duration, 0.05)
    }

    /** A Rosary started at 23:55 and finished after midnight credits the day it started. */
    @Test fun rosaryAcrossMidnightCreditsItsStartDay() {
        val perth = ZoneId.of("Australia/Perth")
        var now = at(perth, 2026, 11, 30, 23, 55)
        val store = SessionStore(InMemorySessionPreferences(), perth) { now }
        val timing = PrayerTiming(store) { now }
        store.start(MysterySetKind.Joyful, nowEpochMs = now)
        timing.reset(); timing.startIfNeeded(canTime = true)
        repeat(60) { now += 10_000; timing.save(continueTiming = true) }
        timing.stepChange(canTime = true)
        timing.save(continueTiming = false); timing.persist()
        store.complete(now)
        assertTrue("2026-11-30" in store.completedDayKeys.value)
        assertFalse("2026-12-01" in store.completedDayKeys.value)
        assertTrue(store.completedToday(MysterySetKind.Joyful, at(perth, 2026, 11, 30, 23, 59)))
        assertFalse("New morning is not already prayed", store.completedToday(MysterySetKind.Joyful, now))
        // Prayer time is kept on the day each minute was prayed.
        assertEquals(setOf("2026-11-30", "2026-12-01"), store.prayerTimeByDay.keys)
    }

    @Test fun weekStartFollowsTheLocaleLikeIos() {
        assertEquals(Calendar.MONDAY, WeekStart.firstWeekday(Locale.forLanguageTag("en-AU")))
        assertEquals(Calendar.SUNDAY, WeekStart.firstWeekday(Locale.forLanguageTag("en-US")))
        assertEquals(Calendar.MONDAY, WeekStart.firstWeekday(Locale.forLanguageTag("en-GB")))
    }

    @Test fun papalIntentionAddedMatchesIos() {
        val pope = PopeMonthIntention("2026-11", "For the proper use of wealth")
        fun intention(title: String, source: String?) = OfferIntention(id = title + source, title = title, sourceId = source)
        assertTrue(PapalIntention.isAdded(pope, listOf(intention("Anything", "pope-2026-11"))))
        assertTrue("untagged title match ignores case/diacritics",
            PapalIntention.isAdded(pope, listOf(intention("for the propér USE of wealth", null))))
        assertFalse("an earlier month's tagged intention with the same words does not count",
            PapalIntention.isAdded(pope, listOf(intention("For the proper use of wealth", "pope-2026-10"))))
        assertFalse(PapalIntention.isAdded(pope, emptyList()))
    }

    @Test fun onboardingFollowsAccountChangesLikeIos() {
        val gate = app.rosaryguide.core.data.launch.LaunchGate
        assertEquals("restored session skips onboarding", true, gate.onboardingAfterUserChange(null, "u1", interactiveSignIns = 0))
        assertEquals("onboarding sign-in finishes on its own screen", null, gate.onboardingAfterUserChange(null, "u1", interactiveSignIns = 1))
        assertEquals("sign-out or expiry returns to onboarding", false, gate.onboardingAfterUserChange("u1", null, interactiveSignIns = 1))
        assertEquals("guest stays put", null, gate.onboardingAfterUserChange(null, null, interactiveSignIns = 0))
    }

    @Test fun feastPrayerTextFollowsLanguage() {
        val p = app.rosaryguide.core.data.catalog.FeastNarratives.narrative("guardian-angels")!!.relatedPrayers.first()
        assertEquals("angel-of-god", p.id)
        assertEquals(p.english, p.text(app.rosaryguide.core.model.PrayerLanguage.English))
        assertEquals(p.latin, p.text(app.rosaryguide.core.model.PrayerLanguage.Latin))
        assertEquals(p.latin, p.secondaryLatin(app.rosaryguide.core.model.PrayerLanguage.Bilingual))
        assertEquals(null, p.secondaryLatin(app.rosaryguide.core.model.PrayerLanguage.English))
    }
}
