import Foundation

/// Private on-device data, kept in files with iOS Data Protection instead of UserDefaults:
/// intentions and their sync bookkeeping (`offer.*`), prayer history, the Rosary in progress
/// and milestones (`session.*`), and each account's synced preferences and progress (`sync.*`).
///
/// Religious belief is sensitive information, so none of it sits in the plain preferences
/// plist any more. Each key is one small file under Application Support/Private, written
/// atomically with `completeUntilFirstUserAuthentication`. Not `.complete`: iOS can prewarm
/// or start the app while the phone is locked and the stores read this data as they start;
/// with `.complete` they would see nothing, and the next save could replace a real list
/// with an empty one. The files stay encrypted until the phone is first unlocked after a
/// restart, the same window UserDefaults had, and are never readable from another app.
///
/// The API mirrors the small part of UserDefaults the stores use, so moving a store over is a
/// type change. Values are property-list types, as with UserDefaults.
///
/// Migration (first launch after the update, and any later launch that finds leftovers):
/// every UserDefaults key in these namespaces is written to its file, read back and checked,
/// and only then removed from UserDefaults. Interrupted at any point, the old copy is still
/// there and the next launch finishes the job. When both copies exist, the file wins: it is
/// the one this build reads and writes.
///
/// Backups: files live in two folders. `Private/accounts` holds everything that belongs to a
/// signed-in account (each account's copies, and the live prayer data while an account is
/// active). It is excluded from iCloud and computer backups: the account's cloud copy is the
/// backup, and it downloads again after a restore. `Private/guest` holds guest data, which
/// exists only on this device, so it stays in backups. Files from the older single-folder
/// layout move into these folders on launch, each copied and checked before the old file goes.
final class ProtectedStore: @unchecked Sendable {
    static let protection: FileProtectionType = .completeUntilFirstUserAuthentication
    /// Folder name under Application Support.
    static let directoryName = "Private"
    static let guestFolderName = "guest"
    static let accountsFolderName = "accounts"
    /// UserDefaults key (only in non-standard suites, i.e. tests) naming that suite's folder.
    static let suiteDirectoryKey = "protectedStore.directoryID"
    /// Set while an account owns the live prayer data on this device (AccountSyncStore).
    static let liveOwnerKey = "sync.activeOwner"

    /// Keys stored here rather than in UserDefaults. `offer.hideIntentionText` is a setting
    /// that SwiftUI views read through `@AppStorage`, so it stays in UserDefaults.
    static func isProtectedKey(_ key: String) -> Bool {
        if key == "offer.hideIntentionText" { return false }
        return key.hasPrefix("offer.") || key.hasPrefix("session.") || key.hasPrefix("sync.")
    }

    /// Where a key's file lives.
    enum Scope: Equatable {
        /// One account's data: always in `accounts` (excluded from backups).
        case account
        /// Guest data: always in `guest` (backed up).
        case guest
        /// The live prayer data (history, Rosary in progress, milestones): in `accounts` while
        /// an account is active on this device, otherwise in `guest`.
        case live
    }

    private static let accountPrefixes = [
        "offer.intentions.", "offer.syncedIDs.", "offer.deletedIDs.", "offer.archivedIDs.",
        "offer.firestoreMigrated.", "sync.preferences.", "sync.progress.",
        "session.earnedMilestones.", "session.localJourney."
    ]
    /// Which account owns what. Account data, so it leaves with the account's files.
    private static let ownerMarkers: Set<String> = ["sync.activeOwner", "offer.activeOwner", "session.milestoneOwner"]
    private static let guestKeys: Set<String> = ["offer.intentions", "offer.archivedIDs.guest"]

    static func scope(of key: String) -> Scope {
        if guestKeys.contains(key) { return .guest }
        if ownerMarkers.contains(key) { return .account }
        if accountPrefixes.contains(where: { key.hasPrefix($0) }) { return .account }
        return .live
    }

    let directory: URL
    var guestDirectory: URL { directory.appendingPathComponent(Self.guestFolderName, isDirectory: true) }
    var accountsDirectory: URL { directory.appendingPathComponent(Self.accountsFolderName, isDirectory: true) }
    private let legacy: UserDefaults
    private let lock = NSLock()
    /// Values read or written this run. `NSNull` marks a key known to be absent.
    private var cache: [String: Any] = [:]
    /// True while an account owns the live data (its marker file exists).
    private(set) var liveDataBelongsToAccount = false

