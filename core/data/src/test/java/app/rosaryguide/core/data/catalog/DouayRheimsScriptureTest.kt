package app.rosaryguide.core.data.catalog

import app.rosaryguide.core.model.BibleTranslation
import app.rosaryguide.core.model.RosaryConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The English scripture in the catalogs is the Douay-Rheims Bible, Challoner
 * revision (public domain). Ports iOS `DouayRheimsScriptureTests` and diffs
 * every Android English excerpt against the iOS source in test resources.
 */
class DouayRheimsScriptureTest {

    /** Phrases distinctive of the previous World English Bible (Catholic) text. */
    private val previousTranslationPhrases = listOf(
        "feeding trough",
        "highly favored",
        "He isn’t here",
        "pledged to be married",
        "Now in the sixth month, the angel Gabriel was sent from God",
        "Behold, the servant of the Lord; let it be done to me according to your word",
        "World English",
        "I shall lack nothing",
        "Be still, and know",
        "Rejoice, you highly",
    )

    private fun allScripture(): List<String> {
        val texts = MysteryCatalog.all.map { it.scriptureExcerpt.english }.toMutableList()
        for (id in FeastScriptures.coveredIds) {
            texts += FeastScriptures.passages(id, BibleTranslation.DouayRheims).map { it.text }
        }
        val start = LocalDate.of(2026, 1, 1)
        for (offset in 0 until 366 * 2) {
            val day = start.plusDays(offset.toLong())
            val verse = LiturgicalVerseCatalog.verse(day, translation = BibleTranslation.DouayRheims)
            texts += listOf(verse.homeExcerpt, verse.fullText)
        }
        return texts
    }

    @Test
    fun testNoPreviousTranslationWording() {
        for (text in allScripture()) {
            for (phrase in previousTranslationPhrases) {
                assertFalse("$phrase: $text", text.contains(phrase, ignoreCase = true))
            }
        }
    }

    @Test
    fun testScriptureIsDouayRheims() {
        val joyful = MysteryCatalog.all.first { it.id == "joyful-1" }
        assertTrue(joyful.scriptureExcerpt.english.startsWith("And in the sixth month, the angel Gabriel was sent from God"))
        // The default is now the Catholic Public Domain Version (see CPDVScriptureTest).
        assertEquals(BibleTranslation.Cpdv, RosaryConfig().translation)
        assertEquals(
            listOf(BibleTranslation.Cpdv, BibleTranslation.DouayRheims, BibleTranslation.Vulgate),
            BibleTranslation.selectableCases,
        )
        val resurrection = MysteryCatalog.all.first { it.id == "glorious-1" }
        assertEquals("Luke 24:5-6", resurrection.scriptureReference)
        assertEquals("Why seek you the living with the dead? He is not here, but is risen.", resurrection.scriptureExcerpt.english)
        val annunciation = FeastScriptures.passages("annunciation").joinToString("") { it.text }
        assertTrue(annunciation, annunciation.contains("Behold the handmaid of the Lord; be it done to me according to thy word."))
        for (text in allScripture()) {
            assertTrue(text.isNotEmpty())
            assertEquals(text, text.count { it == '“' }, text.count { it == '”' })
        }
    }

    @Test
    fun testLegacyStoredValuesStillDecodeAsWebCatholic() {
        assertEquals(BibleTranslation.WebCatholic, BibleTranslation.fromStoredValue("webc"))
        assertEquals(BibleTranslation.WebCatholic, BibleTranslation.fromStoredValue("rsv2ce"))
        assertEquals(BibleTranslation.DouayRheims, BibleTranslation.fromStoredValue("douayRheims"))
        assertEquals(null, BibleTranslation.fromStoredValue("kjv"))
        assertEquals("rsv2ce", BibleTranslation.WebCatholic.firestoreValue)
        assertEquals("douayRheims", BibleTranslation.DouayRheims.firestoreValue)
    }

