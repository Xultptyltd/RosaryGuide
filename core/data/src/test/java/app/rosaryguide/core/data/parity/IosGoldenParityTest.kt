package app.rosaryguide.core.data.parity

import app.rosaryguide.core.data.calendar.FeastAgenda
import app.rosaryguide.core.data.calendar.FeastMonthLayout
import app.rosaryguide.core.data.calendar.LiturgicalCalendar
import app.rosaryguide.core.data.calendar.MysteryCalendar
import app.rosaryguide.core.data.catalog.FeastCatalog
import app.rosaryguide.core.data.catalog.resolvedTagline
import app.rosaryguide.core.data.journey.JourneyDuration
import app.rosaryguide.core.data.notify.NotificationPlan
import app.rosaryguide.core.data.notify.ReminderCopy
import app.rosaryguide.core.data.sequence.RosaryHaptics
import app.rosaryguide.core.data.sequence.RosarySequenceBuilder
import app.rosaryguide.core.data.session.PrayerSession
import app.rosaryguide.core.model.BeadLocus
import app.rosaryguide.core.model.BibleTranslation
import app.rosaryguide.core.model.CountWords
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.RosaryConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Compares the Android logic with reference output produced by the iOS Swift sources
 * (see tools/ios-golden). Every line must match exactly.
 */
class IosGoldenParityTest {

    private fun golden(name: String): List<List<String>> {
        val stream = javaClass.classLoader!!.getResourceAsStream("ios-golden/$name")
            ?: error("missing golden $name")
        return stream.bufferedReader().readLines().filter { it.isNotEmpty() }.map { it.split('\t') }
    }

    private fun esc(s: String?): String =
        s?.replace("\\", "\\\\")?.replace("\n", "\\n")?.replace("\t", "\\t") ?: "nil"

    private fun raw(e: Enum<*>): String = e.name.replaceFirstChar { it.lowercase() }

    private fun ymd(d: LocalDate?): String = d?.toString() ?: "nil"

    /** Collects every mismatch so one run reports them all. */
    private class Diff(val name: String) {
        val lines = mutableListOf<String>()
        fun check(key: String, expected: String, actual: String) {
            if (expected != actual) lines += "$key\n   iOS: $expected\n   And: $actual"
        }
        fun assertEmpty() {
            if (lines.isNotEmpty()) {
                throw AssertionError("$name: ${lines.size} mismatches\n" + lines.take(40).joinToString("\n"))
            }
        }
    }

    @Test
    fun liturgicalYears() {
        val diff = Diff("liturgical-years")
        val L = LiturgicalCalendar
        for (row in golden("liturgical-years.tsv")) {
            val y = row[0].toInt()
            val actual = listOf(
                row[0], ymd(L.easter(y)), ymd(L.ashWednesday(y)), ymd(L.holyThursday(y)), ymd(L.pentecost(y)),
                ymd(L.sacredHeart(y)), ymd(L.firstSundayOfAdvent(y)), ymd(L.epiphany(y)), ymd(L.baptismOfTheLord(y)),
                ymd(L.holyFamily(y)), ymd(L.annunciation(y)), ymd(L.saintJoseph(y)), ymd(L.immaculateConception(y)),
                ymd(L.mondayAfterDivineMercy(y)),
            )
            diff.check("year $y", row.joinToString("\t"), actual.joinToString("\t"))
        }
        diff.assertEmpty()
    }

    @Test
    fun mysteryDays() {
        val diff = Diff("mystery-days")
        for (row in golden("mystery-days.tsv")) {
            val d = LocalDate.parse(row[0])
            val a = MysteryCalendar.assignment(d)
            val line = a.feastLine
            val actual = listOf(
                row[0], raw(a.season), raw(a.set), a.feast?.feast?.id ?: "nil",
                a.seasonalSunday?.let { "${raw(it.set)}|${it.occasion}" } ?: "nil",
                a.feastSuggestion?.let { raw(it) } ?: "nil", raw(a.defaultSet(false)), raw(a.defaultSet(true)),
                raw(a.pickerDotSet), esc(line?.lead), esc(line?.setName), esc(line?.tail),
                FeastCatalog.feasts(d).joinToString(",") { it.feast.id },
            )
            diff.check(row[0], row.joinToString("\t"), actual.joinToString("\t"))
        }
        diff.assertEmpty()
    }

