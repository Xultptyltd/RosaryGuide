import XCTest
import UIKit
import FirebaseFirestore
@testable import RosaryGuide

/// Merge and conflict rules for data that follows the account between devices.
final class IntentionMergeTests: XCTestCase {
    private let t0 = Date(timeIntervalSince1970: 1_790_000_000)

    private func intention(_ id: UUID, _ title: String, editedAt offset: TimeInterval?) -> OfferIntention {
        OfferIntention(id: id, title: title, createdAt: t0, updatedAt: offset.map { t0.addingTimeInterval($0) })
    }

    func testNewerDeviceEditWinsAndIsUploadedAgain() {
        let id = UUID()
        let mine = intention(id, "Mine", editedAt: 20)
        let theirs = intention(id, "Theirs", editedAt: 10)
        let result = IntentionMerge.merge(local: [mine], remote: [theirs], deleted: [:], previouslySynced: [id], isFromCache: false)
        XCTAssertEqual(result.intentions, [mine])
        XCTAssertEqual(result.toUpload, [mine])
    }

    func testOlderOfflineEditDoesNotOverwriteNewerAccountEdit() {
        let id = UUID()
        let mine = intention(id, "Old offline edit", editedAt: 10)
        let theirs = intention(id, "Newer edit", editedAt: 20)
        let result = IntentionMerge.merge(local: [mine], remote: [theirs], deleted: [:], previouslySynced: [id], isFromCache: false)
        XCTAssertEqual(result.intentions, [theirs])
        XCTAssertTrue(result.toUpload.isEmpty)
    }

    func testTieAndMissingEditTimeGoToTheAccount() {
        let id = UUID()
        let theirs = intention(id, "Theirs", editedAt: 10)
        for mine in [intention(id, "Mine", editedAt: 10), intention(id, "Legacy", editedAt: nil)] {
            let result = IntentionMerge.merge(local: [mine], remote: [theirs], deleted: [:], previouslySynced: [], isFromCache: false)
            XCTAssertEqual(result.intentions, [theirs])
            XCTAssertTrue(result.toUpload.isEmpty)
        }
    }

    func testCacheSnapshotKeepsNewerDeviceCopyWithoutUploading() {
        let id = UUID()
        let mine = intention(id, "Mine", editedAt: 20)
        let result = IntentionMerge.merge(local: [mine], remote: [intention(id, "Theirs", editedAt: 10)],
                                          deleted: [:], previouslySynced: [id], isFromCache: true)
        XCTAssertEqual(result.intentions, [mine])
        XCTAssertTrue(result.toUpload.isEmpty)
    }

    func testDeleteAfterLastEditStaysDeletedAndIsRepeated() {
        let id = UUID()
        let theirs = intention(id, "Theirs", editedAt: 10)
        let deleted = [id: t0.addingTimeInterval(15)]
        let result = IntentionMerge.merge(local: [], remote: [theirs], deleted: deleted, previouslySynced: [id], isFromCache: false)
        XCTAssertTrue(result.intentions.isEmpty)
        XCTAssertEqual(result.toDelete, [id])
        XCTAssertEqual(result.deleted, deleted, "Kept until the server confirms the delete")
    }

    func testEditAfterDeleteOnAnotherDeviceBringsItBack() {
        let id = UUID()
        let theirs = intention(id, "Edited later", editedAt: 30)
        let result = IntentionMerge.merge(local: [], remote: [theirs], deleted: [id: t0.addingTimeInterval(15)],
                                          previouslySynced: [id], isFromCache: false)
        XCTAssertEqual(result.intentions, [theirs])
        XCTAssertTrue(result.toDelete.isEmpty)
        XCTAssertTrue(result.deleted.isEmpty)
    }

    func testConfirmedDeleteClearsTheRecord() {
        let id = UUID()
        let result = IntentionMerge.merge(local: [], remote: [], deleted: [id: t0], previouslySynced: [id], isFromCache: false)
        XCTAssertTrue(result.deleted.isEmpty)
        let cached = IntentionMerge.merge(local: [], remote: [], deleted: [id: t0], previouslySynced: [id], isFromCache: true)
        XCTAssertEqual(cached.deleted, [id: t0], "A cache snapshot proves nothing")
    }

    func testLocalOnlyIntentionsUploadOrDropAsBefore() {
        let new = intention(UUID(), "New here", editedAt: 5)
        let goneElsewhere = intention(UUID(), "Deleted elsewhere", editedAt: 5)
        let result = IntentionMerge.merge(local: [new, goneElsewhere], remote: [], deleted: [:],
                                          previouslySynced: [goneElsewhere.id], isFromCache: false)
        XCTAssertEqual(result.intentions, [new])
        XCTAssertEqual(result.toUpload, [new])
        let offline = IntentionMerge.merge(local: [new, goneElsewhere], remote: [], deleted: [:],
                                           previouslySynced: [goneElsewhere.id], isFromCache: true)
        XCTAssertEqual(offline.intentions, [new, goneElsewhere])
        XCTAssertTrue(offline.toUpload.isEmpty)
    }

    func testStampingMarksOnlyAddedAndEditedIntentions() {
        let kept = intention(UUID(), "Kept", editedAt: 1)
        var edited = intention(UUID(), "Before", editedAt: 1)
        let previous = [kept, edited]
        edited.title = "After"
        let added = intention(UUID(), "Added", editedAt: nil)
        let now = t0.addingTimeInterval(100)
        let stamped = IntentionMerge.stampingEdits([kept, edited, added], previous: previous, now: now)
        XCTAssertEqual(stamped[0], kept)
        XCTAssertEqual(stamped[1].updatedAt, now)
        XCTAssertEqual(stamped[2].updatedAt, now)
    }
}

final class PreferencesMergeTests: XCTestCase {
    private let t0 = Date(timeIntervalSince1970: 1_790_000_000)
    private var now: Date { t0.addingTimeInterval(1_000) }

    private func prefs(updatedAt offset: TimeInterval, fields: [SyncedPreferences.Field: TimeInterval] = [:],
                       _ change: (inout SyncedPreferences) -> Void = { _ in }) -> SyncedPreferences {
        var value = SyncedPreferences.defaults
        value.updatedAt = t0.addingTimeInterval(offset)
        value.fieldUpdatedAt = Dictionary(uniqueKeysWithValues: fields.map { ($0.key.rawValue, t0.addingTimeInterval($0.value)) })
        if !fields.isEmpty {
            // Current devices hold a time for every field; untouched ones are old.
            for field in SyncedPreferences.Field.allCases where value.fieldUpdatedAt[field.rawValue] == nil {
                value.fieldUpdatedAt[field.rawValue] = t0
            }
        }
        change(&value)
        return value
    }

    func testDifferentFieldsChangedOnTwoDevicesBothSurvive() {
        let local = prefs(updatedAt: 20, fields: [.textSize: 20]) { $0.textSize = .large }
        let remote = prefs(updatedAt: 30, fields: [.dailyReminderEnabled: 30]) { $0.dailyReminderEnabled = true }
        let merged = SyncedPreferences.merge(local: local, remote: remote, now: now)
        XCTAssertEqual(merged.textSize, .large)
        XCTAssertTrue(merged.dailyReminderEnabled)
        XCTAssertEqual(merged.updatedAt, t0.addingTimeInterval(30))
        XCTAssertEqual(merged.changedAt(.textSize), t0.addingTimeInterval(20))
    }

    func testSameFieldNewerChangeWinsAndTiesGoToTheAccount() {
        let local = prefs(updatedAt: 40, fields: [.appearance: 40]) { $0.appearance = .dark }
        let remote = prefs(updatedAt: 30, fields: [.appearance: 30]) { $0.appearance = .light }
        XCTAssertEqual(SyncedPreferences.merge(local: local, remote: remote, now: now).appearance, .dark)
        let tie = prefs(updatedAt: 40, fields: [.appearance: 40]) { $0.appearance = .light }
        XCTAssertEqual(SyncedPreferences.merge(local: local, remote: tie, now: now).appearance, .light)
    }

    func testDocumentsWithoutFieldTimesMergeAsBefore() {
        let local = prefs(updatedAt: 10) { $0.textSize = .small; $0.appIcon = .white }
        let remote = prefs(updatedAt: 20) { $0.textSize = .large }
        let merged = SyncedPreferences.merge(local: local, remote: remote, now: now)
        XCTAssertEqual(merged.textSize, .large)
        XCTAssertEqual(merged.appIcon, .blue, "The newer document wins every field it has no time for")
        XCTAssertEqual(merged.changedAt(.appIcon), t0.addingTimeInterval(20))
    }

    func testOlderOfflineChangeLosesToNewerOneForThatFieldOnly() {
        // Device A changed text size offline at 10; device B later changed it at 50 and the reminder at 50.
        let local = prefs(updatedAt: 60, fields: [.textSize: 10, .appearance: 60]) { $0.textSize = .small; $0.appearance = .dark }
        let remote = prefs(updatedAt: 50, fields: [.textSize: 50]) { $0.textSize = .large }
        let merged = SyncedPreferences.merge(local: local, remote: remote, now: now)
        XCTAssertEqual(merged.textSize, .large)
        XCTAssertEqual(merged.appearance, .dark)
    }