    @Test
    fun testEveryEnglishExcerptMatchesIosSource() {
        val mysterySrc = swift("MysteryCatalog.swift")
        val feastSrc = swift("FeastScriptures.swift")
        val verseSrc = swift("LiturgicalVerseCatalog.swift")
        val diffs = mutableListOf<String>()

        val iosMysteries = IosSwiftCatalogs.mysteryExcerpts(mysterySrc)
        val iosDouayMap = IosSwiftCatalogs.stringMap(mysterySrc, "static let douayRheims")
        assertEquals("iOS mystery count", 20, iosMysteries.size)
        for (mystery in MysteryCatalog.all) {
            val ios = iosMysteries[mystery.id] ?: error("missing iOS mystery ${mystery.id}")
            if (mystery.scriptureExcerpt.english != ios) {
                diffs += "mystery ${mystery.id} english"
            }
            val mapped = MysteryScripture.douayRheims[mystery.id]
            if (mapped != iosDouayMap[mystery.id]) {
                diffs += "mystery ${mystery.id} douayRheims map"
            }
        }

        val iosFeasts = IosSwiftCatalogs.feastPassages(feastSrc)
        val androidPassageCount = FeastScriptures.coveredIds.sumOf { FeastScriptures.passages(it).size }
        assertEquals("iOS feast passage count", androidPassageCount, iosFeasts.size)
        val androidIds = FeastScriptures.coveredIds.flatMap { FeastScriptures.passages(it) }.map { it.id }.toSet()
        if (androidIds != iosFeasts.keys) {
            diffs += "feast ids android-only ${androidIds - iosFeasts.keys} ios-only ${iosFeasts.keys - androidIds}"
        }
        for ((id, excerpt) in iosFeasts) {
            val android = FeastScriptures.coveredIds.asSequence()
                .flatMap { FeastScriptures.passages(it) }
                .firstOrNull { it.id == id }
            if (android == null) {
                diffs += "missing feast $id"
            } else if (android.text != excerpt) {
                diffs += "feast $id"
            }
        }

        val iosDaily = IosSwiftCatalogs.dailyVerses(verseSrc)
        assertEquals("daily verse count", iosDaily.size, LiturgicalVerseCatalog.dailyVerseCount)
        val androidFull = LiturgicalVerseCatalog.dailyFullTexts()
        val androidHome = LiturgicalVerseCatalog.dailyHomeExcerpts()
        for (i in iosDaily.indices) {
            val (full, excerpt) = iosDaily[i]
            if (androidFull[i] != full) diffs += "daily[$i] full"
            val expectedHome = excerpt ?: LiturgicalVerse.firstSentence(full)
            if (androidHome[i] != expectedHome) diffs += "daily[$i] excerpt"
        }

        val iosFeastVerses = IosSwiftCatalogs.byFeastVerses(verseSrc)
        if (iosFeastVerses.keys != LiturgicalVerseCatalog.curatedFeastIds) {
            diffs += "curated feast ids ${iosFeastVerses.keys.sorted()} vs ${LiturgicalVerseCatalog.curatedFeastIds.sorted()}"
        }
        for ((id, pair) in iosFeastVerses) {
            val verse = LiturgicalVerseCatalog.curatedVerse(id)
            if (verse == null) {
                diffs += "missing curated $id"
                continue
            }
            val (text, home) = pair
            if (verse.fullText != text) diffs += "curated $id text"
            val expectedHome = home ?: LiturgicalVerse.firstSentence(text)
            if (verse.homeExcerpt != expectedHome) diffs += "curated $id homeExcerpt"
        }

        if (diffs.isNotEmpty()) {
            throw AssertionError("English excerpts differ from iOS source (${diffs.size}):\n" + diffs.take(40).joinToString("\n"))
        }
    }

    @Test
    fun testEveryCpdvExcerptMatchesIosSource() {
        val cpdvSrc = swift("CPDVScripture.swift")
        val diffs = mutableListOf<String>()
        val tables = listOf(
            "mysteries" to CPDVScripture.mysteries,
            "feastPassages" to CPDVScripture.feastPassages,
            "featured" to CPDVScripture.featured,
            "daily" to CPDVScripture.daily,
        )
        for ((marker, android) in tables) {
            val ios = IosSwiftCatalogs.cpdvTable(cpdvSrc, "static let ${marker}:")
            if (ios.keys != android.keys) {
                diffs += "$marker ids android-only ${android.keys - ios.keys} ios-only ${ios.keys - android.keys}"
            }
            for ((id, entry) in ios) {
                val ours = android[id] ?: continue
                if (ours.text != entry.first) diffs += "$marker $id text"
                if (ours.home != entry.second) diffs += "$marker $id home"
            }
        }
        // Displayed CPDV text through the translation-aware catalogs.
        for (mystery in MysteryCatalog.all) {
            val ios = IosSwiftCatalogs.cpdvTable(cpdvSrc, "static let mysteries:")[mystery.id]?.first
            if (MysteryScripture.excerpt(mystery, BibleTranslation.Cpdv) != ios) diffs += "displayed mystery ${mystery.id}"
        }
        for (id in FeastScriptures.coveredIds) {
            val cpdv = FeastScriptures.passages(id, BibleTranslation.Cpdv)
            for (passage in cpdv) {
                val ios = IosSwiftCatalogs.cpdvTable(cpdvSrc, "static let feastPassages:")[passage.id] ?: continue
                if (passage.text != ios.first) diffs += "displayed feast ${passage.id}"
            }
        }
        if (diffs.isNotEmpty()) {
            throw AssertionError("CPDV excerpts differ from iOS source (${diffs.size}):\n" + diffs.take(40).joinToString("\n"))
        }
    }