    @Test
    fun datedFeasts() {
        val diff = Diff("feasts-dated")
        val byYear = golden("feasts-dated.tsv").groupBy { it[0].toInt() }
        for ((year, rows) in byYear) {
            val actual = FeastCatalog.dated(year).map { f ->
                listOf(
                    year.toString(), f.feast.id, ymd(f.date), raw(f.feast.rank), if (f.feast.isMarian) "1" else "0",
                    f.feast.suggestedMysterySet?.let { raw(it) } ?: "nil", if (f.feast.recommendsOnHome) "1" else "0",
                    esc(f.feast.shortTitle), esc(f.feast.resolvedTagline), esc(f.feast.name.english),
                ).joinToString("\t")
            }
            val expected = rows.map { it.joinToString("\t") }
            for (i in 0 until maxOf(expected.size, actual.size)) {
                diff.check("$year #$i", expected.getOrElse(i) { "-" }, actual.getOrElse(i) { "-" })
            }
        }
        diff.assertEmpty()
    }

    @Test
    fun upcomingFeasts() {
        val diff = Diff("feasts-upcoming")
        for (row in golden("feasts-upcoming.tsv")) {
            val from = LocalDate.parse(row[0])
            val actual = FeastCatalog.upcoming(from, 12).joinToString(",") { "${it.feast.id}@${it.date}" }
            diff.check(row[0], row.getOrElse(1) { "" }, actual)
        }
        diff.assertEmpty()
    }

    @Test
    fun feastSearch() {
        val diff = Diff("feasts-search")
        for (row in golden("feasts-search.tsv")) {
            val from = LocalDate.parse(row[0])
            val actual = FeastCatalog.searchResults(row[1], from).joinToString(",") { "${it.feast.id}@${it.date}" }
            diff.check("${row[0]} '${row[1]}'", row.getOrElse(2) { "" }, actual)
        }
        diff.assertEmpty()
    }

    @Test
    fun weekStrips() {
        val diff = Diff("week-strips")
        for (row in golden("week-strips.tsv")) {
            val actual = MysteryCalendar.week(LocalDate.parse(row[1]), row[0].toInt())
                .joinToString(",") { "${it.first}=${raw(it.second.set)}" }
            diff.check("${row[0]} ${row[1]}", row[2], actual)
        }
        diff.assertEmpty()
    }

    @Test
    fun feastAgendaAndMonthLayout() {
        val diff = Diff("feast-agenda")
        val items = FeastCatalog.dated(2026) + FeastCatalog.dated(2027) + FeastCatalog.dated(2028)
        for (row in golden("feast-agenda.tsv")) {
            val agenda = FeastAgenda.of(items, LocalDate.parse(row[1]), LocalDate.of(2026, 11, 30), row[0].toInt())
            val actual = agenda.sections.joinToString(" | ") { s ->
                s.title + ":" + s.items.joinToString(",") { "${it.feast.id}@${it.date}" }
            }
            diff.check("${row[0]} ${row[1]}", row.getOrElse(2) { "" }, actual)
        }
        for (row in golden("feast-month-layout.tsv")) {
            val month = LocalDate.parse(row[1] + "-10")
            val actual = FeastMonthLayout.of(month, row[0].toInt()).cells
                .joinToString(",") { it?.dayOfMonth?.toString() ?: "-" }
            diff.check("layout ${row[0]} ${row[1]}", row[2], actual)
        }
        diff.assertEmpty()
    }

    @Test
    fun notificationCopyAndFeastSchedule() {
        val diff = Diff("notifications")
        val zone = ZoneId.of("Australia/Perth")
        for (row in golden("notifications.tsv")) {
            when (row[0]) {
                "phrase" -> {
                    val feast = FeastCatalog.all.first { it.id == row[1] }
                    diff.check("phrase ${row[1]}", row[2], esc(ReminderCopy.feastPhrase(feast)))
                }
                "daily" -> {
                    val day = LocalDate.parse(row[1])
                    diff.check("daily ${row[1]}", row[3], esc(ReminderCopy.dailyBody(row[2].toInt(), day)))
                }
                "feast" -> {
                    val (datePart, timePart) = row[1].split("T")
                    val (h, m) = timePart.split(":").map { it.toInt() }
                    val now = LocalDate.parse(datePart).atTime(h, m)
                    val minutes = row[2].toInt()
                    val plan = NotificationPlan.build(
                        NotificationPlan.Settings(false, 0, true, minutes, quotesEnabled = false), now, zone,
                    )
                    val actual = plan.joinToString(";;") {
                        val d = LocalDate.parse(it.dayKey)
                        "rosary.feast.${d.year}-${d.monthValue}-${d.dayOfMonth}|${esc(it.body)}"
                    }
                    diff.check("feast ${row[1]} $minutes", row.getOrElse(3) { "" }, actual)
                }
            }
        }
        diff.assertEmpty()
    }