    func testClockAheadCannotWinForEver() {
        let local = prefs(updatedAt: 900, fields: [.textSize: 900]) { $0.textSize = .small }
        let remote = prefs(updatedAt: 99_999, fields: [.textSize: 99_999]) { $0.textSize = .large }
        // Both count as "now" or earlier; the local change at 900 is still older than now, so remote wins the tie-break only if not older.
        XCTAssertEqual(SyncedPreferences.merge(local: local, remote: remote, now: now).textSize, .large)
        let later = prefs(updatedAt: 1_000, fields: [.textSize: 1_000]) { $0.textSize = .small }
        XCTAssertEqual(SyncedPreferences.merge(local: later, remote: remote, now: now).textSize, .large, "Ties at now go to the account")
    }

    func testMissingRosaryConfigKeepsTheOtherSide() {
        var config = RosaryConfig.default
        config.memorare.toggle()
        let local = prefs(updatedAt: 10, fields: [.rosaryConfig: 10]) { $0.rosaryConfig = config }
        let remote = prefs(updatedAt: 50)
        XCTAssertEqual(SyncedPreferences.merge(local: local, remote: remote, now: now).rosaryConfig, config)
    }

    func testStoredShapeDropsWhatOldRulesReject() {
        let value = prefs(updatedAt: 20, fields: [.textSize: 10]) { $0.rosaryConfig = .default }
        XCTAssertFalse(value.stored(as: .full).fieldUpdatedAt.isEmpty)
        XCTAssertTrue(value.stored(as: .withoutFieldTimes).fieldUpdatedAt.isEmpty)
        XCTAssertNotNil(value.stored(as: .withoutFieldTimes).rosaryConfig)
        XCTAssertNil(value.stored(as: .withoutRosaryConfig).rosaryConfig)
    }

    func testOldDeviceCopyDecodesWithoutFieldTimes() throws {
        var old = try JSONSerialization.jsonObject(with: JSONEncoder().encode(prefs(updatedAt: 5))) as! [String: Any]
        old["fieldUpdatedAt"] = nil
        let decoded = try JSONDecoder().decode(SyncedPreferences.self, from: JSONSerialization.data(withJSONObject: old))
        XCTAssertTrue(decoded.fieldUpdatedAt.isEmpty)
        XCTAssertEqual(decoded.changedAt(.appIcon), t0.addingTimeInterval(5))
    }
}

final class AppearanceDefaultTests: XCTestCase {
    private func freshDefaults(_ name: String = #function) -> UserDefaults {
        let suite = "AppearanceDefaultTests.\(name)"
        let defaults = UserDefaults(suiteName: suite)!
        defaults.removePersistentDomain(forName: suite)
        return defaults
    }

    func testFreshInstallDefaultsToDark() {
        let defaults = freshDefaults()
        let settings = SettingsStore(defaults: defaults)
        XCTAssertEqual(settings.appearance, .dark)
        XCTAssertEqual(defaults.string(forKey: "settings.appearance"), "dark", "The fresh-install default is recorded")
        XCTAssertEqual(settings.preferencesUpdatedAt, .syncNever, "The default is not a user change")
        // Next launch keeps it.
        XCTAssertEqual(SettingsStore(defaults: defaults).appearance, .dark)
    }

    func testExistingSavedValuesAreKept() {
        for saved in ["system", "light", "dark"] {
            let defaults = freshDefaults("saved-\(saved)")
            defaults.set(saved, forKey: "settings.appearance")
            XCTAssertEqual(SettingsStore(defaults: defaults).appearance.rawValue, saved)
        }
    }

    func testExistingUserWithoutSavedAppearanceKeepsSystem() {
        let defaults = freshDefaults()
        defaults.set(true, forKey: "onboarding.completed")
        let settings = SettingsStore(defaults: defaults)
        XCTAssertEqual(settings.appearance, .system)
        XCTAssertEqual(defaults.string(forKey: "settings.appearance"), "system")
        XCTAssertEqual(settings.preferencesUpdatedAt, .syncNever)
    }

    func testSyncedAppearanceWinsOverFreshInstallDarkDefault() {
        let defaults = freshDefaults()
        let settings = SettingsStore(defaults: defaults)
        XCTAssertEqual(settings.appearance, .dark)
        var remote = SyncedPreferences.defaults
        remote.appearance = .light
        remote.updatedAt = Date(timeIntervalSince1970: 1_790_000_000)
        let merged = SyncedPreferences.merge(local: settings.syncedPreferences, remote: remote)
        XCTAssertEqual(merged.appearance, .light)
        settings.applySynced(merged)
        XCTAssertEqual(settings.appearance, .light)
        XCTAssertEqual(SettingsStore(defaults: defaults).appearance, .light)
    }
}

final class RosaryHistoryMergeTests: XCTestCase {
    private let now = Date()

    private func rosary(_ id: UUID = UUID(), daysAgo: Double, title: String? = nil) -> CompletedPrayerSession {
        let completedAt = now.addingTimeInterval(-daysAgo * 86_400)
        return CompletedPrayerSession(id: id, sessionId: nil, mysterySet: .joyful,
                                      startedAt: completedAt.addingTimeInterval(-1_200), completedAt: completedAt,
                                      duration: 1_200, intentionId: nil, intentionTitle: title)
    }

    private func progress(_ rosaries: [CompletedPrayerSession]?, reset: Date? = nil) -> SyncedProgress {
        var value = SyncedProgress.empty
        value.rosaries = rosaries
        value.historyResetAt = reset
        value.completedDays = Set((rosaries ?? []).map { SessionStore.creditedDayKey(startedAt: $0.startedAt, completedAt: $0.completedAt) })
        return value
    }

    func testUnionByIdNeverCountsTwice() {
        let shared = rosary(daysAgo: 3)
        let mine = rosary(daysAgo: 2)
        let theirs = rosary(daysAgo: 1)
        let merged = SyncedProgress.merge(local: progress([shared, mine]), remote: progress([theirs, shared]))
        XCTAssertEqual(merged.rosaries?.count, 3)
        XCTAssertEqual(Set(merged.rosaries!.map(\.id)), [shared.id, mine.id, theirs.id])
        // Merging again changes nothing.
        XCTAssertEqual(SyncedProgress.merge(local: merged, remote: merged), merged)
    }

    func testFirstSyncUploadsExistingDeviceHistory() {
        let history = [rosary(daysAgo: 10), rosary(daysAgo: 5)]
        let accountFromOlderBuild = progress(nil)
        let merged = SyncedProgress.merge(local: progress(history), remote: accountFromOlderBuild)
        XCTAssertEqual(merged.rosaries?.count, 2)
        XCTAssertNotEqual(merged.stored(as: .full), accountFromOlderBuild.stored(as: .full), "Needs an upload")
    }

    func testMissingHistoryNeverRemovesAny() {
        let history = [rosary(daysAgo: 1)]
        XCTAssertEqual(SyncedProgress.merge(local: progress(nil), remote: progress(history)).rosaries?.count, 1)
        XCTAssertNil(SyncedProgress.merge(local: progress(nil), remote: progress(nil)).rosaries)
    }

    func testWipeRemovesOlderRosariesFromBothSides() {
        let old = rosary(daysAgo: 4)
        let after = rosary(daysAgo: 1)
        let reset = now.addingTimeInterval(-2 * 86_400)
        let merged = SyncedProgress.merge(local: progress([old]), remote: progress([after], reset: reset))
        XCTAssertEqual(merged.rosaries?.map(\.id), [after.id])
    }

    func testOutsideTheWindowIsDropped() {
        let ancient = rosary(daysAgo: Double(SessionStore.historyWindowDays + 5))
        XCTAssertEqual(progress([ancient]).normalized.rosaries?.count, 0)
    }

    func testOldRulesShapeIgnoresHistoryWhenComparing() {
        let local = progress([rosary(daysAgo: 1)])
        var remote = local
        remote.rosaries = nil
        XCTAssertEqual(local.stored(as: .withoutRosaries), remote.stored(as: .withoutRosaries))
    }

    func testDeviceCopyFromOlderBuildDecodes() throws {
        var json = try JSONSerialization.jsonObject(with: JSONEncoder().encode(progress([]))) as! [String: Any]
        json["rosaries"] = nil
        let decoded = try JSONDecoder().decode(SyncedProgress.self, from: JSONSerialization.data(withJSONObject: json))
        XCTAssertNil(decoded.rosaries)
    }

    func testSessionStoreAddsSyncedRosariesWithoutDuplicates() {
        let defaults = UserDefaults(suiteName: "RosaryHistoryMergeTests.\(UUID())")!
        let store = SessionStore(defaults: defaults)
        let a = rosary(daysAgo: 2)
        let b = rosary(daysAgo: 1)
        store.applySynced(progress([a]))
        store.applySynced(progress([a, b]))
        XCTAssertEqual(store.completedSessions.map(\.id), [b.id, a.id])
        store.applySynced(progress(nil).with(days: progress([a, b]).completedDays))
        XCTAssertEqual(store.completedSessions.count, 2, "A copy without history removes nothing")
    }
}

private extension SyncedProgress {
    func with(days: Set<String>) -> SyncedProgress {
        var copy = self
        copy.completedDays = days
        return copy
    }
}