    private fun swift(name: String): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("ios-golden/$name")
            ?: error("missing iOS source ios-golden/$name")
        return stream.bufferedReader().readText()
    }
}

/** Minimal Swift catalog parser for public-domain scripture string literals. */
private object IosSwiftCatalogs {
    /** iOS `CPDVScripture` table: `"id": e("text", "home" | nil)`. */
    fun cpdvTable(source: String, marker: String): Map<String, Pair<String, String?>> {
        val start = source.indexOf(marker)
        check(start >= 0) { "missing $marker" }
        val open = source.indexOf('[', source.indexOf('=', start))
        val end = matchDelimited(source, open)
        val block = source.substring(open, end + 1)
        val out = mutableMapOf<String, Pair<String, String?>>()
        var j = 0
        while (true) {
            val keyAt = Regex("\"([^\"]+)\":\\s*e\\(").find(block, j) ?: break
            val id = keyAt.groupValues[1]
            var p = skip(block, keyAt.range.last + 1)
            val (text, n1) = readString(block, p)
            p = skip(block, n1)
            if (p < block.length && block[p] == ',') p = skip(block, p + 1)
            var home: String? = null
            if (p < block.length && block[p] == '"') {
                val (h, n2) = readString(block, p)
                home = h
                p = n2
            }
            out[id] = text to home
            j = p
        }
        return out
    }

    fun mysteryExcerpts(source: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        var i = 0
        while (true) {
            val idx = source.indexOf("item(\"", i)
            if (idx < 0) break
            val idEnd = source.indexOf('"', idx + 6)
            val id = source.substring(idx + 6, idEnd)
            val strings = mutableListOf<String>()
            var j = idEnd + 1
            while (strings.size < 7 && j < source.length) {
                j = skip(source, j)
                if (j < source.length && source[j] == '"') {
                    val (s, n) = readString(source, j)
                    strings += s
                    j = n
                } else {
                    j++
                }
            }
            out[id] = strings[4]
            i = j
        }
        return out
    }

    fun stringMap(source: String, marker: String): Map<String, String> {
        val start = source.indexOf(marker)
        val eq = source.indexOf('=', start)
        val open = source.indexOf('[', eq)
        val end = matchDelimited(source, open)
        val block = source.substring(open, end + 1)
        val out = mutableMapOf<String, String>()
        var j = 0
        while (true) {
            val keyAt = Regex("\"([^\"]+)\":\\s*").find(block, j) ?: break
            val key = keyAt.groupValues[1]
            var p = skip(block, keyAt.range.last + 1)
            val (value, n) = readString(block, p)
            out[key] = value
            j = n
        }
        return out
    }

    fun feastPassages(source: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        var j = 0
        while (true) {
            val m = Regex("""\bp\("([^"]+)"\s*,""").find(source, j) ?: break
            val id = m.groupValues[1]
            var p = skip(source, m.range.last + 1)
            val (_, n1) = readString(source, p)
            p = skip(source, n1)
            if (p < source.length && source[p] == ',') p = skip(source, p + 1)
            val (_, n2) = readString(source, p)
            p = skip(source, n2)
            if (p < source.length && source[p] == ',') p = skip(source, p + 1)
            val (excerpt, n3) = readString(source, p)
            out[id] = excerpt
            j = n3
        }
        return out
    }