    private fun bead(b: BeadLocus?): String = when (b) {
        null -> "nil"
        BeadLocus.Crucifix -> "crucifix"
        BeadLocus.OpeningOurFather -> "openingOurFather"
        is BeadLocus.OpeningHail -> "openingHail${b.n}"
        BeadLocus.OpeningGlory -> "openingGlory"
        is BeadLocus.DecadeOurFather -> "decadeOurFather${b.decade}"
        is BeadLocus.DecadeHail -> "decadeHail${b.decade}.${b.hail}"
        is BeadLocus.DecadeGlory -> "decadeGlory${b.decade}"
        is BeadLocus.DecadeFatima -> "decadeFatima${b.decade}"
        BeadLocus.Closing -> "closing"
    }

    private fun config(key: String): RosaryConfig {
        val (t, flags) = key.split(",")
        return RosaryConfig(
            translation = BibleTranslation.fromStoredValue(t)!!,
            fatimaPrayer = flags[0] == '1', oSacrament = flags[1] == '1', closingPrayers = flags[2] == '1',
            memorare = flags[3] == '1', saintMichael = flags[4] == '1',
        )
    }

    private fun set(raw: String): MysterySetKind = MysterySetKind.entries.first { raw(it) == raw }

    @Test
    fun sequenceStructure() {
        val diff = Diff("sequence-structure")
        val grouped = golden("sequence-structure.tsv").groupBy { it[0] to it[1] }
        for ((key, rows) in grouped) {
            val steps = RosarySequenceBuilder.build(set(key.first), config(key.second))
            val actual = steps.map { s ->
                listOf(
                    key.first, key.second, s.id.toString(), raw(s.kind), s.stage.ordinal.toString(),
                    s.decadeNumber?.toString() ?: "nil", s.hailMaryNumber?.toString() ?: "nil", bead(s.bead),
                    raw(s.haptic), if (s.closesDecade) "1" else "0", if (s.isLastPrayer) "1" else "0",
                ).joinToString("\t")
            }
            val expected = rows.map { it.joinToString("\t") }
            for (i in 0 until maxOf(expected.size, actual.size)) {
                diff.check("$key #$i", expected.getOrElse(i) { "-" }, actual.getOrElse(i) { "-" })
            }
        }
        diff.assertEmpty()
    }

    @Test
    fun sequenceContent() {
        val diff = Diff("sequence-content")
        val grouped = golden("sequence-content.tsv").groupBy { it[0] to it[1] }
        for ((key, rows) in grouped) {
            val cfg = RosaryConfig(
                translation = BibleTranslation.fromStoredValue(key.second)!!,
                oSacrament = true, memorare = true, saintMichael = true,
            )
            val steps = RosarySequenceBuilder.build(set(key.first), cfg)
            val actual = steps.map { s ->
                listOf(
                    key.first, key.second, s.id.toString(), esc(s.title.english), esc(s.title.latin),
                    esc(s.body.english), esc(s.body.latin), esc(s.subtitle?.english), esc(s.subtitle?.latin),
                    esc(s.intention?.english), esc(s.scriptureReference), esc(s.mystery?.id),
                ).joinToString("\t")
            }
            val expected = rows.map { it.joinToString("\t") }
            for (i in 0 until maxOf(expected.size, actual.size)) {
                diff.check("$key #$i", expected.getOrElse(i) { "-" }, actual.getOrElse(i) { "-" })
            }
        }
        diff.assertEmpty()
    }

    @Test
    fun sequenceRemap() {
        val diff = Diff("sequence-remap")
        for (row in golden("sequence-remap.tsv")) {
            val old = RosarySequenceBuilder.build(MysterySetKind.Joyful, config(row[0]))
            val new = RosarySequenceBuilder.build(MysterySetKind.Joyful, config(row[1]))
            val actual = old.indices.joinToString(",") { RosarySequenceBuilder.remap(it, old, new).toString() }
            diff.check("${row[0]} -> ${row[1]}", row[2], actual)
        }
        diff.assertEmpty()
    }

    @Test
    fun hapticArrivals() {
        val diff = Diff("haptics")
        for (row in golden("haptics.tsv")) {
            val steps = RosarySequenceBuilder.build(MysterySetKind.Sorrowful, config(row[0]))
            val to = steps[row[2].toInt()]
            val from = if (row[1] == "nil") null else steps[row[1].toInt()]
            val celebrated = if (row[4] == "1") setOf(1, 2, 3, 4, 5) else emptySet()
            val r = RosaryHaptics.arrival(to, from, row[3] == "1", celebrated)
            diff.check(row.take(5).joinToString(" "), "${row[5]} ${row[6]}", "${raw(r.kind)} ${r.celebratedDecade ?: "nil"}")
        }
        diff.assertEmpty()
    }