/// Sign-in is optional: guests keep everything on the device, and an account only adds sync.
final class LaunchGateTests: XCTestCase {
    func testGuestsReachTheAppOnceOnboardingIsDone() {
        XCTAssertTrue(LaunchGate.showsApp(didCompleteOnboarding: true, isSignedIn: false))
        XCTAssertTrue(LaunchGate.showsApp(didCompleteOnboarding: true, isSignedIn: true))
        XCTAssertTrue(LaunchGate.showsApp(didCompleteOnboarding: false, isSignedIn: true), "Existing accounts skip onboarding")
        XCTAssertFalse(LaunchGate.showsApp(didCompleteOnboarding: false, isSignedIn: false))
    }

    func testLeavingAnAccountReturnsToOnboarding() {
        XCTAssertTrue(LaunchGate.returnsToOnboarding(previousUserID: "abc", userID: nil), "Sign out and delete account")
        XCTAssertFalse(LaunchGate.returnsToOnboarding(previousUserID: nil, userID: nil), "Guests stay in the app")
        XCTAssertFalse(LaunchGate.returnsToOnboarding(previousUserID: nil, userID: "abc"))
        XCTAssertFalse(LaunchGate.returnsToOnboarding(previousUserID: "abc", userID: "def"))
    }

    @MainActor
    func testAccountDeletionTimesOutInsteadOfHanging() async {
        do {
            try await AccountDeletion.withTimeout(seconds: 0.1) {
                try await Task.sleep(for: .seconds(5))
            }
            XCTFail("Expected a timeout")
        } catch {
            XCTAssertTrue(error is AccountDeletion.TimedOut)
        }
    }

    @MainActor
    func testAccountDeletionPassesThroughFastWork() async throws {
        var ran = false
        try await AccountDeletion.withTimeout(seconds: 5) { ran = true }
        XCTAssertTrue(ran)
    }

    func testGuestButtonCopyIsSentenceCase() {
        XCTAssertEqual(OnboardingCopy.continueAsGuest, "Continue as guest")
        XCTAssertEqual(RosaryBeadsFallPlayer.lastFrame, 1584)
        XCTAssertFalse(OnboardingCopy.continueAsGuest.hasSuffix("."))
    }

    func testSignInQuoteCopy() {
        XCTAssertEqual(OnboardingCopy.signInQuote, "\u{201C}A chain that links\nheaven and earth\u{201D}")
        XCTAssertEqual(OnboardingCopy.signInQuoteText, "A chain that links heaven and earth")
        XCTAssertEqual(OnboardingCopy.signInQuoteAttribution, "Attributed to St Thérèse of Lisieux")
        XCTAssertEqual(OnboardingCopy.signInQuoteAccessibilityLabel, "A chain that links heaven and earth, attributed to St Thérèse of Lisieux")
        for text in [OnboardingCopy.signInQuote, OnboardingCopy.signInQuoteAttribution, OnboardingCopy.signInQuoteAccessibilityLabel] {
            XCTAssertFalse(text.contains("."))
        }
    }
}

@MainActor
final class GuestIntentionTests: XCTestCase {
    private final class FakeListener: NSObject, ListenerRegistration {
        func remove() {}
    }

    /// Records uploads and lets a test deliver a server snapshot.
    private final class FakeRepository: IntentionRepository {
        var onChange: ((Result<IntentionSnapshot, Error>) -> Void)?
        var uploaded: [UUID] = []
        var deleted: [UUID] = []

        func listen(uid: String, onChange: @escaping (Result<IntentionSnapshot, Error>) -> Void) -> ListenerRegistration {
            self.onChange = onChange
            return FakeListener()
        }
        func upsert(_ intention: OfferIntention, uid: String) async throws { uploaded.append(intention.id) }
        func delete(id: UUID, uid: String) async throws { deleted.append(id) }
        func fetchAll(uid: String) async throws -> [OfferIntention] { [] }
        func deleteAll(uid: String) async throws {}
        func clearLocalCache() async throws {}

        func deliverServer(_ intentions: [OfferIntention]) {
            onChange?(.success(IntentionSnapshot(intentions: intentions, confirmedIDs: Set(intentions.map(\.id)), isFromCache: false)))
        }
    }

    private func settle() async throws {
        try await Task.sleep(nanoseconds: 80_000_000)
    }

    /// Waits (up to 3 s) for listener events and uploads, which hop through tasks.
    private func eventually(_ condition: () -> Bool) async throws {
        for _ in 0..<60 where !condition() {
            try await Task.sleep(nanoseconds: 50_000_000)
        }
    }

    private func freshDefaults() -> UserDefaults {
        UserDefaults(suiteName: "GuestIntentionTests.\(UUID())")!
    }

    func testGuestIntentionsStayOnDeviceWithoutSyncing() {
        let defaults = freshDefaults()
        let repository = FakeRepository()
        let store = OfferStore(defaults: defaults, repository: repository)
        store.configureSync(for: nil)
        let added = store.add(title: "For my family")
        XCTAssertTrue(repository.uploaded.isEmpty)
        XCTAssertNil(repository.onChange, "A guest never listens to Firestore")

        let relaunched = OfferStore(defaults: defaults, repository: FakeRepository())
        XCTAssertEqual(relaunched.intentions.map(\.id), [added.id])
    }

    func testArchiveHidesFromActiveListsAndUnarchiveRestores() {
        let defaults = freshDefaults()
        let repository = FakeRepository()
        let store = OfferStore(defaults: defaults, repository: repository)
        store.configureSync(for: nil)
        let kept = store.add(title: "Kept")
        let rested = store.add(title: "Rested", pin: true)
        store.archive(id: rested.id)

        XCTAssertEqual(store.sortedIntentions.map(\.id), [kept.id])
        XCTAssertFalse(store.sortedIntentions(for: .joyful).contains { $0.id == rested.id })
        XCTAssertEqual(store.archivedIntentions.map(\.id), [rested.id])
        XCTAssertFalse(store.intention(id: rested.id)?.isPinned ?? true, "Archiving unpins")
        XCTAssertEqual(store.intentions.count, 2, "Archived intentions are kept, not deleted")
        XCTAssertTrue(repository.uploaded.isEmpty, "A guest's archive stays on this device")

        let relaunched = OfferStore(defaults: defaults, repository: FakeRepository())
        XCTAssertTrue(relaunched.isArchived(rested.id), "Archive survives a relaunch")

        store.unarchive(id: rested.id)
        XCTAssertEqual(Set(store.sortedIntentions.map(\.id)), [kept.id, rested.id])
        XCTAssertTrue(store.archivedIntentions.isEmpty)
    }

    func testDeletingAnArchivedIntentionClearsItsArchiveEntry() {
        let defaults = freshDefaults()
        let store = OfferStore(defaults: defaults, repository: FakeRepository())
        store.configureSync(for: nil)
        let item = store.add(title: "Done")
        store.archive(id: item.id)
        store.delete(id: item.id)
        XCTAssertFalse(store.isArchived(item.id))
        XCTAssertTrue(store.archivedIntentions.isEmpty)
    }

    func testArchivedAtEncodesToFirestoreAndIsAbsentWhenActive() {
        let at = Date(timeIntervalSince1970: 1_790_000_000)
        let archived = OfferIntention(title: "Rested", createdAt: at, updatedAt: at, archivedAt: at)
        XCTAssertEqual((archived.firestoreData()["archivedAt"] as? Timestamp)?.dateValue(), at)
        let active = OfferIntention(title: "Active", createdAt: at, updatedAt: at)
        XCTAssertNil(active.firestoreData()["archivedAt"], "Active intentions write no archivedAt")
    }

    func testArchivedAtDecodesFromFirestore() {
        let at = Date(timeIntervalSince1970: 1_790_000_000)
        var data = OfferIntention(title: "Rested", createdAt: at, updatedAt: at).firestoreData()
        let id = UUID()
        XCTAssertNil(OfferIntention(firestoreId: id.uuidString, data: data)?.archivedAt)
        data["archivedAt"] = Timestamp(date: at)
        XCTAssertEqual(OfferIntention(firestoreId: id.uuidString, data: data)?.archivedAt, at)
    }

    func testArchivedAtRoundTripsThroughFirestoreAndDeviceStorage() throws {
        let at = Date(timeIntervalSince1970: 1_790_000_000)
        let original = OfferIntention(title: "Rested", createdAt: at, updatedAt: at, archivedAt: at)
        let back = OfferIntention(firestoreId: original.id.uuidString, data: original.firestoreData())
        XCTAssertEqual(back, original)
        let saved = try JSONDecoder().decode(OfferIntention.self, from: JSONEncoder().encode(original))
        XCTAssertEqual(saved.archivedAt, at)
    }

    func testSignedInArchiveAndUnarchiveSync() async throws {
        let repository = FakeRepository()
        let store = OfferStore(defaults: freshDefaults(), repository: repository)
        store.configureSync(for: "user-a")
        let item = store.add(title: "Rested")
        repository.deliverServer(store.intentions)
        try await eventually { repository.uploaded.contains(item.id) }
        try await settle()

        repository.uploaded.removeAll()
        store.archive(id: item.id)
        try await eventually { repository.uploaded.contains(item.id) }
        XCTAssertNotNil(store.intention(id: item.id)?.archivedAt)
        XCTAssertNotNil(store.intention(id: item.id)?.firestoreData()["archivedAt"])

        repository.uploaded.removeAll()
        store.unarchive(id: item.id)
        try await eventually { repository.uploaded.contains(item.id) }
        XCTAssertNil(store.intention(id: item.id)?.firestoreData()["archivedAt"], "Unarchive writes the field absent")
    }

