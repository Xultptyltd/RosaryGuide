package app.rosaryguide.core.data.catalog

import app.rosaryguide.core.data.config.fromFirestore
import app.rosaryguide.core.data.prefs.InMemorySettingsPreferences
import app.rosaryguide.core.data.prefs.UserSettings
import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.prefs.decodeRosaryConfig
import app.rosaryguide.core.data.sync.SyncedPreferences
import app.rosaryguide.core.data.sync.firestoreData
import app.rosaryguide.core.model.BibleTranslation
import app.rosaryguide.core.model.PrayerLanguage
import app.rosaryguide.core.model.RosaryConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Port of iOS `CPDVScriptureTests` (0872b44): CPDV is the default Bible translation. */
class CPDVScriptureTest {
    private val cpdv = BibleTranslation.Cpdv

    // MARK: Coverage

    @Test
    fun testEveryMysteryHasCPDVText() {
        assertEquals(20, MysteryCatalog.all.size)
        for (mystery in MysteryCatalog.all) {
            val text = CPDVScripture.mystery(mystery.id)
            assertNotNull("No CPDV text for ${mystery.id}", text)
            assertTrue("${mystery.id} still shows the Douay-Rheims", text != mystery.scriptureExcerpt.english)
            assertEquals(text, MysteryScripture.excerpt(mystery, cpdv))
        }
        assertEquals(MysteryCatalog.all.map { it.id }.toSet(), CPDVScripture.mysteries.keys)
    }

    @Test
    fun testEveryFeastPassageHasCPDVText() {
        var count = 0
        for (id in FeastScriptures.coveredIds.sorted()) {
            val douay = FeastScriptures.passages(id)
            val translated = FeastScriptures.passages(id, cpdv)
            assertEquals(douay.map { it.id }, translated.map { it.id })
            for ((old, new) in douay.zip(translated)) {
                count++
                assertNotNull("No CPDV text for feast passage ${old.id}", CPDVScripture.feastPassages[old.id])
                assertTrue("${old.id} still shows the Douay-Rheims", new.text != old.text)
                assertTrue(new.text.isNotEmpty())
                assertEquals("Citations keep modern names and numbering", old.citation, new.citation)
                assertEquals(old.heading, new.heading)
            }
        }
        assertEquals("CPDV has a passage the app does not use", CPDVScripture.feastPassages.size, count)
        for (translation in listOf(BibleTranslation.DouayRheims, BibleTranslation.Vulgate)) {
            assertEquals(FeastScriptures.passages("annunciation"), FeastScriptures.passages("annunciation", translation))
        }
    }

    @Test
    fun testEveryHomeVerseHasCPDVText() {
        var identical = 0
        for (id in LiturgicalVerseCatalog.featuredFeastIds) {
            val douay = LiturgicalVerseCatalog.featured(id, BibleTranslation.DouayRheims)!!
            val translated = LiturgicalVerseCatalog.featured(id, cpdv)!!
            assertNotNull("No CPDV text for the Home verse of $id", CPDVScripture.featured[id])
            assertEquals(id, CPDVScripture.featured[id]?.text, translated.fullText)
            assertEquals(douay.reference, translated.reference)
            assertTrue(translated.homeExcerpt.isNotEmpty())
            if (translated.fullText == douay.fullText) identical++
        }
        assertTrue("Too many Home verses still read as the Douay-Rheims", identical <= 3)
        assertEquals(LiturgicalVerseCatalog.featuredFeastIds, CPDVScripture.featured.keys)
        val daily = LiturgicalVerseCatalog.dailyVerseIds
        identical = 0
        assertEquals(daily.toSet(), CPDVScripture.daily.keys)
        for (id in daily) {
            val douay = LiturgicalVerseCatalog.dailyVerse(id, BibleTranslation.DouayRheims)!!
            val translated = LiturgicalVerseCatalog.dailyVerse(id, cpdv)!!
            assertNotNull("No CPDV text for $id", CPDVScripture.daily[id])
            assertEquals(id, CPDVScripture.daily[id]?.text, translated.fullText)
            assertEquals(douay.reference, translated.reference)
            assertTrue(translated.homeExcerpt.isNotEmpty())
            if (translated.fullText == douay.fullText) identical++
        }
        assertTrue("Too many verses of the day still read as the Douay-Rheims", identical <= 3)
    }