    @Test
    fun stepLabels() {
        val diff = Diff("step-labels")
        for (row in golden("step-labels.tsv")) {
            val setKind = set(row[0])
            val step = RosarySequenceBuilder.build(setKind).first { it.id == row[1].toInt() }
            val session = PrayerSession(
                mysterySet = setKind, stepIndex = step.id, startedAtEpochMs = 0, updatedAtEpochMs = 0,
            )
            // iOS nextLabel says "Continue" on mystery plates but PrayView shows "Next"; Android
            // folds that remap into nextLabel, so compare the label the screen shows.
            val expectedNext = if (step.isPlate && row[3] == "Continue") "Next" else row[3]
            diff.check(
                "${row[0]} ${row[1]}",
                listOf(row[2], expectedNext, row[4], row[5]).joinToString(" / "),
                listOf(esc(step.progressLabel), esc(step.nextLabel), esc(session.continueCTATitle()), esc(step.stage.label))
                    .joinToString(" / "),
            )
        }
        diff.assertEmpty()
    }

    @Test
    fun durationsAndCounts() {
        val diff = Diff("durations")
        for (row in golden("durations.tsv")) {
            when (row[0]) {
                "text" -> diff.check("text ${row[1]}", row[2], JourneyDuration.text(row[1].toDouble()))
                "reliable" -> {
                    val v = when (row[1]) { "inf" -> Double.POSITIVE_INFINITY; "nan" -> Double.NaN; else -> row[1].toDouble() }
                    val r = JourneyDuration.reliable(v)?.toString() ?: "nil"
                    diff.check("reliable ${row[1]}", "${row[2]} ${row[3]}", "$r ${JourneyDuration.dayTotal(v)}")
                }
                "count" -> diff.check(
                    "count ${row[1]}", "${row[2]} / ${row[3]}",
                    "${CountWords.sentenceStart(row[1].toInt())} / ${CountWords.rosariesOfferedThisWeek(row[1].toInt())}",
                )
            }
        }
        diff.assertEmpty()
    }

    /** Home rail / mystery sheet, Feasts related prayers and How to Pray follow the prayer language. */
    @Test
    fun languageDependentText() {
        val diff = Diff("language-text")
        val langs = app.rosaryguide.core.model.PrayerLanguage.entries.associateBy { raw(it) }
        val mysteries = app.rosaryguide.core.data.catalog.MysteryCatalog.all.associateBy { it.id }
        val translations = BibleTranslation.entries.associateBy { it.rawValue }
        for (row in golden("language-text.tsv")) {
            val lang = langs.getValue(row[1])
            when (row[0]) {
                "set" -> diff.check(row.joinToString(" ").take(60), row[3], esc(set(row[2]).titleText.primary(lang)))
                "mystery" -> {
                    val m = mysteries.getValue(row[2])
                    diff.check("title ${row[1]} ${row[2]}", row[3], esc(m.title.primary(lang)))
                    diff.check("fruit ${row[1]} ${row[2]}", row[4], esc(m.fruit.primary(lang)))
                }
                "scripture" -> diff.check(
                    "scripture ${row[1]} ${row[2]} ${row[3]}", row[4],
                    esc(app.rosaryguide.core.data.catalog.MysteryScripture.display(
                        mysteries.getValue(row[2]), translations.getValue(row[3]), lang,
                    )),
                )
                "feast-prayer" -> {
                    val prayer = app.rosaryguide.core.data.catalog.FeastNarratives.narrative(row[2])
                        ?.relatedPrayers?.firstOrNull { it.id == row[3] }
                    if (prayer == null) {
                        diff.check("feast-prayer ${row[2]} ${row[3]}", "present", "missing")
                    } else {
                        diff.check("feast-prayer ${row[1]} ${row[2]} ${row[3]}", row[4], esc(prayer.text(lang)))
                        diff.check("feast-latin ${row[1]} ${row[2]} ${row[3]}", row[5], esc(prayer.secondaryLatin(lang)))
                    }
                }
                "howto-intro" -> diff.check("howto-intro ${row[1]}", row[2],
                    esc(app.rosaryguide.core.data.catalog.HowToPrayContent.introduction.primary(lang)))
                "howto-step" -> {
                    val step = app.rosaryguide.core.data.catalog.HowToPrayContent.steps.first { it.id.toString() == row[2] }
                    diff.check("howto-step ${row[1]} ${row[2]}", row[3], esc(step.title.primary(lang)))
                }
            }
        }
        diff.assertEmpty()
    }
}