    func testDeviceOnlyArchiveMigratesOntoTheIntention() {
        let defaults = freshDefaults()
        let store = OfferStore(defaults: defaults, repository: FakeRepository())
        store.configureSync(for: nil)
        let item = store.add(title: "Rested earlier", pin: true)
        defaults.set([item.id.uuidString: 1_790_000_000.0], forKey: "offer.archivedIDs.guest")

        let relaunched = OfferStore(defaults: defaults, repository: FakeRepository())
        XCTAssertEqual(relaunched.intention(id: item.id)?.archivedAt, Date(timeIntervalSince1970: 1_790_000_000))
        XCTAssertFalse(relaunched.intention(id: item.id)?.isPinned ?? true)
        XCTAssertNil(defaults.object(forKey: "offer.archivedIDs.guest"), "Old list is forgotten")
        XCTAssertTrue(OfferStore(defaults: defaults, repository: FakeRepository()).isArchived(item.id), "Migration is saved")
    }

    func testSigningInMergesAndUploadsGuestIntentions() async throws {
        let defaults = freshDefaults()
        let repository = FakeRepository()
        let store = OfferStore(defaults: defaults, repository: repository)
        let mine = store.add(title: "Made as a guest")
        let cloud = OfferIntention(title: "Already in the account", createdAt: Date(), updatedAt: Date().syncRounded)

        store.configureSync(for: "user-a")
        repository.deliverServer([cloud])
        try await eventually { store.intentions.count == 2 && repository.uploaded.contains(mine.id) }

        XCTAssertEqual(Set(store.intentions.map(\.id)), [mine.id, cloud.id], "Nothing is lost on sign-in")
        XCTAssertTrue(repository.uploaded.contains(mine.id), "Guest intentions go up to the account")
    }

    func testSignOutKeepsIntentionsAndRemembersDeletions() async throws {
        let defaults = freshDefaults()
        let repository = FakeRepository()
        let store = OfferStore(defaults: defaults, repository: repository)
        store.configureSync(for: "user-a")
        let kept = store.add(title: "Kept")
        let removed = store.add(title: "Removed later")
        repository.deliverServer(store.intentions)
        try await eventually { repository.uploaded.count >= 2 }
        try await settle()

        store.configureSync(for: nil)
        XCTAssertEqual(Set(store.intentions.map(\.id)), [kept.id, removed.id], "Sign-out keeps the list")
        store.delete(id: removed.id)
        let added = store.add(title: "Added while signed out")
        repository.uploaded.removeAll()

        let relaunched = OfferStore(defaults: defaults, repository: repository)
        XCTAssertEqual(Set(relaunched.intentions.map(\.id)), [kept.id, added.id])

        relaunched.configureSync(for: "user-a")
        repository.deliverServer(store.intentions.filter { $0.id != added.id } + [
            OfferIntention(id: removed.id, title: "Removed later", createdAt: Date(timeIntervalSince1970: 0), updatedAt: Date(timeIntervalSince1970: 1))
        ])
        try await eventually { repository.uploaded.contains(added.id) && repository.deleted.contains(removed.id) }
        XCTAssertEqual(Set(relaunched.intentions.map(\.id)), [kept.id, added.id], "A delete made while signed out sticks")
        XCTAssertTrue(repository.uploaded.contains(added.id))
        XCTAssertTrue(repository.deleted.contains(removed.id))
    }

    func testAnotherAccountDoesNotSeeTheSignedOutList() {
        let defaults = freshDefaults()
        let store = OfferStore(defaults: defaults, repository: FakeRepository())
        store.configureSync(for: "user-a")
        store.add(title: "A's intention")
        store.configureSync(for: nil)
        store.configureSync(for: "user-b")
        XCTAssertTrue(store.intentions.isEmpty, "Accounts never mix")
        store.configureSync(for: "user-a")
        XCTAssertEqual(store.intentions.map(\.title), ["A's intention"])
    }
}

final class ReviewPromptGateTests: XCTestCase {
    private func gate(version: String) -> (ReviewPromptGate, UserDefaults) {
        let suite = "ReviewPromptGateTests.\(UUID().uuidString)"
        let defaults = UserDefaults(suiteName: suite)!
        addTeardownBlock { defaults.removePersistentDomain(forName: suite) }
        return (ReviewPromptGate(defaults: defaults, currentVersion: version), defaults)
    }

    func testNotBeforeTheThirdCompletedRosary() {
        let (gate, _) = gate(version: "1.0")
        XCTAssertFalse(gate.shouldPrompt(completedRosaries: 0))
        XCTAssertFalse(gate.shouldPrompt(completedRosaries: 1))
        XCTAssertFalse(gate.shouldPrompt(completedRosaries: 2))
        XCTAssertTrue(gate.shouldPrompt(completedRosaries: 3))
        XCTAssertTrue(gate.shouldPrompt(completedRosaries: 12))
    }

    func testAtMostOncePerAppVersion() {
        let (gate, defaults) = gate(version: "1.0")
        gate.markPrompted()
        XCTAssertEqual(defaults.string(forKey: ReviewPromptGate.lastPromptedVersionKey), "1.0")
        XCTAssertFalse(gate.shouldPrompt(completedRosaries: 3))
        XCTAssertFalse(gate.shouldPrompt(completedRosaries: 50))

        let nextVersion = ReviewPromptGate(defaults: defaults, currentVersion: "1.1")
        XCTAssertTrue(nextVersion.shouldPrompt(completedRosaries: 4), "A new version may ask again")
        nextVersion.markPrompted()
        XCTAssertFalse(nextVersion.shouldPrompt(completedRosaries: 5))
    }

    func testUnknownVersionNeverPrompts() {
        let (gate, _) = gate(version: "")
        XCTAssertFalse(gate.shouldPrompt(completedRosaries: 10))
    }

    func testAppStoreLinksUseTheAppleID() {
        XCTAssertEqual(AppStoreLinks.appID, "6814299309")
        XCTAssertEqual(AppStoreLinks.productPage?.absoluteString, "https://apps.apple.com/app/id6814299309")
        XCTAssertEqual(AppStoreLinks.writeReview?.absoluteString, "https://apps.apple.com/app/id6814299309?action=write-review")
    }
}

/// Dynamic Type: reading text and controls scale past 200% at accessibility sizes.
/// The default Large size stays the design size. Layout overlap is a device check.
final class DynamicTypeScalingTests: XCTestCase {
    private let base = UIFont.systemFont(ofSize: 16)

    func testDefaultSizeIsTheDesignSize() {
        let body = FontRegistrar.scale(base, textStyle: .body, maxPointSize: nil, category: .large)
        let control = FontRegistrar.scale(base, textStyle: .callout, maxPointSize: nil, category: .large)
        XCTAssertEqual(body.pointSize, 16, accuracy: 0.01)
        XCTAssertEqual(control.pointSize, 16, accuracy: 0.01, "Controls keep the design size at Large")
    }

    func testReadingTextScalesWithoutLimit() {
        let ax5 = FontRegistrar.scale(base, textStyle: .body, maxPointSize: nil, category: .accessibilityExtraExtraExtraLarge)
        XCTAssertGreaterThan(ax5.pointSize, 40)
        let xl = FontRegistrar.scale(base, textStyle: .body, maxPointSize: nil, category: .extraLarge)
        XCTAssertGreaterThan(xl.pointSize, 16)
    }

    /// Apple's Larger Text label needs at least 200% (32pt from a 16pt control)
    /// at accessibility sizes. The old 22pt pill ceiling failed that.
    func testControlsReachAtLeastDoubleAtAccessibilitySizes() {
        let pill = FontRegistrar.scale(base, textStyle: .callout, maxPointSize: nil, category: .accessibilityExtraExtraExtraLarge)
        XCTAssertGreaterThanOrEqual(pill.pointSize, 32)
        let segment = FontRegistrar.scale(UIFont.systemFont(ofSize: 14), textStyle: .callout, maxPointSize: nil, category: .accessibilityExtraExtraExtraLarge)
        XCTAssertGreaterThanOrEqual(segment.pointSize, 28)
        let day = FontRegistrar.scale(base, textStyle: .callout, maxPointSize: nil, category: .accessibilityExtraLarge)
        XCTAssertGreaterThan(day.pointSize, 16)
    }
}

/// VoiceOver strings for the bead flow.
final class SpokenProgressTests: XCTestCase {
    func testBeadDescriptions() {
        XCTAssertEqual(BeadLocus.decadeHail(1, 3).spokenDescription, "Hail Mary 3 of 10, first decade")
        XCTAssertEqual(BeadLocus.openingHail(2).spokenDescription, "Hail Mary 2 of 3, opening prayers")
        XCTAssertEqual(BeadLocus.decadeOurFather(5).spokenDescription, "Our Father, fifth decade")
        XCTAssertEqual(BeadLocus.decadeGlory(2).spokenDescription, "Glory Be, second decade")
        XCTAssertEqual(PrayTrackStage.third.spokenName, "Third decade")
        XCTAssertEqual(PrayTrackStage.closing.spokenName, "Closing prayers")
    }

