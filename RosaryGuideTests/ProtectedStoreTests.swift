import XCTest
import FirebaseFirestore
@testable import RosaryGuide

/// Private data moves out of UserDefaults into protected files without loss.
@MainActor
final class ProtectedStoreTests: XCTestCase {
    private final class NoListener: NSObject, ListenerRegistration {
        func remove() {}
    }

    private final class LocalRepository: IntentionRepository {
        func listen(uid: String, onChange: @escaping (Result<IntentionSnapshot, Error>) -> Void) -> ListenerRegistration { NoListener() }
        func upsert(_ intention: OfferIntention, uid: String) async throws {}
        func delete(id: UUID, uid: String) async throws {}
        func fetchAll(uid: String) async throws -> [OfferIntention] { [] }
        func deleteAll(uid: String) async throws {}
        func clearLocalCache() async throws {}
    }

    private var suites: [String] = []

    private func freshDefaults() -> UserDefaults {
        let name = "ProtectedStoreTests.\(UUID().uuidString)"
        suites.append(name)
        return UserDefaults(suiteName: name)!
    }

    override func tearDown() {
        for name in suites {
            if let defaults = UserDefaults(suiteName: name) {
                ProtectedStore.shared(for: defaults).removeAll()
                defaults.removePersistentDomain(forName: name)
            }
        }
        suites = []
        super.tearDown()
    }

    private func store(directory: URL, legacy: UserDefaults) -> ProtectedStore {
        ProtectedStore(directory: directory, legacy: legacy)
    }

    private func tempDirectory() -> URL {
        FileManager.default.temporaryDirectory.appendingPathComponent("ProtectedStoreTests-\(UUID().uuidString)", isDirectory: true)
    }

    func testOnlyPrivateNamespacesAreProtected() {
        XCTAssertTrue(ProtectedStore.isProtectedKey("offer.intentions"))
        XCTAssertTrue(ProtectedStore.isProtectedKey("offer.intentions.uid123"))
        XCTAssertTrue(ProtectedStore.isProtectedKey("session.completedDayKeys"))
        XCTAssertTrue(ProtectedStore.isProtectedKey("sync.progress.uid123"))
        XCTAssertFalse(ProtectedStore.isProtectedKey("offer.hideIntentionText"), "@AppStorage setting stays in UserDefaults")
        XCTAssertFalse(ProtectedStore.isProtectedKey("settings.appearance"))
        XCTAssertFalse(ProtectedStore.isProtectedKey("onboarding.completed"))
    }

    func testMigrationMovesEveryPrivateValueAndKeepsSettings() throws {
        let defaults = freshDefaults()
        let intentions = Data("[{\"title\":\"For Mum\"}]".utf8)
        defaults.set(intentions, forKey: "offer.intentions.uid1")
        defaults.set(["2026-12-01", "2026-12-02"], forKey: "session.completedDayKeys")
        defaults.set(["11111111-1111-4111-8111-111111111111": 1_790_000_000.0], forKey: "offer.deletedIDs.uid1")
        defaults.set(1_790_000_123.5, forKey: "session.changedAt")
        defaults.set("uid1", forKey: "sync.activeOwner")
        defaults.set(true, forKey: "offer.hideIntentionText")
        defaults.set("dark", forKey: "settings.appearance")

        let directory = tempDirectory()
        let protected = store(directory: directory, legacy: defaults)
        XCTAssertEqual(protected.migrateLegacyValues(), 5)

        for key in ["offer.intentions.uid1", "session.completedDayKeys", "offer.deletedIDs.uid1", "session.changedAt", "sync.activeOwner"] {
            XCTAssertNil(defaults.object(forKey: key), "\(key) left UserDefaults")
            XCTAssertTrue(FileManager.default.fileExists(atPath: protected.fileURL(for: key).path), key)
        }
        XCTAssertEqual(defaults.object(forKey: "offer.hideIntentionText") as? Bool, true)
        XCTAssertEqual(defaults.string(forKey: "settings.appearance"), "dark")

        // A fresh instance (next launch) reads the same values back from the files.
        let relaunched = store(directory: directory, legacy: defaults)
        XCTAssertEqual(relaunched.data(forKey: "offer.intentions.uid1"), intentions)
        XCTAssertEqual(relaunched.stringArray(forKey: "session.completedDayKeys"), ["2026-12-01", "2026-12-02"])
        XCTAssertEqual(relaunched.dictionary(forKey: "offer.deletedIDs.uid1") as? [String: Double],
                       ["11111111-1111-4111-8111-111111111111": 1_790_000_000.0])
        XCTAssertEqual(relaunched.double(forKey: "session.changedAt"), 1_790_000_123.5)
        XCTAssertEqual(relaunched.string(forKey: "sync.activeOwner"), "uid1")
        try? FileManager.default.removeItem(at: directory)
    }

