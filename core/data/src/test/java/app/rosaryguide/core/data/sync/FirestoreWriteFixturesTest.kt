package app.rosaryguide.core.data.sync

import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.session.CompletedPrayerSession
import app.rosaryguide.core.data.session.IntentionCategory
import app.rosaryguide.core.data.session.OfferIntention
import app.rosaryguide.core.data.session.PrayerSession
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.model.AppIconOption
import app.rosaryguide.core.model.AppearancePreference
import app.rosaryguide.core.model.MysterySetKind
import app.rosaryguide.core.model.PrayerLanguage
import java.io.File
import java.time.ZoneId
import java.util.Date
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Writes every Firestore payload shape Android sends to `build/firestore-fixtures/android-writes.json`,
 * built by the app's own code (an [AccountSync] session plus the document builders' edge cases).
 * `firestore-tests/android-writes.test.js` replays them against the deployed rules in the
 * Firestore emulator. Timestamps are `{"__ts": epochMs}`; the replay turns them into Timestamps.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreWriteFixturesTest {
    private val zone = ZoneId.of("Australia/Perth")
    private val now = System.currentTimeMillis()
    private val day = 86_400_000L

    private data class Fixture(val name: String, val path: String, val data: Map<String, Any>, val expect: String = "allow")

    @Test
    fun writeAndroidPayloadFixtures() = runTest {
        val fixtures = mutableListOf<Fixture>()

        // 1. A real session: guest data adopted at sign-in, edits, a prayed Rosary, sync uploads.
        val remote = FakeAccountRemote()
        val settings = SettingsStore()
        val session = SessionStore(zone = zone, clock = { now })
        val sync = AccountSync(settings, session, InMemoryKeyValueStore(), remote, backgroundScope, clock = { now }, zone = zone)
        settings.setAppearance(AppearancePreference.Dark)
        settings.setLanguage(PrayerLanguage.Bilingual)
        settings.setDailyReminderMinutes(19 * 60 + 30)
        settings.setAppIcon(AppIconOption.Black)
        val a = session.addIntention("For Mum", note = "Her surgery on Friday", pin = true, suggestOn = listOf("Sorrowful", "glorious"))
        val b = session.addIntention("Peace in the world", category = IntentionCategory.World, emoji = null)
        session.start(MysterySetKind.Joyful, intentionIds = listOf(a.id, b.id), intentionTitles = listOf(a.title, b.title), nowEpochMs = now)
        session.complete(now)
        sync.configureSync("UID")
        runCurrent()
        settings.setFeastAlertsEnabled(true)
        session.start(MysterySetKind.Glorious, nowEpochMs = now)
        advanceTimeBy(10_000); runCurrent()
        remote.writes.forEachIndexed { i, (path, data) -> fixtures += Fixture("sync-write-$i ${path.substringAfterLast('/')}", path, data) }
        remote.docs.filterKeys { it.contains("/intentions/") }.forEach { (path, data) ->
            @Suppress("UNCHECKED_CAST")
            fixtures += Fixture("sync-intention ${path.substringAfterLast('/')}", path, data as Map<String, Any>)
        }

        // 2. Intention builder edge cases.
        val id = SyncIds.newId()
        fun intention(name: String, value: OfferIntention, expect: String = "allow") {
            fixtures += Fixture(name, "users/UID/intentions/${SyncIds.canonical(value.id)}", IntentionDocuments.firestoreData(value, now), expect)
        }
        intention("intention minimal", OfferIntention(id = id, title = "x", emoji = null, createdAtEpochMs = now))
        intention(
            "intention every field",
            OfferIntention(
                id = SyncIds.newId(), title = "T".repeat(400), note = "N".repeat(5000), category = IntentionCategory.Someone,
                emoji = "🙏🏽", sourceId = "pope-" + "p".repeat(200), isPinned = true, createdAtEpochMs = now - 400 * day,
                archivedAtEpochMs = now + 5 * day, expiresAtEpochMs = now + 30 * day, suggestOn = listOf("JOYFUL", "luminous", "nope", "joyful"),
                timesCarried = 250_000, lastCarriedAtEpochMs = now - day, updatedAtEpochMs = now,
            ),
        )
        intention("intention blank title", OfferIntention(id = SyncIds.newId(), title = "   ", createdAtEpochMs = 0L))
        intention("intention lower-case id is upper-cased", OfferIntention(id = java.util.UUID.randomUUID().toString(), title = "lc", createdAtEpochMs = now))
        // Documents the one rule a device can trip: a clock more than a day fast.
        intention(
            "intention device clock 2 days fast (expected refusal)",
            OfferIntention(id = SyncIds.newId(), title = "fast", createdAtEpochMs = now + 2 * day, updatedAtEpochMs = now + 2 * day),
            expect = "deny",
        )

        // 3. Preferences in every schema the fallback ladder can send.
        val prefs = sync.currentPreferences().stamped(now)
        SyncedPreferences.Schema.entries.forEach { schema ->
            fixtures += Fixture("preferences ${schema.name}", "users/UID/meta/preferences", prefs.firestoreData(schema))
        }
        fixtures += Fixture("preferences defaults", "users/UID/meta/preferences", SyncedPreferences().firestoreData())
        // Every enum value the app can hold, including the hidden legacy translation (written as rsv2ce).
        app.rosaryguide.core.model.BibleTranslation.entries.forEachIndexed { i, t ->
            val p = SyncedPreferences(
                appearance = AppearancePreference.entries[i % AppearancePreference.entries.size],
                prayerLanguage = PrayerLanguage.entries[i % PrayerLanguage.entries.size],
                rosaryLanguage = PrayerLanguage.entries[(i + 1) % PrayerLanguage.entries.size],
                textSize = app.rosaryguide.core.model.PrayerTextSize.entries[i % app.rosaryguide.core.model.PrayerTextSize.entries.size],
                appIcon = AppIconOption.entries[i % AppIconOption.entries.size],
                rosaryConfig = app.rosaryguide.core.model.RosaryConfig(translation = t, memorare = true, oSacrament = true),
                dailyReminderMinutes = 1439, feastAlertMinutes = 0,
            ).stamped(now)
            fixtures += Fixture("preferences translation ${t.name}", "users/UID/meta/preferences", p.firestoreData())
        }

        // 4. Progress in every schema, with a full session and rosaries.
        val ids = List(6) { SyncIds.newId().lowercase() }
        val progress = SyncedProgress(
            completedDays = (0 until 500).map { SyncedProgress.dayKey(now - it * day, zone) }.toSet() + "not-a-day",
            session = PrayerSession(
                mysterySet = MysterySetKind.Luminous, stepIndex = 900, startedAtEpochMs = now - 60_000, updatedAtEpochMs = now,
                includeSaintMichael = true, language = PrayerLanguage.Latin, intentionIds = ids,
                intentionTitles = ids.map { "Title ".repeat(40) }, intentionId = ids.first(), intentionTitle = "Q".repeat(300),
            ),
            sessionChangedAt = now,
            historyResetAt = now - 10 * day,
            rosaries = (0 until 3).map {
                CompletedPrayerSession(
                    mysterySet = MysterySetKind.Sorrowful, startedAtEpochMs = now - it * day - 1_200_000,
                    completedAtEpochMs = now - it * day, duration = 1_200.5, intentionIds = listOf(ids[0]), intentionTitles = listOf("x"),
                )
            },
        )
        SyncedProgress.Schema.entries.forEach { schema ->
            fixtures += Fixture("progress ${schema.name}", "users/UID/meta/progress", progress.firestoreData(schema, now, zone))
        }
        fixtures += Fixture("progress empty", "users/UID/meta/progress", SyncedProgress().firestoreData(SyncedProgress.Schema.Full, now, zone))

        assertTrue(fixtures.any { it.path.endsWith("/meta/preferences") } && fixtures.any { it.path.endsWith("/meta/progress") })
        val json = JsonArray(
            fixtures.map { f ->
                JsonObject(mapOf("name" to JsonPrimitive(f.name), "path" to JsonPrimitive(f.path), "expect" to JsonPrimitive(f.expect), "data" to encode(f.data, f.name)))
            },
        )
        val out = File("build/firestore-fixtures").apply { mkdirs() }
        File(out, "android-writes.json").writeText(json.toString())
    }

    private fun encode(value: Any?, where: String): JsonElement = when (value) {
        null -> JsonNull
        is Date -> JsonObject(mapOf("__ts" to JsonPrimitive(value.time)))
        is String -> JsonPrimitive(value)
        is Boolean -> JsonPrimitive(value)
        is Int -> JsonPrimitive(value)
        is Long -> JsonPrimitive(value)
        // Doubles are only allowed inside `rosaries` entries, whose contents the rules do not type.
        is Double -> if ("progress" in where || "sync-write" in where) JsonObject(mapOf("__double" to JsonPrimitive(value))) else fail("Double in $where").let { JsonNull }
        is Map<*, *> -> JsonObject(value.entries.associate { (k, v) -> k.toString() to encode(v, where) })
        is Collection<*> -> JsonArray(value.map { encode(it, where) })
        else -> fail("Unexpected ${value::class} in $where").let { JsonNull }
    }
}