    func testEveryStepHasASpokenHeading() {
        let steps = RosarySequenceBuilder.build(set: .joyful, config: RosaryConfig())
        XCTAssertFalse(steps.isEmpty)
        for step in steps {
            XCTAssertFalse(step.spokenProgress.isEmpty)
        }
        let third = steps.first { $0.kind == .hailMary && $0.decadeNumber == 1 && $0.hailMaryNumber == 3 }
        XCTAssertEqual(third?.spokenProgress, "Hail Mary 3 of 10, first decade")
        let plate = steps.first { $0.isPlate && $0.decadeNumber == 1 }
        XCTAssertEqual(plate?.spokenProgress, "First Joyful Mystery, The Annunciation")
        let opening = steps.first { $0.kind == .hailMary && $0.decadeNumber == nil && $0.hailMaryNumber == 1 }
        XCTAssertEqual(opening?.spokenProgress, "Hail Mary 1 of 3, opening prayers")
    }
}

@MainActor
final class WordSafeTextTests: XCTestCase {
    func testWordsSplitOnSpacesAndHyphens() {
        XCTAssertEqual(WordSafeText.words(in: "Our Lady of Mount-Carmel"), ["Our", "Lady", "of", "Mount", "Carmel"])
        XCTAssertEqual(WordSafeText.words(in: "  Notifications \n"), ["Notifications"])
    }

    func testLongestWordDecidesTheWidth() {
        let font = UIFont.systemFont(ofSize: 40)
        let widest = WordSafeText.longestWordWidth("The Commemoration of All", font: font)
        let single = WordSafeText.longestWordWidth("Commemoration", font: font)
        XCTAssertEqual(widest, single, accuracy: 0.001)
        XCTAssertGreaterThan(widest, WordSafeText.longestWordWidth("The of All", font: font))
    }

    func testScalesStepDownToTheMinimum() {
        let scales = WordSafeText.scales(down: 0.5)
        XCTAssertEqual(scales.first, 1)
        XCTAssertEqual(scales.last, 0.5)
        XCTAssertEqual(scales, scales.sorted(by: >))
    }
}

final class DiagnosticsStoreTests: XCTestCase {
    private var directory: URL!

    override func setUp() {
        super.setUp()
        directory = FileManager.default.temporaryDirectory
            .appendingPathComponent("DiagnosticsStoreTests-\(UUID().uuidString)", isDirectory: true)
    }

    override func tearDown() {
        try? FileManager.default.removeItem(at: directory)
        super.tearDown()
    }

    private func payload(_ index: Int, bytes: Int = 64) -> Data {
        let filler = String(repeating: "x", count: max(0, bytes - 40))
        return Data("{\"index\":\(index),\"pad\":\"\(filler)\"}".utf8)
    }

    private func indices(_ store: DiagnosticsStore) -> [Int] {
        store.files().compactMap { url in
            guard let data = try? Data(contentsOf: url),
                  let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
            return object["index"] as? Int
        }
    }

    func testDefaultCapsAreTenFilesAndTwoMegabytes() {
        let store = DiagnosticsStore(directory: directory)
        XCTAssertEqual(store.maxFiles, 10)
        XCTAssertEqual(store.maxBytes, 2 * 1024 * 1024)
    }

    func testKeepsAtMostMaxFilesDroppingOldestFirst() {
        let store = DiagnosticsStore(directory: directory)
        let start = Date(timeIntervalSince1970: 1_800_000_000)
        for i in 0..<14 {
            store.save(payload(i), kind: i.isMultiple(of: 2) ? .metric : .diagnostic, at: start.addingTimeInterval(Double(i)))
        }
        XCTAssertEqual(store.files().count, 10)
        XCTAssertEqual(indices(store), Array(4..<14))
    }

    func testSizeCapDropsOldestFirst() {
        let store = DiagnosticsStore(directory: directory, maxFiles: 10, maxBytes: 1_000)
        let start = Date(timeIntervalSince1970: 1_800_000_000)
        for i in 0..<5 {
            store.save(payload(i, bytes: 300), kind: .metric, at: start.addingTimeInterval(Double(i)))
        }
        let total = store.files().reduce(0) { $0 + ((try? Data(contentsOf: $1))?.count ?? 0) }
        XCTAssertLessThanOrEqual(total, 1_000)
        XCTAssertEqual(indices(store), [2, 3, 4])
    }

    func testOversizedPayloadIsDroppedAndKeepsExisting() {
        let store = DiagnosticsStore(directory: directory, maxFiles: 10, maxBytes: 500)
        store.save(payload(1), kind: .metric)
        XCTAssertNil(store.save(payload(2, bytes: 600), kind: .diagnostic))
        XCTAssertEqual(indices(store), [1])
    }

    func testSameTimestampDoesNotOverwrite() {
        let store = DiagnosticsStore(directory: directory)
        let date = Date(timeIntervalSince1970: 1_800_000_000)
        store.save(payload(1), kind: .metric, at: date)
        store.save(payload(2), kind: .metric, at: date)
        XCTAssertEqual(store.files().count, 2)
    }

    func testRemoveAllDeletesFolderAndLeftoverExport() throws {
        let store = DiagnosticsStore(directory: directory.appendingPathComponent("Diagnostics", isDirectory: true))
        let out = directory.appendingPathComponent("out", isDirectory: true)
        try FileManager.default.createDirectory(at: out, withIntermediateDirectories: true)
        store.save(payload(1), kind: .diagnostic)
        store.save(payload(2), kind: .metric, at: Date().addingTimeInterval(1))
        let export = out.appendingPathComponent(DiagnosticsStore.exportFileName)
        try Data("{}".utf8).write(to: export)

        store.removeAll(exportFolder: out)

        XCTAssertFalse(FileManager.default.fileExists(atPath: store.directory.path))
        XCTAssertFalse(FileManager.default.fileExists(atPath: export.path))
        XCTAssertTrue(store.isEmpty)
        // The store keeps working afterwards.
        XCTAssertNotNil(store.save(payload(3), kind: .metric))
    }
}

/// The in-progress Rosary syncs with its full intention list and Rosary settings.
final class SessionSyncPayloadTests: XCTestCase {
    private let ids = [
        "11111111-1111-4111-8111-111111111111", "22222222-2222-4222-8222-222222222222",
        "33333333-3333-4333-8333-333333333333", "44444444-4444-4444-8444-444444444444"
    ].compactMap(UUID.init(uuidString:))
    private let titles = ["For Mum", "For Dad", "For the Church", "For peace"]
    private let started = Date(timeIntervalSince1970: 1_792_000_000)

    private var config: RosaryConfig {
        var config = RosaryConfig()
        config.translation = .douayRheims
        config.oSacrament = true
        config.closingPrayers = false
        config.memorare = true
        return config
    }

    private func progress(intentions: Int = 4, config: RosaryConfig? = nil) -> SyncedProgress {
        let session = PrayerSession(
            mysterySet: .sorrowful, stepIndex: 12, startedAt: started, updatedAt: started.addingTimeInterval(60),
            includeSaintMichael: false, language: .bilingual, intentionId: nil, intentionTitle: nil,
            intentionIds: Array(ids.prefix(intentions)), intentionTitles: Array(titles.prefix(intentions)),
            rosaryConfig: config ?? self.config)
        return SyncedProgress(completedDays: ["2026-10-19", "2026-10-20"], session: session,
                              sessionChangedAt: started.addingTimeInterval(60))
    }

    /// Timestamps become a marker so the payload can be compared with the shared fixture.
    private func jsonShape(_ value: Any) -> Any {
        switch value {
        case is Timestamp: return ["__timestamp": true]
        case let map as [String: Any]: return map.mapValues(jsonShape)
        case let list as [Any]: return list.map(jsonShape)
        default: return value
        }
    }