    func testMigrationIsIdempotent() {
        let defaults = freshDefaults()
        defaults.set(Data([1, 2, 3]), forKey: "offer.intentions")
        let directory = tempDirectory()
        let protected = store(directory: directory, legacy: defaults)
        XCTAssertEqual(protected.migrateLegacyValues(), 1)
        XCTAssertEqual(protected.migrateLegacyValues(), 0)
        XCTAssertEqual(store(directory: directory, legacy: defaults).migrateLegacyValues(), 0)
        XCTAssertEqual(store(directory: directory, legacy: defaults).data(forKey: "offer.intentions"), Data([1, 2, 3]))
        try? FileManager.default.removeItem(at: directory)
    }

    func testInterruptedMigrationKeepsTheFileAndDropsTheStaleCopy() {
        let defaults = freshDefaults()
        let directory = tempDirectory()
        let first = store(directory: directory, legacy: defaults)
        first.set(Data([9]), forKey: "offer.intentions.uid1")
        // As if a crash left the old UserDefaults copy behind after the file was written.
        defaults.set(Data([1]), forKey: "offer.intentions.uid1")

        let relaunched = store(directory: directory, legacy: defaults)
        relaunched.migrateLegacyValues()
        XCTAssertEqual(relaunched.data(forKey: "offer.intentions.uid1"), Data([9]))
        XCTAssertNil(defaults.object(forKey: "offer.intentions.uid1"))
        try? FileManager.default.removeItem(at: directory)
    }

    func testFailedWriteKeepsTheOldCopy() throws {
        let defaults = freshDefaults()
        defaults.set(Data([4, 5]), forKey: "offer.intentions")
        // A plain file where the folder should be: nothing can be written there.
        let blocked = tempDirectory()
        try Data("x".utf8).write(to: blocked)
        let protected = store(directory: blocked, legacy: defaults)
        XCTAssertEqual(protected.migrateLegacyValues(), 0)
        XCTAssertEqual(defaults.data(forKey: "offer.intentions"), Data([4, 5]), "Nothing removed until the new copy is verified")
        XCTAssertEqual(protected.data(forKey: "offer.intentions"), Data([4, 5]), "Still readable")
        try? FileManager.default.removeItem(at: blocked)
    }

    func testSetRemoveAndRemoveAll() {
        let defaults = freshDefaults()
        let directory = tempDirectory()
        let protected = store(directory: directory, legacy: defaults)
        protected.set(["a"], forKey: "session.completedDayKeys")
        protected.set(Data([1]), forKey: "offer.intentions")
        XCTAssertTrue(protected.hasStoredData)
        protected.set(nil, forKey: "session.completedDayKeys")
        XCTAssertNil(protected.object(forKey: "session.completedDayKeys"))
        XCTAssertFalse(FileManager.default.fileExists(atPath: protected.fileURL(for: "session.completedDayKeys").path))
        defaults.set(Data([2]), forKey: "sync.progress.x")
        protected.removeAll()
        XCTAssertNil(protected.object(forKey: "offer.intentions"))
        XCTAssertNil(defaults.object(forKey: "sync.progress.x"))
        XCTAssertFalse(FileManager.default.fileExists(atPath: directory.path))
        XCTAssertFalse(store(directory: directory, legacy: defaults).hasStoredData)
    }