    @Test
    fun testEveryDayOfTheYearShowsCPDVByDefaultAndKeepsDouayRheimsOnRequest() {
        val start = LocalDate.of(2026, 1, 1)
        for (offset in 0 until 366 * 2) {
            val day = start.plusDays(offset.toLong())
            val byDefault = LiturgicalVerseCatalog.verse(day)
            val translated = LiturgicalVerseCatalog.verse(day, translation = cpdv)
            val douay = LiturgicalVerseCatalog.verse(day, translation = BibleTranslation.DouayRheims)
            assertEquals(translated, byDefault)
            assertEquals(douay.reference, translated.reference)
            assertTrue(translated.homeExcerpt.isNotEmpty())
            assertTrue(translated.fullText.isNotEmpty())
            assertEquals(douay, LiturgicalVerseCatalog.verse(day, translation = BibleTranslation.Vulgate))
        }
    }

    // MARK: Text quality

    @Test
    fun testCPDVTextIsCleanAndQuotesBalance() {
        val texts = mutableListOf<String>()
        texts += CPDVScripture.mysteries.values.map { it.text }
        for (table in listOf(CPDVScripture.feastPassages, CPDVScripture.featured, CPDVScripture.daily)) {
            for (entry in table.values) {
                texts += entry.text
                entry.home?.let { texts += it }
            }
        }
        assertTrue(texts.size > 200)
        val leftovers = Regex("<|>|&[a-z]+;|\\[\\d|\\d+:\\d+")
        for (text in texts) {
            assertEquals(text.trim(), text)
            assertEquals(text, text.count { it == '“' }, text.count { it == '”' })
            assertFalse(text, text.contains("  "))
            assertFalse(text, text.contains("\""))
            assertTrue("ends mid-sentence: $text", text.last() in ".!?”’…")
            assertFalse("starts lower-case: $text", text.first().isLowerCase())
            assertFalse(text, leftovers.containsMatchIn(text))
        }
    }

    @Test
    fun testHomeExcerptsAreSentencesOfTheirFullText() {
        val merged = CPDVScripture.daily + CPDVScripture.featured
        for ((id, entry) in merged) {
            val home = entry.home ?: ""
            val words = home.split(" ")
            assertTrue(id, words.isNotEmpty())
            var rest = entry.text
            for (raw in words) {
                val word = raw.trim { !it.isLetterOrDigit() }
                if (word.isEmpty()) continue
                val at = rest.indexOf(word, ignoreCase = true)
                if (at < 0) {
                    throw AssertionError("$id: “$word” of the Home excerpt is not in the full text")
                }
                rest = rest.substring(at + word.length)
            }
        }
    }

    @Test
    fun testHomeDisplayShowsSpeechWithSingleMarksInsideTheOuterQuotes() {
        val verse = LiturgicalVerse.of(
            id = "x",
            text = "He said: “Hail.” … And she said: “Be it done.”",
            reference = "Luke 1",
            fullText = "Longer text",
            homeExcerpt = "He said: “Hail.” … And she said: “Be it done.”",
        )
        assertEquals("“He said: ‘Hail.’ … And she said: ‘Be it done.’…”", verse.homeDisplayExcerpt)
    }