    /// `tests/firestore.rules.test.js` writes the same fixture against the deployed rules file,
    /// so this ties the app's payload to what the rules accept.
    func testPayloadMatchesRulesFixture() throws {
        let fixture = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("tests/fixtures/app-progress-payload.json")
        let expected = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: fixture)) as? NSDictionary)
        let actual = try XCTUnwrap(jsonShape(progress().firestoreData()) as? [String: Any])
        XCTAssertEqual(NSDictionary(dictionary: actual), expected)
    }

    func testOlderRulesStepDownToFirstIntentionWithoutSettings() throws {
        let rosariesOnly = try XCTUnwrap(progress().firestoreData(schema: .withoutRosaries)["session"] as? [String: Any])
        XCTAssertEqual((rosariesOnly["intentionIds"] as? [String])?.count, 4)
        XCTAssertNotNil(rosariesOnly["rosaryConfig"])

        let legacy = try XCTUnwrap(progress().firestoreData(schema: .withoutSessionExtras)["session"] as? [String: Any])
        XCTAssertNil(legacy["intentionIds"])
        XCTAssertNil(legacy["intentionTitles"])
        XCTAssertNil(legacy["rosaryConfig"])
        XCTAssertEqual(legacy["intentionId"] as? String, ids[0].uuidString)
        XCTAssertEqual(legacy["intentionTitle"] as? String, "For Mum")
        // A step-down copy compares equal to what the older document can hold, so it does not re-upload forever.
        let stored = progress().stored(as: .withoutSessionExtras)
        XCTAssertEqual(stored.session?.intentionIds, [ids[0]])
        XCTAssertEqual(stored.session?.rosaryConfig, .default)
    }

    func testRoundTripKeepsListsAndSettings() throws {
        let original = progress()
        let parsed = try XCTUnwrap(SyncedProgress(firestore: original.firestoreData()))
        XCTAssertEqual(parsed.session?.intentionIds, ids)
        XCTAssertEqual(parsed.session?.intentionTitles, titles)
        XCTAssertEqual(parsed.session?.rosaryConfig, config)
        // Same document as before: no upload is triggered by a fresh read.
        var resaved = parsed.stored(as: .full)
        resaved.session?.id = original.session!.id
        XCTAssertEqual(resaved, original.stored(as: .full))
    }

    func testOlderDocumentKeepsThisDevicesListAndSettings() throws {
        let local = progress()
        var data = local.firestoreData(schema: .withoutSessionExtras)
        let parsed = try XCTUnwrap(SyncedProgress(firestore: data))
        XCTAssertEqual(parsed.session?.intentionIds, [ids[0]])
        XCTAssertEqual(parsed.session?.rosaryConfig, .default)

        let filled = parsed.fillingSessionFields(missingIn: data, from: local.session)
        XCTAssertEqual(filled.session?.intentionIds, ids)
        XCTAssertEqual(filled.session?.intentionTitles, titles)
        XCTAssertEqual(filled.session?.rosaryConfig, config)

        // A different Rosary in the document is taken as it is.
        var other = data["session"] as! [String: Any]
        other["mysterySet"] = "joyful"
        data["session"] = other
        let unrelated = try XCTUnwrap(SyncedProgress(firestore: data)).fillingSessionFields(missingIn: data, from: local.session)
        XCTAssertEqual(unrelated.session?.intentionIds, [ids[0]])
        XCTAssertEqual(unrelated.session?.rosaryConfig, .default)
    }

    func testNewerDocumentFieldsAreNotOverwrittenByThisDevice() throws {
        let remote = progress(intentions: 2, config: .default)
        let data = remote.firestoreData()
        let filled = try XCTUnwrap(SyncedProgress(firestore: data)).fillingSessionFields(missingIn: data, from: progress().session)
        XCTAssertEqual(filled.session?.intentionIds, Array(ids.prefix(2)))
        XCTAssertEqual(filled.session?.rosaryConfig, .default)
    }

    func testSyncsAllFiveIntentions() throws {
        var five = progress()
        five.session?.intentionIds = ids + [UUID()]
        five.session?.intentionTitles = titles + [String(repeating: "x", count: 200)]
        let session = try XCTUnwrap(five.firestoreData()["session"] as? [String: Any])
        XCTAssertEqual((session["intentionIds"] as? [String])?.count, 5)
        let syncedTitles = try XCTUnwrap(session["intentionTitles"] as? [String])
        XCTAssertEqual(syncedTitles.count, 5)
        XCTAssertEqual(syncedTitles.last?.count, 160)
    }

    func testCappedAtFiveIntentions() throws {
        var long = progress()
        long.session?.intentionIds = ids + [UUID(), UUID()]
        long.session?.intentionTitles = titles + ["Fifth", "Sixth"]
        let session = try XCTUnwrap(long.firestoreData()["session"] as? [String: Any])
        XCTAssertEqual((session["intentionIds"] as? [String])?.count, 5)
        XCTAssertEqual((session["intentionTitles"] as? [String])?.count, 5)
    }
}

/// Marian blue is the primary icon since 1.589 (5); black is an alternate.
final class AppIconOptionTests: XCTestCase {
    private func withDefaults(_ body: (UserDefaults) -> Void) {
        let name = "AppIconOptionTests.\(UUID().uuidString)"
        let defaults = UserDefaults(suiteName: name)!
        defer { defaults.removePersistentDomain(forName: name) }
        body(defaults)
    }

    func testBlueIsPrimaryAndListedFirst() {
        XCTAssertEqual(AppIconOption.allCases.first, .blue)
        XCTAssertNil(AppIconOption.blue.alternateIconName)
        XCTAssertEqual(AppIconOption.black.alternateIconName, "AppIconBlack")
        XCTAssertEqual(AppIconOption.white.alternateIconName, "AppIconWhite")
        XCTAssertEqual(SyncedPreferences.defaults.appIcon, .blue)
    }

    func testSystemIconNamesMapBack() {
        XCTAssertEqual(AppIconOption.from(alternateIconName: nil), .blue)
        XCTAssertEqual(AppIconOption.from(alternateIconName: "AppIconBlue"), .blue, "the old blue alternate")
        XCTAssertEqual(AppIconOption.from(alternateIconName: "AppIconBlack"), .black)
        XCTAssertEqual(AppIconOption.from(alternateIconName: "AppIconWhite"), .white)
    }

    func testOldDefaultBlackBecomesBlueOnceAsAChange() {
        withDefaults { defaults in
            defaults.set("black", forKey: "settings.appIcon")
            let settings = SettingsStore(defaults: defaults)
            settings.migrateToBluePrimaryIcon(showing: .blue)
            XCTAssertEqual(settings.appIconChoice, .blue)
            XCTAssertNotNil(settings.fieldUpdatedAt[SyncedPreferences.Field.appIcon.rawValue], "stamped so it beats the account's old black")
            XCTAssertEqual(SettingsStore(defaults: defaults).appIconChoice, .blue)

            // Black picked after the migration is the black alternate and stays.
            settings.appIconChoice = .black
            settings.migrateToBluePrimaryIcon(showing: .blue)
            XCTAssertEqual(settings.appIconChoice, .black)
        }
    }

    func testMigrationLeavesOtherChoicesAlone() {
        withDefaults { defaults in
            defaults.set("white", forKey: "settings.appIcon")
            let settings = SettingsStore(defaults: defaults)
            settings.migrateToBluePrimaryIcon(showing: .white)
            XCTAssertEqual(settings.appIconChoice, .white)
        }
        withDefaults { defaults in
            defaults.set("blue", forKey: "settings.appIcon")
            let settings = SettingsStore(defaults: defaults)
            settings.migrateToBluePrimaryIcon(showing: .blue) // old AppIconBlue alternate
            XCTAssertEqual(settings.appIconChoice, .blue)
        }
        withDefaults { defaults in
            let settings = SettingsStore(defaults: defaults)
            settings.migrateToBluePrimaryIcon(showing: .blue)
            XCTAssertFalse(settings.hasStoredAppIconChoice, "a fresh install records nothing")
        }
    }
}

final class IntentionListRulesTests: XCTestCase {
    func testSeeAllAppearsFromFourIntentions() {
        for count in 0...3 {
            XCTAssertFalse(IntentionListRules.showsSeeAll(intentionCount: count), "\(count) intentions")
        }
        XCTAssertTrue(IntentionListRules.showsSeeAll(intentionCount: 4))
        XCTAssertTrue(IntentionListRules.showsSeeAll(intentionCount: 12))
    }
}

final class DevotionCatalogTests: XCTestCase {
    func testEveryDevotionIsSourcedAndComplete() {
        XCTAssertEqual(DevotionCatalog.all.map(\.id), ["scriptural-rosary", "divine-mercy-chaplet", "seven-sorrows-chaplet", "novena"])
        XCTAssertEqual(Set(DevotionCatalog.all.map(\.id)).count, DevotionCatalog.all.count)
        for devotion in DevotionCatalog.all {
            XCTAssertFalse(devotion.references.isEmpty, devotion.id)
            XCTAssertFalse(devotion.steps.isEmpty, devotion.id)
            XCTAssertFalse(devotion.about.isEmpty, devotion.id)
            XCTAssertNotNil(MysteryCatalog.mysteries(for: devotion.artSet).first { $0.number == devotion.artMystery }, devotion.id)
        }
    }

    func testUILabelsHaveNoFullStops() {
        for devotion in DevotionCatalog.all {
            let labels = [devotion.eyebrow, devotion.title, devotion.summary, devotion.stepsTitle]
                + devotion.steps.flatMap { [$0.title, $0.detail] }
                + devotion.stations.flatMap { [$0.title, $0.reference] }
                + devotion.passages.map(\.heading)
            for label in labels {
                XCTAssertFalse(label.hasSuffix("."), "\(devotion.id): \(label)")
            }
        }
    }

    func testSevenSorrowsHasSevenStationsAndLinkedPrayersExist() {
        XCTAssertEqual(DevotionCatalog.sevenSorrowsChaplet.stations.count, 7)
        let known = Set([PrayerCatalog.signOfTheCross, PrayerCatalog.apostlesCreed, PrayerCatalog.ourFather,
                         PrayerCatalog.hailMary, PrayerCatalog.gloryBe].map(\.id))
        for devotion in DevotionCatalog.all {
            XCTAssertTrue(Set(devotion.prayerIDs).isSubset(of: known), devotion.id)
        }
    }

    func testSearchFindsDevotions() {
        XCTAssertTrue(DevotionCatalog.matchesSearch(DevotionCatalog.divineMercyChaplet, query: "mercy"))
        XCTAssertTrue(DevotionCatalog.matchesSearch(DevotionCatalog.novena, query: "Novena"))
        XCTAssertFalse(DevotionCatalog.matchesSearch(DevotionCatalog.novena, query: "  "))
    }
}

final class SignInLandingTests: XCTestCase {
    func testOnboardingSignInWaitsForTick() {
        XCTAssertFalse(LaunchGate.showsApp(didCompleteOnboarding: false, isSignedIn: true, signedInThisLaunch: true))
        XCTAssertTrue(LaunchGate.showsApp(didCompleteOnboarding: true, isSignedIn: true, signedInThisLaunch: true))
    }