    private static let registryLock = NSLock()
    private static var registry: [String: ProtectedStore] = [:]

    /// The app's store.
    static var standard: ProtectedStore { shared(for: .standard) }

    /// The store paired with `defaults`: Application Support/Private for `.standard`, and a
    /// folder of its own in the temporary directory for any other suite (tests). Migrates
    /// leftover UserDefaults keys each time it is asked for, so it is safe to call often.
    static func shared(for defaults: UserDefaults) -> ProtectedStore {
        let directory = directory(for: defaults)
        registryLock.lock()
        let store: ProtectedStore
        if let existing = registry[directory.path] {
            store = existing
        } else {
            store = ProtectedStore(directory: directory, legacy: defaults)
            registry[directory.path] = store
        }
        registryLock.unlock()
        store.migrateLegacyValues()
        return store
    }

    init(directory: URL, legacy: UserDefaults) {
        self.directory = directory
        self.legacy = legacy
        lock.lock()
        migrateSingleFolderLayout()
        liveDataBelongsToAccount = FileManager.default.fileExists(atPath: path(for: Self.liveOwnerKey, in: accountsDirectory).path)
        excludeAccountsFromBackup()
        lock.unlock()
    }

    private static func directory(for defaults: UserDefaults) -> URL {
        let fm = FileManager.default
        if defaults === UserDefaults.standard {
            let base = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            return base.appendingPathComponent(directoryName, isDirectory: true)
        }
        let id: String
        if let stored = defaults.string(forKey: suiteDirectoryKey) {
            id = stored
        } else {
            id = UUID().uuidString
            defaults.set(id, forKey: suiteDirectoryKey)
        }
        return fm.temporaryDirectory
            .appendingPathComponent("RosaryGuideProtectedStore", isDirectory: true)
            .appendingPathComponent(id, isDirectory: true)
    }

    // MARK: Reading

    func object(forKey key: String) -> Any? {
        lock.lock()
        defer { lock.unlock() }
        return value(forKey: key)
    }

    func data(forKey key: String) -> Data? { object(forKey: key) as? Data }
    func string(forKey key: String) -> String? { object(forKey: key) as? String }
    func array(forKey key: String) -> [Any]? { object(forKey: key) as? [Any] }
    func stringArray(forKey key: String) -> [String]? { object(forKey: key) as? [String] }
    func dictionary(forKey key: String) -> [String: Any]? { object(forKey: key) as? [String: Any] }

    func double(forKey key: String) -> Double {
        switch object(forKey: key) {
        case let value as Double: return value
        case let value as NSNumber: return value.doubleValue
        case let value as String: return Double(value) ?? 0
        default: return 0
        }
    }

    /// True when anything is stored here (for "has this device used the app before").
    var hasStoredData: Bool {
        lock.lock()
        defer { lock.unlock() }
        if cache.values.contains(where: { !($0 is NSNull) }) { return true }
        return [guestDirectory, accountsDirectory, directory].contains { folder in
            let names = (try? FileManager.default.contentsOfDirectory(atPath: folder.path)) ?? []
            return names.contains { $0.hasSuffix(Self.fileExtension) }
        }
    }

    // MARK: Writing

    /// Stores a property-list value, or removes the key for nil (like UserDefaults).
    func set(_ value: Any?, forKey key: String) {
        guard let value, !(value is NSNull) else {
            removeObject(forKey: key)
            return
        }
        lock.lock()
        defer { lock.unlock() }
        let url = fileURL(for: key)
        if cache[key] == nil, FileManager.default.fileExists(atPath: url.path), readFile(url) == nil {
            // The file is there but cannot be read yet (phone not unlocked since restart).
            // Writing now could replace real data with a value built from nothing.
            return
        }
        if write(value, to: url) {
            cache[key] = value
            legacy.removeObject(forKey: key)
            if key == Self.liveOwnerKey { relocateLiveFiles(toAccount: true) }
        }
    }

