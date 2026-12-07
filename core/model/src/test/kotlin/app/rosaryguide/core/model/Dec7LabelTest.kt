package app.rosaryguide.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Dec7LabelTest {
    @Test
    fun bilingualLanguageTitleIsBoth() {
        assertEquals("Both", PrayerLanguage.Bilingual.title)
        assertEquals("Both", PrayerLanguage.Bilingual.chip)
        assertEquals("English", PrayerLanguage.English.title)
        assertEquals("Latin", PrayerLanguage.Latin.title)
        assertNull(PrayerLanguage.entries.find { it.title == "English + Latin" })
    }
}