    func testRestoredSessionSkipsOnboarding() {
        XCTAssertTrue(LaunchGate.showsApp(didCompleteOnboarding: false, isSignedIn: true, signedInThisLaunch: false))
    }

    @MainActor
    func testEachHomeRequestCounts() {
        let landing = AppLanding()
        landing.requestHome()
        landing.requestHome()
        XCTAssertEqual(landing.homeRequests, 2)
    }

    @MainActor
    func testLandingIsInstant() {
        XCTAssertTrue(AppLanding.still.disablesAnimations)
        XCTAssertNil(AppLanding.still.animation)
    }
}

final class SignOutAlertTests: XCTestCase {
    func testWording() {
        XCTAssertEqual(SignOutAlert.title, "Sign Out")
        XCTAssertEqual(SignOutAlert.message, "Your intentions and prayer history stay saved in your account and are removed from this device")
        XCTAssertEqual(SignOutAlert.cancel, "Cancel")
        XCTAssertEqual(SignOutAlert.confirm, "Sign out")
        XCTAssertFalse(SignOutAlert.message.hasSuffix("."), "Sentence case, no full stop")
    }
}

final class RosaryBeadsLottieTests: XCTestCase {
    func testBundledBeadsAreExtended() throws {
        let url = try XCTUnwrap(Bundle.main.url(forResource: "RosaryBeadsFall", withExtension: "json", subdirectory: "Animations"))
        let json = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? [String: Any])
        XCTAssertEqual(json["w"] as? Int, 600)
        XCTAssertEqual(json["h"] as? Int, 680)
        XCTAssertEqual(RosaryBeadsFallPlayer.aspectRatio, 600.0 / 680.0, accuracy: 0.0001)
        XCTAssertEqual(RosaryBeadsFallPlayer.loopMode, .loop)
    }

    /// The strand-top copies make the last frame equal frame 0 (one decade fed per cycle),
    /// so looping has no jump: bead k at the end sits where bead k-11 sat at the start.
    func testLastFrameMatchesFirstFrameForSeamlessLoop() throws {
        let url = try XCTUnwrap(Bundle.main.url(forResource: "RosaryBeadsFall", withExtension: "json", subdirectory: "Animations"))
        let json = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? [String: Any])
        let layers = try XCTUnwrap(json["layers"] as? [[String: Any]])
        func keyframes(_ name: String) throws -> [[String: Any]] {
            let layer = try XCTUnwrap(layers.first { $0["nm"] as? String == name }, name)
            let ks = try XCTUnwrap(layer["ks"] as? [String: Any])
            let p = try XCTUnwrap(ks["p"] as? [String: Any])
            return try XCTUnwrap(p["k"] as? [[String: Any]])
        }
        func start(_ name: String) throws -> [Double] { try XCTUnwrap(keyframes(name).first?["s"] as? [Double]) }
        func end(_ name: String) throws -> [Double] { try XCTUnwrap(keyframes(name).last?["s"] as? [Double]) }
        let parkedY = -235.0
        for k in -12...28 {
            let before = k - 11
            guard layers.contains(where: { $0["nm"] as? String == "bead \(before)" }) else { continue }
            let a = try end("bead \(k)"), b = try start("bead \(before)")
            if a[1] <= parkedY + 5 && b[1] <= parkedY + 5 { continue } // hidden at the feed point
            XCTAssertEqual(a[0], b[0], accuracy: 1.5, "bead \(k)")
            XCTAssertEqual(a[1], b[1], accuracy: 1.5, "bead \(k)")
        }
        XCTAssertNotNil(layers.first { $0["nm"] as? String == "bead -18" })
        XCTAssertNotNil(layers.first { $0["nm"] as? String == "bead 29" })
    }
}

/// Account deletion: retry after re-authentication, sanitised messages, and the local wipe.
@MainActor
final class AccountDeletionTests: XCTestCase {
    private let authDomain = "FIRAuthErrorDomain"

    func testRequiresRecentLoginTriggersReauthenticationAndRetry() {
        // FIRAuthErrorCodeRequiresRecentLogin = 17014, FIRAuthErrorCodeUserTokenExpired = 17021.
        XCTAssertTrue(AuthStore.shouldReauthenticateAndRetryDeletion(after: NSError(domain: authDomain, code: 17014)))
        XCTAssertTrue(AuthStore.shouldReauthenticateAndRetryDeletion(after: NSError(domain: authDomain, code: 17021)))
    }

    func testOtherErrorsDoNotRetry() {
        XCTAssertFalse(AuthStore.shouldReauthenticateAndRetryDeletion(after: NSError(domain: authDomain, code: 17020)))
        XCTAssertFalse(AuthStore.shouldReauthenticateAndRetryDeletion(after: NSError(domain: NSURLErrorDomain, code: 17014)))
    }

    func testDeletionMessagesNeverShowRawSDKText() {
        let secret = "INTERNAL projects/rosary-guide uid=abc123 stack"
        let info = [NSLocalizedDescriptionKey: secret]
        for error in [
            NSError(domain: "FIRFirestoreErrorDomain", code: 7, userInfo: info),
            NSError(domain: authDomain, code: 17999, userInfo: info),
            NSError(domain: NSURLErrorDomain, code: -1, userInfo: info)
        ] {
            let message = AuthStore.deleteAccountMessage(for: error)
            XCTAssertFalse(message.contains("INTERNAL"), message)
            XCTAssertFalse(message.contains("abc123"), message)
            XCTAssertFalse(message.isEmpty)
        }
        XCTAssertTrue(AuthStore.deleteAccountMessage(for: NSError(domain: authDomain, code: 17014, userInfo: info))
            .contains("confirm your sign-in"))
    }

    func testWipeLocalDataClearsDefaultsKeychainAndFiles() throws {
        let suite = "rg.tests.wipe.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defaults.set(Data([1, 2, 3]), forKey: "offer.intentions.someUID")
        defaults.set(Data([4]), forKey: "sync.progress.otherUID")
        defaults.set(true, forKey: "onboarding.completed")
        defaults.set("blue", forKey: "settings.appIcon")
        defaults.set(true, forKey: "settings.appearance.defaultResolved")

        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(suite, isDirectory: true)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try Data("cached".utf8).write(to: folder.appendingPathComponent("cache.bin"))

        var keychainCleared = false
        AccountDeletion.wipeLocalData(
            defaults: defaults,
            domain: suite,
            clearKeychain: { keychainCleared = true },
            directories: [folder]
        )

        XCTAssertNil(defaults.object(forKey: "offer.intentions.someUID"))
        XCTAssertNil(defaults.object(forKey: "sync.progress.otherUID"))
        XCTAssertNil(defaults.object(forKey: "onboarding.completed"))
        XCTAssertEqual(defaults.string(forKey: "settings.appIcon"), "blue")
        XCTAssertTrue(defaults.bool(forKey: "settings.appearance.defaultResolved"))
        XCTAssertTrue(keychainCleared)
        XCTAssertEqual(try FileManager.default.contentsOfDirectory(atPath: folder.path), [])

        defaults.removePersistentDomain(forName: suite)
        try? FileManager.default.removeItem(at: folder)
    }
}

/// The app's own privacy manifest says what the app really does.
final class PrivacyManifestTests: XCTestCase {
    private func manifest() throws -> [String: Any] {
        let url = try XCTUnwrap(Bundle(for: AccountDeletionTests.self).url(forResource: "PrivacyInfo", withExtension: "xcprivacy")
            ?? Bundle.main.url(forResource: "PrivacyInfo", withExtension: "xcprivacy"))
        let data = try Data(contentsOf: url)
        return try XCTUnwrap(PropertyListSerialization.propertyList(from: data, format: nil) as? [String: Any])
    }

    func testNoTracking() throws {
        let plist = try manifest()
        XCTAssertEqual(plist["NSPrivacyTracking"] as? Bool, false)
        XCTAssertEqual((plist["NSPrivacyTrackingDomains"] as? [Any])?.count, 0)
        for item in plist["NSPrivacyCollectedDataTypes"] as? [[String: Any]] ?? [] {
            XCTAssertEqual(item["NSPrivacyCollectedDataTypeTracking"] as? Bool, false)
            XCTAssertEqual(item["NSPrivacyCollectedDataTypePurposes"] as? [String],
                           ["NSPrivacyCollectedDataTypePurposeAppFunctionality"])
        }
    }

    func testDeclaresWhatTheAppCollects() throws {
        let types = Set((try manifest()["NSPrivacyCollectedDataTypes"] as? [[String: Any]] ?? [])
            .compactMap { $0["NSPrivacyCollectedDataType"] as? String })
        for expected in ["UserID", "OtherUserContent", "SensitiveInfo", "EmailAddress", "Name", "DeviceID"] {
            XCTAssertTrue(types.contains("NSPrivacyCollectedDataType" + expected), expected)
        }
    }

    func testNoAdvertisingOrAnalyticsKeysInInfoPlist() {
        let info = Bundle.main.infoDictionary ?? [:]
        XCTAssertNil(info["NSAppTransportSecurity"])
        XCTAssertNil(info["NSUserTrackingUsageDescription"])
        XCTAssertNil(info["GADApplicationIdentifier"])
    }
}

/// The update's one-time app tour (1.593): it runs over the app first, for everyone; then the
/// sign-in screen for anyone not signed in; then the app.
@MainActor
final class GuideTourUpdateTests: XCTestCase {
    enum Screen: Equatable { case tour(GuideTourStep), signIn, app }