    func removeObject(forKey key: String) {
        lock.lock()
        defer { lock.unlock() }
        try? FileManager.default.removeItem(at: fileURL(for: key))
        legacy.removeObject(forKey: key)
        cache[key] = NSNull()
        if key == Self.liveOwnerKey { relocateLiveFiles(toAccount: false) }
    }

    /// Deletes every protected value (account deletion and tests).
    func removeAll() {
        lock.lock()
        defer { lock.unlock() }
        try? FileManager.default.removeItem(at: directory)
        for key in legacy.dictionaryRepresentation().keys where Self.isProtectedKey(key) {
            legacy.removeObject(forKey: key)
        }
        cache = [:]
        liveDataBelongsToAccount = false
    }

    // MARK: Migration

    /// Moves every protected key still in UserDefaults into its file. Idempotent.
    @discardableResult
    func migrateLegacyValues() -> Int {
        lock.lock()
        defer { lock.unlock() }
        var moved = 0
        let pending = Array(legacy.dictionaryRepresentation().filter { Self.isProtectedKey($0.key) })
        // The owner marker first, so live data lands in the right folder.
        let ordered = pending.filter { $0.key == Self.liveOwnerKey } + pending.filter { $0.key != Self.liveOwnerKey }
        for (key, value) in ordered {
            if migrate(key: key, value: value) { moved += 1 }
        }
        return moved
    }

    /// Writes one legacy value to its file and removes it from UserDefaults only once the
    /// file reads back identical. Returns true when UserDefaults no longer holds the key.
    private func migrate(key: String, value: Any) -> Bool {
        let url = fileURL(for: key)
        if FileManager.default.fileExists(atPath: url.path) {
            // Already migrated (an earlier run stopped before removing the old copy), or written
            // by this build since. The file is current; drop the stale copy once it reads.
            guard let current = readFile(url) else { return false }
            cache[key] = current
            legacy.removeObject(forKey: key)
            return true
        }
        guard write(value, to: url) else { return false }
        cache[key] = value
        legacy.removeObject(forKey: key)
        if key == Self.liveOwnerKey { relocateLiveFiles(toAccount: true) }
        return true
    }