    fun dailyVerses(source: String): List<Pair<String, String?>> {
        val start = source.indexOf("private static let dailyVerses")
        val eq = source.indexOf('=', start)
        val open = source.indexOf('[', eq)
        val end = matchDelimited(source, open)
        val block = source.substring(open + 1, end)
        val out = mutableListOf<Pair<String, String?>>()
        var j = 0
        while (true) {
            j = skip(block, j)
            if (j >= block.length) break
            if (block[j] == ',') { j++; continue }
            if (block[j] != '(') break
            j = skip(block, j + 1)
            val (_, nId) = readString(block, j)
            j = skip(block, nId)
            if (block[j] == ',') j = skip(block, j + 1)
            val (_, nRef) = readString(block, j)
            j = skip(block, nRef)
            if (block[j] == ',') j = skip(block, j + 1)
            val (full, nFull) = readString(block, j)
            j = skip(block, nFull)
            if (block[j] == ',') j = skip(block, j + 1)
            val excerpt: String?
            if (block.startsWith("nil", j)) {
                excerpt = null
                j += 3
            } else {
                val read = readString(block, j)
                excerpt = read.first
                j = read.second
            }
            out += full to excerpt
            j = skip(block, j)
            if (j < block.length && block[j] == ')') j++
        }
        return out
    }

    fun byFeastVerses(source: String): Map<String, Pair<String, String?>> {
        val start = source.indexOf("private static let byFeastId")
        val eq = source.indexOf('=', start)
        val open = source.indexOf('[', eq)
        val end = matchDelimited(source, open)
        val block = source.substring(open, end + 1)
        val out = mutableMapOf<String, Pair<String, String?>>()
        var j = 0
        while (true) {
            val m = Regex("\"([^\"]+)\":\\s*LiturgicalVerse\\(").find(block, j) ?: break
            val id = m.groupValues[1]
            val (fields, n) = readLabeled(block, m.range.last - "LiturgicalVerse(".length + 1)
            val text = fields.getValue("text")
            out[id] = text to fields["homeExcerpt"]
            j = n
        }
        return out
    }

    private fun readLabeled(source: String, start: Int): Pair<Map<String, String>, Int> {
        var i = source.indexOf('(', start) + 1
        val fields = mutableMapOf<String, String>()
        while (true) {
            i = skip(source, i)
            if (source[i] == ')') return fields to (i + 1)
            val colon = source.indexOf(':', i)
            val label = source.substring(i, colon).trim()
            i = skip(source, colon + 1)
            if (source.startsWith("nil", i)) {
                i += 3
            } else {
                val (value, n) = readString(source, i)
                fields[label] = value
                i = n
            }
            i = skip(source, i)
            if (i < source.length && source[i] == ',') i++
        }
    }

    private fun skip(s: String, start: Int): Int {
        var i = start
        while (i < s.length) {
            when {
                s[i].isWhitespace() -> i++
                s.startsWith("//", i) -> {
                    i = s.indexOf('\n', i).let { if (it < 0) s.length else it + 1 }
                }
                s.startsWith("/*", i) -> {
                    i = s.indexOf("*/", i + 2).let { if (it < 0) s.length else it + 2 }
                }
                else -> return i
            }
        }
        return i
    }

    private fun readString(s: String, start: Int): Pair<String, Int> {
        require(s[start] == '"') { "expected quote at ${s.substring(start, minOf(s.length, start + 20))}" }
        val out = StringBuilder()
        var i = start + 1
        while (i < s.length) {
            val c = s[i]
            if (c == '\\') {
                val n = s[i + 1]
                out.append(
                    when (n) {
                        'n' -> '\n'
                        't' -> '\t'
                        'r' -> '\r'
                        '"' -> '"'
                        '\'' -> '\''
                        '\\' -> '\\'
                        else -> n
                    },
                )
                i += 2
                continue
            }
            if (c == '"') return out.toString() to (i + 1)
            out.append(c)
            i++
        }
        error("unterminated string")
    }

    private fun matchDelimited(s: String, open: Int): Int {
        val openCh = s[open]
        val closeCh = if (openCh == '[') ']' else '}'
        var depth = 0
        var k = open
        while (k < s.length) {
            when {
                s[k] == '"' -> k = readString(s, k).second
                s[k] == openCh -> { depth++; k++ }
                s[k] == closeCh -> {
                    depth--
                    if (depth == 0) return k
                    k++
                }
                else -> k++
            }
        }
        error("unbalanced")
    }
}
