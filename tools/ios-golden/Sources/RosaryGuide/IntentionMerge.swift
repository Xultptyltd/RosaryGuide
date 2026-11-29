import Foundation
enum IntentionMerge {
    struct Result: Equatable {
        var intentions: [OfferIntention]
        /// Device copies that are newer than the account's, or not in it yet.
        var toUpload: [OfferIntention]
        /// Account documents this device deleted after their last edit.
        var toDelete: [UUID]
        /// Deletions still waiting for the server to confirm them.
        var deleted: [UUID: Date]
    }

    /// Gives each added or edited intention a fresh edit time.
    static func stampingEdits(_ values: [OfferIntention], previous: [OfferIntention], now: Date) -> [OfferIntention] {
        let before = Dictionary(previous.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let stamp = now.syncRounded
        return values.map { value in
            var comparable = value
            if let old = before[value.id] {
                comparable.updatedAt = old.updatedAt
                if comparable == old { return value }
            }
            var edited = value
            edited.updatedAt = stamp
            return edited
        }
    }

    /// Merges the account copy into the device copy by edit time.
    ///
    /// - For an id in both, the newer edit wins; ties and device copies without an edit time
    ///   go to the account. A newer device copy is uploaded again (server snapshots only).
    /// - An account document deleted here at or after its last edit stays deleted and is
    ///   deleted again. One edited elsewhere after the delete comes back.
    /// - A device intention missing from the account is kept and uploaded unless the server had
    ///   confirmed it before (then another device deleted it).
    /// - Cache-only events (offline, backend unreachable) never drop anything and upload nothing.
    static func merge(
        local: [OfferIntention],
        remote: [OfferIntention],
        deleted: [UUID: Date],
        previouslySynced: Set<UUID>,
        isFromCache: Bool
    ) -> Result {
        let localByID = Dictionary(local.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let remoteIDs = Set(remote.map(\.id))
        var deleted = deleted
        var merged: [OfferIntention] = []
        var toUpload: [OfferIntention] = []
        var toDelete: [UUID] = []

        for item in remote {
            let remoteEdit = item.updatedAt ?? .distantPast
            if let deletedAt = deleted[item.id] {
                if remoteEdit <= deletedAt {
                    toDelete.append(item.id)
                    continue
                }
                deleted[item.id] = nil
            }
            if let mine = localByID[item.id], let localEdit = mine.updatedAt, localEdit > remoteEdit {
                merged.append(mine)
                if !isFromCache { toUpload.append(mine) }
            } else {
                merged.append(item)
            }
        }

        var localOnly = local.filter { !remoteIDs.contains($0.id) && deleted[$0.id] == nil }
        if !isFromCache {
            localOnly = localOnly.filter { !previouslySynced.contains($0.id) }
            toUpload += localOnly.filter { !$0.isExpired }
            // The server no longer has these, so the deletes are done.
            deleted = deleted.filter { remoteIDs.contains($0.key) }
        }
        return Result(intentions: merged + localOnly, toUpload: toUpload, toDelete: toDelete, deleted: deleted)
    }
}