    /// Files from the first protected build sat directly in `Private`. Copies each into its
    /// folder, checks the copy byte for byte, then removes the original. Safe to repeat.
    private func migrateSingleFolderLayout() {
        let fm = FileManager.default
        let names = ((try? fm.contentsOfDirectory(atPath: directory.path)) ?? []).filter { $0.hasSuffix(Self.fileExtension) }
        guard !names.isEmpty else { return }
        let ownerFile = Self.fileName(for: Self.liveOwnerKey)
        let liveToAccount = names.contains(ownerFile)
            || fm.fileExists(atPath: accountsDirectory.appendingPathComponent(ownerFile).path)
        for name in names {
            guard let key = Self.key(forFileName: name) else { continue }
            let source = directory.appendingPathComponent(name)
            let folder: URL
            switch Self.scope(of: key) {
            case .account: folder = accountsDirectory
            case .guest: folder = guestDirectory
            case .live: folder = liveToAccount ? accountsDirectory : guestDirectory
            }
            let target = folder.appendingPathComponent(name)
            guard let original = try? Data(contentsOf: source) else { continue } // locked: next launch
            if fm.fileExists(atPath: target.path) {
                // A copy already made by an interrupted run.
                if (try? Data(contentsOf: target)) == original { try? fm.removeItem(at: source) }
                continue
            }
            do {
                try ensureDirectory(folder)
                try original.write(to: target, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
            } catch {
                continue
            }
            if (try? Data(contentsOf: target)) == original {
                try? fm.removeItem(at: source)
            }
        }
    }

    /// Moves the live prayer data between `guest` and `accounts` when an account starts or
    /// stops owning it. A rename within one volume, so nothing is half-moved.
    private func relocateLiveFiles(toAccount: Bool) {
        guard toAccount != liveDataBelongsToAccount else { return }
        let fm = FileManager.default
        let from = toAccount ? guestDirectory : accountsDirectory
        let to = toAccount ? accountsDirectory : guestDirectory
        let names = (try? fm.contentsOfDirectory(atPath: from.path)) ?? []
        do { try ensureDirectory(to) } catch { return }
        for name in names {
            guard let key = Self.key(forFileName: name), Self.scope(of: key) == .live else { continue }
            let target = to.appendingPathComponent(name)
            try? fm.removeItem(at: target)
            try? fm.moveItem(at: from.appendingPathComponent(name), to: target)
        }
        liveDataBelongsToAccount = toAccount
    }

    private func excludeAccountsFromBackup() {
        guard FileManager.default.fileExists(atPath: accountsDirectory.path) else { return }
        var url = accountsDirectory
        BackupExclusions.exclude(&url)
    }

    // MARK: Files

    private static let fileExtension = ".plist"

    private func value(forKey key: String) -> Any? {
        if let cached = cache[key] {
            if !(cached is NSNull) { return cached }
            // Absent here; a value set in UserDefaults since (older code path, tests) moves now.
            if let old = legacy.object(forKey: key), migrate(key: key, value: old) { return cache[key] }
            return nil
        }
        let url = fileURL(for: key)
        if FileManager.default.fileExists(atPath: url.path) {
            guard let stored = readFile(url) else { return nil } // locked: try again later
            cache[key] = stored
            return stored
        }
        if let old = legacy.object(forKey: key) {
            if migrate(key: key, value: old) { return cache[key] }
            return old
        }
        cache[key] = NSNull()
        return nil
    }

    /// The file for `key` in the folder its scope maps to right now.
    func fileURL(for key: String) -> URL {
        let folder: URL
        switch Self.scope(of: key) {
        case .account: folder = accountsDirectory
        case .guest: folder = guestDirectory
        case .live: folder = liveDataBelongsToAccount ? accountsDirectory : guestDirectory
        }
        return path(for: key, in: folder)
    }

    private func path(for key: String, in folder: URL) -> URL {
        folder.appendingPathComponent(Self.fileName(for: key))
    }

    static func fileName(for key: String) -> String {
        var allowed = CharacterSet.alphanumerics
        allowed.insert(charactersIn: ".-_")
        return (key.addingPercentEncoding(withAllowedCharacters: allowed) ?? key) + fileExtension
    }

    static func key(forFileName name: String) -> String? {
        guard name.hasSuffix(fileExtension) else { return nil }
        return String(name.dropLast(fileExtension.count)).removingPercentEncoding
    }

    private func readFile(_ url: URL) -> Any? {
        guard let data = try? Data(contentsOf: url),
              let wrapper = try? PropertyListSerialization.propertyList(from: data, format: nil) as? [String: Any]
        else { return nil }
        return wrapper["value"]
    }

    /// Atomic write with Data Protection, then a read-back check.
    private func write(_ value: Any, to url: URL) -> Bool {
        guard let data = try? PropertyListSerialization.data(
            fromPropertyList: ["value": value], format: .binary, options: 0
        ) else { return false }
        do {
            try ensureDirectory(url.deletingLastPathComponent())
            try data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        } catch {
            return false
        }
        guard let readBack = try? Data(contentsOf: url), readBack == data, readFile(url) != nil else {
            return false
        }
        return true
    }

    /// Creates a folder with Data Protection; the accounts folder is marked excluded from backup.
    private func ensureDirectory(_ folder: URL) throws {
        let fm = FileManager.default
        if !fm.fileExists(atPath: folder.path) {
            try fm.createDirectory(at: folder, withIntermediateDirectories: true,
                                   attributes: [.protectionKey: Self.protection])
        }
        if folder.standardizedFileURL == accountsDirectory.standardizedFileURL {
            var url = folder
            BackupExclusions.exclude(&url)
        }
    }
}

/// Keeps data that can be fetched again out of iCloud and computer backups.
enum BackupExclusions {
    /// Firestore's offline cache (a copy of the account's intentions, preferences and progress,
    /// downloaded again after a restore). Diagnostics already exclude themselves; Caches and
    /// tmp are never backed up. Safe to call on every launch.
    static func apply(fileManager fm: FileManager = .default) {
        guard let support = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else { return }
        for name in ["firestore"] {
            var url = support.appendingPathComponent(name, isDirectory: true)
            try? fm.createDirectory(at: url, withIntermediateDirectories: true)
            exclude(&url)
        }
    }

    static func exclude(_ url: inout URL) {
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? url.setResourceValues(values)
    }
}