    func testKeysWithUnusualCharactersStayInsideTheFolder() {
        let protected = store(directory: tempDirectory(), legacy: freshDefaults())
        let url = protected.fileURL(for: "offer.intentions.../../evil uid")
        XCTAssertEqual(url.deletingLastPathComponent().deletingLastPathComponent().standardizedFileURL,
                       protected.directory.standardizedFileURL)
        XCTAssertFalse(url.lastPathComponent.contains("/"))
    }

    func testFilesUseDataProtection() throws {
        let directory = tempDirectory()
        let protected = store(directory: directory, legacy: freshDefaults())
        protected.set(Data([1]), forKey: "offer.intentions")
        let attributes = try FileManager.default.attributesOfItem(atPath: protected.fileURL(for: "offer.intentions").path)
        // The simulator does not report protection classes; devices do.
        if let protection = attributes[.protectionKey] as? FileProtectionType {
            XCTAssertEqual(protection, .completeUntilFirstUserAuthentication)
        }
        try? FileManager.default.removeItem(at: directory)
    }

    // MARK: Stores

    func testExistingGuestIntentionsSurviveTheUpdate() throws {
        let defaults = freshDefaults()
        let item = OfferIntention(title: "For Dad", createdAt: Date(timeIntervalSince1970: 1_790_000_000))
        defaults.set(try JSONEncoder().encode([item]), forKey: "offer.intentions")

        let store = OfferStore(defaults: defaults, repository: LocalRepository())
        XCTAssertEqual(store.intentions.map(\.title), ["For Dad"])
        XCTAssertNil(defaults.object(forKey: "offer.intentions"), "Intention text is no longer in UserDefaults")

        let relaunched = OfferStore(defaults: defaults, repository: LocalRepository())
        XCTAssertEqual(relaunched.intentions.map(\.id), [item.id])
    }

    func testExistingAccountCopyAndNewEditsStayProtected() throws {
        let defaults = freshDefaults()
        let item = OfferIntention(title: "Healing", createdAt: Date(timeIntervalSince1970: 1_790_000_000))
        defaults.set(try JSONEncoder().encode([item]), forKey: "offer.intentions.uidA")
        defaults.set("uidA", forKey: "offer.activeOwner")

        let store = OfferStore(defaults: defaults, repository: LocalRepository())
        XCTAssertEqual(store.intentions.map(\.title), ["Healing"])
        store.configureSync(for: nil)
        _ = store.add(title: "Peace", pin: false)
        let keys = defaults.dictionaryRepresentation().keys
        XCTAssertFalse(keys.contains { ProtectedStore.isProtectedKey($0) }, "No private keys written to UserDefaults")
        XCTAssertEqual(Set(OfferStore(defaults: defaults, repository: LocalRepository()).intentions.map(\.title)), ["Healing", "Peace"])
    }

    func testPrayerProgressMovesAndPriorUseIsStillDetected() {
        let defaults = freshDefaults()
        defaults.set(["2026-12-10"], forKey: "session.completedDayKeys")
        let session = SessionStore(defaults: defaults)
        XCTAssertTrue(session.completedDayKeys.contains("2026-12-10"))
        XCTAssertNil(defaults.object(forKey: "session.completedDayKeys"))
        XCTAssertTrue(SettingsStore.hasPriorUseData(defaults: defaults), "Moved data still counts as prior use")
    }

