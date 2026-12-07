package app.rosaryguide.core.data.sync

import app.rosaryguide.core.model.PrayerLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class PrayerLanguageWireTest {
    @Test
    fun bilingualStoredValueStaysBilingual() {
        assertEquals("bilingual", PrayerLanguage.Bilingual.wire)
        assertEquals("english", PrayerLanguage.English.wire)
        assertEquals("latin", PrayerLanguage.Latin.wire)
        assertEquals(PrayerLanguage.Bilingual, PrayerLanguage.entries.first { it.wire == "bilingual" })
        assertEquals("Both", PrayerLanguage.Bilingual.title)
    }
}