    @Test
    fun testSpotChecks() {
        assertEquals(
            "And it happened that, as Elizabeth heard the greeting of Mary, the infant leaped in her womb, and Elizabeth was filled with the Holy Spirit. And she cried out with a loud voice and said: Blessed are you among women, and blessed is the fruit of your womb.",
            CPDVScripture.mystery("joyful-2"),
        )
        assertEquals(
            "The time has been fulfilled and the kingdom of God has drawn near. Repent and believe in the Gospel.",
            CPDVScripture.mystery("luminous-3"),
        )
        assertEquals("Why do you seek the living with the dead? He is not here, for he has risen.", CPDVScripture.mystery("glorious-1"))
        // Psalm 23 (modern) is Psalm 22 in the Vulgate numbering the CPDV uses.
        assertTrue(CPDVScripture.daily["v20"]!!.text.startsWith("A Psalm of David. The Lord directs me, and nothing will be lacking to me."))
        // Sirach 24:19-20 (modern) is Sirach 24:26-27 in the CPDV.
        val sirach = FeastScriptures.passages("holy-name-mary", cpdv).firstOrNull { it.citation == "Sirach 24:19-20" }
        assertTrue(sirach?.text ?: "nil", sirach?.text?.startsWith("Journey toward me, all you who desire me") == true)
    }

    // MARK: Default and saved choices

    @Test
    fun testPickerOrderAndLabels() {
        assertEquals(listOf(cpdv, BibleTranslation.DouayRheims, BibleTranslation.Vulgate), BibleTranslation.selectableCases)
        assertEquals(
            listOf("Catholic Public Domain Version", "Douay-Rheims (Challoner)", "Latin Vulgate"),
            BibleTranslation.selectableCases.map { it.title },
        )
        assertEquals(cpdv, BibleTranslation.DEFAULT)
        assertFalse(BibleTranslation.WebCatholic in BibleTranslation.selectableCases)
    }

    @Test
    fun testDefaultIsCPDV() {
        assertEquals(cpdv, RosaryConfig().translation)
        assertEquals(cpdv, RosaryConfig.default.translation)
    }

    @Test
    fun testFreshInstallGetsCPDVWithoutRecordingAUserChoice() {
        val prefs = InMemorySettingsPreferences()
        val settings = SettingsStore(prefs)
        assertEquals(cpdv, settings.current.rosaryConfig.translation)
        // Loading the default does not save a config as if the user had picked it.
        assertEquals(UserSettings(), prefs.load())
        assertEquals(cpdv, SettingsStore(prefs).current.rosaryConfig.translation)
    }

    @Test
    fun testSavedChoicesAreKept() {
        for (saved in listOf(BibleTranslation.DouayRheims, BibleTranslation.Vulgate, cpdv)) {
            val prefs = InMemorySettingsPreferences(
                app.rosaryguide.core.data.prefs.UserSettings(rosaryConfig = RosaryConfig(translation = saved)),
            )
            assertEquals(saved, SettingsStore(prefs).current.rosaryConfig.translation)
        }
        val partial = decodeRosaryConfig("""{"memorare":true}""")
        assertEquals(cpdv, partial.translation)
        assertTrue(partial.memorare)
        val unknown = decodeRosaryConfig("""{"translation":"kjv","memorare":true}""")
        assertEquals(cpdv, unknown.translation)
        assertTrue(unknown.memorare)
    }

    @Test
    fun testChoosingATranslationIsSavedAndSurvivesRelaunch() {
        for (choice in BibleTranslation.selectableCases) {
            val prefs = InMemorySettingsPreferences()
            val settings = SettingsStore(prefs)
            settings.setRosaryConfig(settings.current.rosaryConfig.copy(translation = choice))
            assertEquals(choice, SettingsStore(prefs).current.rosaryConfig.translation)
        }
    }

