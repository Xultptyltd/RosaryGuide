package app.rosaryguide.core.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RosaryPromisesTest {
    @Test
    fun testFifteenPromisesAreTheTraditionalText() {
        assertEquals(15, RosaryPromises.items.size)
        assertEquals(
            "Whoever shall faithfully serve me by the recitation of the Rosary, shall receive signal graces.",
            RosaryPromises.items.first(),
        )
        assertEquals(
            "Devotion of my Rosary is a great sign of predestination.",
            RosaryPromises.items.last(),
        )
        assertEquals("The Fifteen Promises of the Rosary", RosaryPromises.title)
    }

    @Test
    fun testProvenanceIsSoberAndCitesTheCatechism() {
        val note = RosaryPromises.provenance
        assertTrue(note, note.contains("traditionally attributed"))
        assertTrue(note, note.contains("St Dominic"))
        assertTrue(note, note.contains("Blessed Alan de la Roche"))
        assertTrue(note, note.contains("private revelation"))
        assertTrue(note, note.contains("Catechism of the Catholic Church, 67"))
        assertTrue(note, note.contains("free to accept them or not"))
    }

    @Test
    fun testLearnSearchFindsThePromises() {
        assertTrue(RosaryPromises.matchesSearch("promises"))
        assertTrue(RosaryPromises.matchesSearch("Dominic"))
        assertTrue(RosaryPromises.matchesSearch("Alan"))
        assertFalse(RosaryPromises.matchesSearch(""))
        assertFalse(RosaryPromises.matchesSearch("xyzzy"))
    }
}
