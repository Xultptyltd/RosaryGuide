package app.rosaryguide.core.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OSacramentMostHolyTest {
    @Test
    fun titleCapitalisation() {
        val prayer = PrayerCatalog.sacramentMostHoly
        assertEquals("O Sacrament Most Holy", prayer.title.english)
        assertTrue(prayer.text.english.startsWith("O Sacrament Most Holy,"))
        assertFalse(prayer.title.english.contains("most holy"))
    }
}