    private func freshDefaults(_ name: String = #function) -> UserDefaults {
        let suite = "GuideTourUpdateTests.\(name)"
        let defaults = UserDefaults(suiteName: suite)!
        defaults.removePersistentDomain(forName: suite)
        return defaults
    }

    /// One cold launch, as RosaryGuideApp and RootView run it: arm the tour, a restored
    /// session marks onboarding done, then the tour starts if it is owed.
    private func launch(_ defaults: UserDefaults, signedIn: Bool = false, explicitSkip: Bool = false) -> GuideTourStore {
        let store = GuideTourStore(defaults: defaults)
        store.armIfNeeded(explicitSkip: explicitSkip)
        if signedIn { defaults.set(true, forKey: GuideTourKeys.onboardingCompleted) }
        store.startIfNeeded(explicitSkip: explicitSkip)
        return store
    }

    private func screen(_ store: GuideTourStore, _ defaults: UserDefaults, signedIn: Bool = false) -> Screen {
        let showsApp = LaunchGate.showsApp(
            didCompleteOnboarding: defaults.bool(forKey: GuideTourKeys.onboardingCompleted),
            isSignedIn: signedIn, signedInThisLaunch: false, tourPending: store.isPending)
        guard showsApp else { return .signIn }
        if let step = store.step { return .tour(step) }
        return .app
    }

    private func existingGuest(_ name: String = #function) -> UserDefaults {
        let defaults = freshDefaults(name)
        defaults.set(true, forKey: "onboarding.completed")
        defaults.set(Data([1, 2]), forKey: "offer.intentions.guest")
        defaults.set(Data([3]), forKey: "session.history")
        defaults.set("light", forKey: "settings.appearance")
        return defaults
    }

    private func walkTour(_ store: GuideTourStore, _ defaults: UserDefaults, signedIn: Bool) -> [Screen] {
        var seen: [Screen] = []
        while store.isActive {
            seen.append(screen(store, defaults, signedIn: signedIn))
            store.next()
        }
        return seen
    }

    func testExistingGuestSeesTourOnceThenSignInScreenThenApp() {
        let defaults = existingGuest()
        let store = launch(defaults)
        XCTAssertEqual(walkTour(store, defaults, signedIn: false),
                       [.tour(.today), .tour(.learn), .tour(.feasts), .tour(.profile)])
        XCTAssertEqual(screen(store, defaults), .signIn, "Guests see the sign-in screen after the tour")
        // Continue as guest finishes onboarding (RosaryGuideApp's OnboardingView completion).
        defaults.set(true, forKey: "onboarding.completed")
        XCTAssertEqual(screen(store, defaults), .app)
        // Data is kept.
        XCTAssertEqual(defaults.data(forKey: "offer.intentions.guest"), Data([1, 2]))
        XCTAssertEqual(defaults.data(forKey: "session.history"), Data([3]))
        XCTAssertEqual(defaults.string(forKey: "settings.appearance"), "light")
        // Later launches: straight to the app, no tour.
        for _ in 0..<3 {
            let later = launch(defaults)
            XCTAssertEqual(screen(later, defaults), .app)
        }
    }

    func testSignedInExistingUserSeesTourThenGoesStraightToTheApp() {
        let defaults = existingGuest()
        let store = launch(defaults, signedIn: true)
        XCTAssertEqual(screen(store, defaults, signedIn: true), .tour(.today))
        store.finish() // Skip tour
        XCTAssertEqual(screen(store, defaults, signedIn: true), .app, "No sign-in screen when already signed in")
        let later = launch(defaults, signedIn: true)
        XCTAssertEqual(screen(later, defaults, signedIn: true), .app)
        // A signed-in user whose flag was never saved is the same.
        let noFlag = freshDefaults("noFlag")
        let s2 = launch(noFlag, signedIn: true)
        XCTAssertEqual(screen(s2, noFlag, signedIn: true), .tour(.today))
        s2.finish()
        XCTAssertEqual(screen(s2, noFlag, signedIn: true), .app)
    }

    func testLaterLaunchesSkipTheTour() {
        let defaults = existingGuest()
        launch(defaults).finish()
        defaults.set(true, forKey: "onboarding.completed")
        for signedIn in [false, true, false] {
            let later = launch(defaults, signedIn: signedIn)
            XCTAssertNil(later.step)
            XCTAssertFalse(later.isPending)
            XCTAssertEqual(screen(later, defaults, signedIn: signedIn), .app)
        }
        XCTAssertTrue(defaults.bool(forKey: GuideTourKeys.completed))
    }

    func testQuittingPartwayShowsTheTourAgainNextLaunch() {
        for signedIn in [false, true] {
            let defaults = existingGuest("quit-\(signedIn)")
            let first = launch(defaults, signedIn: signedIn)
            first.next(); first.next()
            XCTAssertEqual(screen(first, defaults, signedIn: signedIn), .tour(.feasts))
            // Quit: the next launch starts the tour again from the first step.
            let second = launch(defaults, signedIn: signedIn)
            XCTAssertEqual(screen(second, defaults, signedIn: signedIn), .tour(.today))
            second.finish()
            XCTAssertEqual(screen(second, defaults, signedIn: signedIn), signedIn ? .app : .signIn)
        }
    }

    func testQuittingOnTheSignInScreenAfterTheTourDoesNotRepeatTheTour() {
        let defaults = existingGuest()
        launch(defaults).finish()
        let next = launch(defaults)
        XCTAssertEqual(screen(next, defaults), .signIn)
    }

    func testFreshInstallGetsTourThenSignInScreenWithNoIntroSlides() {
        let defaults = freshDefaults()
        let store = launch(defaults)
        XCTAssertEqual(screen(store, defaults), .tour(.today))
        // Arming removes the flag rather than writing false, so it is still a first use.
        XCTAssertNil(defaults.object(forKey: "onboarding.completed"))
        XCTAssertFalse(SettingsStore.hasPriorUseData(defaults: defaults))
        store.finish()
        XCTAssertEqual(screen(store, defaults), .signIn)
        defaults.set(true, forKey: "onboarding.completed")
        XCTAssertEqual(screen(store, defaults), .app)
    }

    func testExplicitDebugArgumentSkipsTheTour() {
        let defaults = existingGuest()
        let store = launch(defaults, explicitSkip: true)
        XCTAssertNil(store.step)
        XCTAssertFalse(store.isPending)
        XCTAssertFalse(defaults.bool(forKey: GuideTourKeys.armedMarker))
        XCTAssertTrue(defaults.bool(forKey: "onboarding.completed"))
        XCTAssertEqual(screen(store, defaults), .app)
        // Even when an earlier plain launch armed it, the argument still keeps it off screen.
        let armed = existingGuest("armed")
        _ = GuideTourStore(defaults: armed).armIfNeeded()
        let skipped = GuideTourStore(defaults: armed)
        skipped.startIfNeeded(explicitSkip: true)
        XCTAssertNil(skipped.step)
    }

    func testSignOutStillReturnsToTheSignInScreen() {
        let defaults = existingGuest()
        let store = launch(defaults, signedIn: true)
        store.finish()
        XCTAssertEqual(screen(store, defaults, signedIn: true), .app)
        XCTAssertTrue(LaunchGate.returnsToOnboarding(previousUserID: "uid", userID: nil))
        // Signing out sets the flag false (RosaryGuideApp); the tour does not run again.
        defaults.set(false, forKey: "onboarding.completed")
        let next = launch(defaults)
        XCTAssertEqual(screen(next, defaults), .signIn)
        XCTAssertNil(next.step)
    }

    func testDeleteAccountKeepsTheMarkerSoTheTourDoesNotRepeat() {
        XCTAssertTrue(AccountDeletion.keptDefaultsKeys.contains(GuideTourKeys.armedMarker))
        let defaults = existingGuest()
        launch(defaults).finish()
        // The wipe leaves only the kept keys.
        for key in defaults.dictionaryRepresentation().keys where !AccountDeletion.keptDefaultsKeys.contains(key) {
            defaults.removeObject(forKey: key)
        }
        let next = launch(defaults)
        XCTAssertNil(next.step)
        XCTAssertEqual(screen(next, defaults), .signIn)
    }

    func testReplayFromSettingsDoesNotChangeTheUpdateState() {
        let defaults = existingGuest()
        launch(defaults).finish()
        defaults.set(true, forKey: "onboarding.completed")
        let store = GuideTourStore(defaults: defaults)
        store.start()
        XCTAssertEqual(screen(store, defaults), .tour(.today))
        store.back()
        XCTAssertEqual(store.step, .today)
        store.finish()
        XCTAssertEqual(screen(store, defaults), .app)
    }

    func testTourStepsMapToTabs() {
        let tabs: [AppTab] = GuideTourStep.allCases.map { $0.tab }
        XCTAssertEqual(tabs, [AppTab.today, AppTab.pray, AppTab.calendar, AppTab.intentions])
        for step in GuideTourStep.allCases {
            // "Church" is a proper noun.
            let title: String = step.title.replacingOccurrences(of: "Church", with: "church")
            let first = String(title.prefix(1))
            XCTAssertEqual(first, first.uppercased())
            let rest = Array(title.dropFirst())
            XCTAssertFalse(rest.contains(where: { (c: Character) in c.isUppercase }), "Sentence case: " + title)
        }
    }
}