    func testAccountDeletionWipeClearsProtectedFiles() {
        let defaults = freshDefaults()
        let protected = ProtectedStore.shared(for: defaults)
        protected.set(Data([1]), forKey: "offer.intentions.uidA")
        protected.set(["2026-12-10"], forKey: "session.completedDayKeys")
        let suiteName = suites.last!
        AccountDeletion.wipeLocalData(defaults: defaults, domain: suiteName, clearKeychain: {}, directories: [])
        XCTAssertFalse(protected.hasStoredData)
        XCTAssertFalse(FileManager.default.fileExists(atPath: protected.directory.path))
    }
}

/// Backups: account files in Private/accounts (excluded), guest files in Private/guest.
@MainActor
final class ProtectedStoreBackupTests: XCTestCase {
    private func tempDirectory() -> URL {
        FileManager.default.temporaryDirectory.appendingPathComponent("ProtectedStoreBackupTests-\(UUID().uuidString)", isDirectory: true)
    }

    private func freshDefaults() -> UserDefaults {
        UserDefaults(suiteName: "ProtectedStoreBackupTests.\(UUID().uuidString)")!
    }

    private func isExcluded(_ url: URL) -> Bool {
        (try? url.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup) ?? false
    }

    func testScopes() {
        XCTAssertEqual(ProtectedStore.scope(of: "offer.intentions"), .guest)
        XCTAssertEqual(ProtectedStore.scope(of: "offer.archivedIDs.guest"), .guest)
        XCTAssertEqual(ProtectedStore.scope(of: "offer.intentions.uidA"), .account)
        XCTAssertEqual(ProtectedStore.scope(of: "offer.deletedIDs.uidA"), .account)
        XCTAssertEqual(ProtectedStore.scope(of: "sync.progress.uidA"), .account)
        XCTAssertEqual(ProtectedStore.scope(of: "session.localJourney.uidA"), .account)
        XCTAssertEqual(ProtectedStore.scope(of: "sync.activeOwner"), .account)
        XCTAssertEqual(ProtectedStore.scope(of: "offer.activeOwner"), .account)
        XCTAssertEqual(ProtectedStore.scope(of: "session.completedDayKeys"), .live)
        XCTAssertEqual(ProtectedStore.scope(of: "session.prayer"), .live)
    }

    func testAccountFilesAreExcludedAndGuestFilesAreBackedUp() {
        let directory = tempDirectory()
        let store = ProtectedStore(directory: directory, legacy: freshDefaults())
        store.set(Data([1]), forKey: "offer.intentions")
        store.set(Data([2]), forKey: "offer.intentions.uidA")
        XCTAssertEqual(store.fileURL(for: "offer.intentions").deletingLastPathComponent().lastPathComponent, "guest")
        XCTAssertEqual(store.fileURL(for: "offer.intentions.uidA").deletingLastPathComponent().lastPathComponent, "accounts")
        XCTAssertTrue(isExcluded(store.accountsDirectory))
        XCTAssertFalse(isExcluded(store.guestDirectory))
        XCTAssertFalse(isExcluded(store.directory))
        try? FileManager.default.removeItem(at: directory)
    }

    func testLiveDataFollowsTheActiveAccount() {
        let directory = tempDirectory()
        let store = ProtectedStore(directory: directory, legacy: freshDefaults())
        store.set(["2026-12-10"], forKey: "session.completedDayKeys")
        XCTAssertTrue(FileManager.default.fileExists(atPath: store.guestDirectory.appendingPathComponent("session.completedDayKeys.plist").path))

        store.set("uidA", forKey: "sync.activeOwner")
        XCTAssertTrue(store.liveDataBelongsToAccount)
        XCTAssertTrue(FileManager.default.fileExists(atPath: store.accountsDirectory.appendingPathComponent("session.completedDayKeys.plist").path))
        XCTAssertFalse(FileManager.default.fileExists(atPath: store.guestDirectory.appendingPathComponent("session.completedDayKeys.plist").path))
        XCTAssertEqual(ProtectedStore(directory: directory, legacy: freshDefaults()).stringArray(forKey: "session.completedDayKeys"), ["2026-12-10"])

        store.removeObject(forKey: "sync.activeOwner")
        XCTAssertFalse(store.liveDataBelongsToAccount)
        XCTAssertEqual(store.stringArray(forKey: "session.completedDayKeys"), ["2026-12-10"])
        XCTAssertTrue(FileManager.default.fileExists(atPath: store.guestDirectory.appendingPathComponent("session.completedDayKeys.plist").path))
        try? FileManager.default.removeItem(at: directory)
    }

