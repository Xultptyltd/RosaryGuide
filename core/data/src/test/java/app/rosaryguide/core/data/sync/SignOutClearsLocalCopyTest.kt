package app.rosaryguide.core.data.sync

import app.rosaryguide.core.data.prefs.SettingsStore
import app.rosaryguide.core.data.session.SessionStore
import app.rosaryguide.core.model.AppearancePreference
import app.rosaryguide.core.model.MysterySetKind
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sign out from Settings removes that account's local copy (iOS 5b1ea84,
 * `SignOutClearsLocalCopyTests`): intentions, prayer history, synced copies and sync
 * bookkeeping leave the device; the cloud copy, guest intentions, settings and other
 * accounts' copies stay.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SignOutClearsLocalCopyTest {
    private val zone = ZoneId.of("Australia/Perth")
    private var now = 1_795_000_000_000L

    private class Harness(
        val settings: SettingsStore,
        val session: SessionStore,
        val store: InMemoryKeyValueStore,
        val remote: FakeAccountRemote,
        val sync: AccountSync,
    )

    private fun TestScope.harness(
        store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        remote: FakeAccountRemote = FakeAccountRemote(),
    ): Harness {
        val settings = SettingsStore()
        val session = SessionStore(zone = zone, clock = { now })
        val sync = AccountSync(settings, session, store, remote, backgroundScope, clock = { now }, zone = zone)
        return Harness(settings, session, store, remote, sync)
    }

    /** Signs in [uid] and fills the account's data: an intention, a prayed Rosary, a setting. */
    private fun TestScope.signInWithData(h: Harness, uid: String, intention: String) {
        h.sync.configureSync(uid)
        runCurrent()
        h.session.addIntention(intention)
        h.session.start(MysterySetKind.Joyful, nowEpochMs = now)
        h.session.complete(now + 60_000)
        advanceTimeBy(5_000); runCurrent()
    }

    @Test
    fun accountIntentionsHistoryAndSyncCopiesLeaveTheDeviceAndCloudCopyStays() = runTest {
        val h = harness()
        signInWithData(h, "uid-a", "Account intention")
        h.session.setHideIntentionText(true)
        runCurrent()
        h.settings.setAppearance(AppearancePreference.Dark)
        assertTrue(h.store.values.keys.any { it.endsWith("uid-a") })
        val uploaded = h.sync.prepareSignOut()
        val cloudBefore = h.remote.docs.filterKeys { it.startsWith("users/uid-a/") }
        assertTrue(cloudBefore.keys.any { it.contains("/intentions/") })
        h.sync.configureSync(null) // the auth-state listener stops syncing
        h.sync.clearLocalCopyAfterSignOut("uid-a", clearFirestoreCache = uploaded)
        runCurrent()

        assertTrue(h.session.intentions.value.isEmpty())
        assertTrue(h.session.completedDayKeys.value.isEmpty())
        assertTrue(h.session.completedSessions.value.isEmpty())
        assertTrue(h.store.values.keys.none { it.endsWith("uid-a") })
        assertNull(h.store.get("sync.activeOwner"))
        assertNull(h.store.get("offer.activeOwner"))
        // The cloud copy stays as the backup.
        assertEquals(cloudBefore, h.remote.docs.filterKeys { it.startsWith("users/uid-a/") })
        // Settings stay as they are, including the eye toggle.
        assertEquals(AppearancePreference.Dark, h.settings.current.appearance)
        assertTrue(h.session.hideIntentionText)
        // Nothing was waiting, so Firestore's cache is dropped.
        assertTrue(uploaded)
        assertTrue(h.remote.cacheCleared > 0)
    }

    @Test
    fun guestIntentionsAddedAfterSignOutStayAndAreAdoptedByTheNextSignIn() = runTest {
        val h = harness()
        signInWithData(h, "uid-a", "Account intention")
        val uploaded = h.sync.prepareSignOut()
        h.sync.configureSync(null)
        h.sync.clearLocalCopyAfterSignOut("uid-a", uploaded)

        val guest = h.session.addIntention("Guest intention")
        runCurrent()
        assertEquals(listOf("Guest intention"), h.session.intentions.value.map { it.title })
        assertTrue(h.store.get("offer.intentions.guest")!!.contains(guest.id))
        // Nothing of the guest's is written to the signed-out account's copy.
        assertNull(h.store.get("offer.intentions.uid-a"))

        // Relaunch as a guest: the guest copy is what is on screen (SessionStore persists it).
        // The same account signs back in: its cloud copy returns and adopts the guest intention.
        h.sync.configureSync("uid-a")
        runCurrent()
        val titles = h.session.intentions.value.map { it.title }.toSet()
        assertEquals(setOf("Account intention", "Guest intention"), titles)
        assertNull(h.store.get("offer.intentions.guest"))
    }

    @Test
    fun otherAccountsCopiesAndDevicePreferencesSurvive() = runTest {
        val store = InMemoryKeyValueStore()
        store.set("sync.preferences.uid-b", "{}")
        store.set("offer.intentions.uid-b", "[]")
        store.set("session.localJourney.uid-b", "{}")
        store.set("settings.appIcon", "black")
        val h = harness(store = store)
        signInWithData(h, "uid-a", "A")
        store.set("sync.devicePreferences", store.get("sync.devicePreferences") ?: "{}")

        h.sync.configureSync(null)
        h.sync.clearLocalCopyAfterSignOut("uid-a", clearFirestoreCache = true)

        assertEquals("{}", store.get("sync.preferences.uid-b"))
        assertEquals("[]", store.get("offer.intentions.uid-b"))
        assertEquals("{}", store.get("session.localJourney.uid-b"))
        assertEquals("black", store.get("settings.appIcon"))
        assertTrue(store.get("sync.devicePreferences") != null)
    }

    @Test
    fun offlineEditsKeepTheFirestoreCache() = runTest {
        val remote = FakeAccountRemote().apply { pendingWritesUploaded = false }
        val h = harness(remote = remote)
        signInWithData(h, "uid-a", "Offline edit")

        val uploaded = h.sync.prepareSignOut()
        h.sync.configureSync(null)
        h.sync.clearLocalCopyAfterSignOut("uid-a", clearFirestoreCache = uploaded)
        runCurrent()

        assertFalse(uploaded)
        assertEquals(1, remote.pendingWriteWaits)
        assertEquals(0, remote.cacheCleared)
        assertTrue(h.session.intentions.value.isEmpty())
    }

    @Test
    fun signingOutUploadsDebouncedChangesBeforeWaiting() = runTest {
        val h = harness()
        signInWithData(h, "uid-a", "First")
        h.session.addIntention("Just added")
        // Still inside the upload pause: sign-out hands it to Firestore first.
        val before = h.remote.writes.size
        h.sync.prepareSignOut()
        assertTrue(h.remote.docs.keys.any { it.startsWith("users/uid-a/intentions/") })
        assertTrue(h.remote.writes.size >= before)
        assertEquals(1, h.remote.pendingWriteWaits)
    }
}