    @Test
    fun testLegacyValuesStillDecodeAndReadAsTheDefault() {
        for (token in listOf("webc", "rsv2ce")) {
            val stored = decodeRosaryConfig("""{"translation":"$token","memorare":true}""")
            assertEquals(BibleTranslation.WebCatholic, stored.translation)
            assertEquals(cpdv, stored.translation.resolved)
            assertTrue(stored.memorare)
            val mystery = MysteryCatalog.all.first { it.id == "joyful-1" }
            assertEquals(CPDVScripture.mystery("joyful-1"), MysteryScripture.excerpt(mystery, stored.translation))
            assertEquals(
                CPDVScripture.mystery("joyful-1"),
                MysteryScripture.display(mystery, stored.translation, PrayerLanguage.Latin),
            )
        }
        assertEquals("rsv2ce", BibleTranslation.WebCatholic.firestoreValue)
        assertEquals(cpdv, BibleTranslation.WebCatholic.resolved)
        assertEquals(cpdv, cpdv.resolved)
        assertEquals(BibleTranslation.DouayRheims, BibleTranslation.DouayRheims.resolved)
        assertEquals(BibleTranslation.Vulgate, BibleTranslation.Vulgate.resolved)
    }

    @Test
    fun testSavedDouayRheimsAndVulgateKeepTheirText() {
        val joyful = MysteryCatalog.all.first { it.id == "joyful-1" }
        assertTrue(MysteryScripture.excerpt(joyful, BibleTranslation.DouayRheims).startsWith("And in the sixth month, the angel Gabriel"))
        assertTrue(MysteryScripture.excerpt(joyful, BibleTranslation.Vulgate).startsWith("In mense autem sexto"))
        assertTrue(MysteryScripture.excerpt(joyful, cpdv).startsWith("Then, in the sixth month, the Angel Gabriel"))
    }

    @Test
    fun testFirestoreTokensAndDecoding() {
        assertEquals("cpdv", cpdv.firestoreValue)
        assertEquals(cpdv, RosaryConfig.fromFirestore(mapOf("translation" to "cpdv")).translation)
        assertEquals(BibleTranslation.DouayRheims, RosaryConfig.fromFirestore(mapOf("translation" to "douayRheims")).translation)
        assertEquals(BibleTranslation.Vulgate, RosaryConfig.fromFirestore(mapOf("translation" to "vulgate")).translation)
        assertEquals(BibleTranslation.WebCatholic, RosaryConfig.fromFirestore(mapOf("translation" to "rsv2ce")).translation)
        assertEquals(cpdv, RosaryConfig.fromFirestore(emptyMap()).translation)
        assertEquals(cpdv, RosaryConfig.fromFirestore(mapOf("translation" to "kjv")).translation)
        assertEquals("cpdv", RosaryConfig().firestoreData()["translation"])
        assertEquals("douayRheims", RosaryConfig(translation = BibleTranslation.DouayRheims).firestoreData()["translation"])
    }

    @Test
    fun testSyncedChoiceWinsOverFreshInstallDefault() {
        for (remoteChoice in listOf(BibleTranslation.DouayRheims, BibleTranslation.Vulgate)) {
            val settings = SettingsStore(InMemorySettingsPreferences())
            assertEquals(cpdv, settings.current.rosaryConfig.translation)
            val at = 1_790_000_000_000L
            val remote = SyncedPreferences(
                rosaryConfig = RosaryConfig(translation = remoteChoice),
                updatedAt = at,
                fieldUpdatedAt = mapOf("rosaryConfig" to at),
            )
            val merged = SyncedPreferences.merge(local = SyncedPreferences(), remote = remote, now = 1_800_000_000_000L)
            assertEquals(remoteChoice, merged.rosaryConfig?.translation)
            settings.applySynced { it.copy(rosaryConfig = merged.rosaryConfig ?: it.rosaryConfig) }
            assertEquals(remoteChoice, settings.current.rosaryConfig.translation)
        }
    }

    @Test
    fun testAccountWithoutAStoredConfigKeepsTheCPDVDefault() {
        val settings = SettingsStore(InMemorySettingsPreferences())
        val remote = SyncedPreferences(rosaryConfig = null, updatedAt = 1_790_000_000_000L)
        val merged = SyncedPreferences.merge(local = SyncedPreferences(), remote = remote, now = 1_800_000_000_000L)
        settings.applySynced { it.copy(rosaryConfig = merged.rosaryConfig ?: it.rosaryConfig) }
        assertEquals(cpdv, settings.current.rosaryConfig.translation)
    }

}