    func testSingleFolderLayoutMigratesWithVerification() throws {
        let defaults = freshDefaults()
        let directory = tempDirectory()
        // Lay files out as the first protected build did, all directly in Private.
        let old = ProtectedStore(directory: directory, legacy: defaults)
        old.set(Data([7]), forKey: "offer.intentions")
        old.set(Data([8]), forKey: "offer.intentions.uidA")
        old.set("uidA", forKey: "sync.activeOwner")
        old.set(["2026-12-11"], forKey: "session.completedDayKeys")
        let fm = FileManager.default
        for folder in [old.guestDirectory, old.accountsDirectory] {
            for name in try fm.contentsOfDirectory(atPath: folder.path) {
                try fm.moveItem(at: folder.appendingPathComponent(name), to: directory.appendingPathComponent(name))
            }
            try fm.removeItem(at: folder)
        }
        // An interrupted earlier run already copied one file.
        try fm.createDirectory(at: old.guestDirectory, withIntermediateDirectories: true)
        try fm.copyItem(at: directory.appendingPathComponent("offer.intentions.plist"),
                        to: old.guestDirectory.appendingPathComponent("offer.intentions.plist"))

        let migrated = ProtectedStore(directory: directory, legacy: defaults)
        let leftovers = try fm.contentsOfDirectory(atPath: directory.path).filter { $0.hasSuffix(".plist") }
        XCTAssertEqual(leftovers, [], "Originals removed once copies verified")
        XCTAssertEqual(migrated.data(forKey: "offer.intentions"), Data([7]))
        XCTAssertEqual(migrated.data(forKey: "offer.intentions.uidA"), Data([8]))
        XCTAssertEqual(migrated.stringArray(forKey: "session.completedDayKeys"), ["2026-12-11"])
        XCTAssertTrue(fm.fileExists(atPath: migrated.accountsDirectory.appendingPathComponent("session.completedDayKeys.plist").path),
                      "Live data of an active account goes to accounts")
        XCTAssertTrue(isExcluded(migrated.accountsDirectory))
        // Running again changes nothing.
        let again = ProtectedStore(directory: directory, legacy: defaults)
        XCTAssertEqual(again.data(forKey: "offer.intentions.uidA"), Data([8]))
        try? fm.removeItem(at: directory)
    }
}

/// Sign-out removes that account's local copy and leaves guest data alone.
@MainActor
final class SignOutClearsLocalCopyTests: XCTestCase {
    private final class NoListener: NSObject, ListenerRegistration {
        func remove() {}
    }

    private final class LocalRepository: IntentionRepository {
        var clearedCache = false
        func listen(uid: String, onChange: @escaping (Result<IntentionSnapshot, Error>) -> Void) -> ListenerRegistration { NoListener() }
        func upsert(_ intention: OfferIntention, uid: String) async throws {}
        func delete(id: UUID, uid: String) async throws {}
        func fetchAll(uid: String) async throws -> [OfferIntention] { [] }
        func deleteAll(uid: String) async throws {}
        func clearLocalCache() async throws { clearedCache = true }
    }

    private func freshDefaults() -> UserDefaults {
        UserDefaults(suiteName: "SignOutClearsLocalCopyTests.\(UUID().uuidString)")!
    }

    func testIntentionsLeaveTheDeviceAndGuestCopyStays() async throws {
        let defaults = freshDefaults()
        let protected = ProtectedStore.shared(for: defaults)
        let guest = OfferIntention(title: "Guest intention", createdAt: Date(timeIntervalSince1970: 1_790_000_000))
        let mine = OfferIntention(title: "Account intention", createdAt: Date(timeIntervalSince1970: 1_790_000_000))
        protected.set(try JSONEncoder().encode([guest]), forKey: "offer.intentions")
        protected.set(try JSONEncoder().encode([mine]), forKey: "offer.intentions.uidA")
        protected.set(["x"], forKey: "offer.syncedIDs.uidA")
        protected.set("uidA", forKey: "offer.activeOwner")
        let repository = LocalRepository()
        let store = OfferStore(defaults: defaults, repository: repository)
        XCTAssertEqual(store.intentions.map(\.title), ["Account intention"])

        store.clearLocalCopyAfterSignOut(uid: "uidA", clearFirestoreCache: true)
        XCTAssertEqual(store.intentions.map(\.title), ["Guest intention"])
        XCTAssertNil(protected.object(forKey: "offer.intentions.uidA"))
        XCTAssertNil(protected.object(forKey: "offer.syncedIDs.uidA"))
        XCTAssertNil(protected.object(forKey: "offer.activeOwner"))
        XCTAssertNotNil(protected.object(forKey: "offer.intentions"), "Guest data is left alone")
        try await Task.sleep(nanoseconds: 100_000_000)
        XCTAssertTrue(repository.clearedCache)

        let relaunched = OfferStore(defaults: defaults, repository: LocalRepository())
        XCTAssertEqual(relaunched.intentions.map(\.title), ["Guest intention"])
        protected.removeAll()
    }

    func testOfflineEditsKeepTheFirestoreCache() async throws {
        let defaults = freshDefaults()
        let repository = LocalRepository()
        let store = OfferStore(defaults: defaults, repository: repository)
        store.clearLocalCopyAfterSignOut(uid: "uidA", clearFirestoreCache: false)
        try await Task.sleep(nanoseconds: 100_000_000)
        XCTAssertFalse(repository.clearedCache)
        ProtectedStore.shared(for: defaults).removeAll()
    }

    func testPrayerHistoryAndSyncCopiesLeaveTheDevice() {
        let defaults = freshDefaults()
        let protected = ProtectedStore.shared(for: defaults)
        protected.set(Data([1]), forKey: "sync.preferences.uidA")
        protected.set(Data([2]), forKey: "sync.progress.uidA")
        protected.set("uidA", forKey: "sync.activeOwner")
        protected.set(["2026-12-12"], forKey: "session.completedDayKeys")
        let settings = SettingsStore(defaults: defaults)
        let session = SessionStore(defaults: defaults)
        XCTAssertTrue(session.completedDayKeys.contains("2026-12-12"))
        let sync = AccountSyncStore(settings: settings, session: session, appIcon: AppIconService(), defaults: defaults)

        sync.clearLocalCopyAfterSignOut(uid: "uidA")
        XCTAssertTrue(session.completedDayKeys.isEmpty)
        XCTAssertNil(protected.object(forKey: "sync.preferences.uidA"))
        XCTAssertNil(protected.object(forKey: "sync.progress.uidA"))
        XCTAssertNil(protected.object(forKey: "sync.activeOwner"))
        XCTAssertFalse(protected.liveDataBelongsToAccount)
        let accountFiles = (try? FileManager.default.contentsOfDirectory(atPath: protected.accountsDirectory.path)) ?? []
        XCTAssertEqual(accountFiles, [], "Nothing of the account is left on the device")
        XCTAssertTrue(SessionStore(defaults: defaults).completedDayKeys.isEmpty)
        protected.removeAll()
    }

    func testSignOutMessageSaysWhatHappens() {
        XCTAssertTrue(SignOutAlert.message.contains("stay saved in your account"))
        XCTAssertTrue(SignOutAlert.message.contains("removed from this device"))
    }
}
