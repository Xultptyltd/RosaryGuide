import Foundation
import FirebaseFirestore

/// One listener event. `isFromCache` is true when Firestore could not confirm the result with
/// the server (offline, or the backend is unreachable/disabled), so missing documents must not
/// be read as deletions. `confirmedIDs` are documents the server has acknowledged.
struct IntentionSnapshot {
    var intentions: [OfferIntention]
    var confirmedIDs: Set<UUID>
    var isFromCache: Bool
}

protocol IntentionRepository {
    func listen(
        uid: String,
        onChange: @escaping (Result<IntentionSnapshot, Error>) -> Void
    ) -> ListenerRegistration
    func upsert(_ intention: OfferIntention, uid: String) async throws
    func delete(id: UUID, uid: String) async throws
    func fetchAll(uid: String) async throws -> [OfferIntention]
    func deleteAll(uid: String) async throws
    func clearLocalCache() async throws
}

enum IntentionRepositoryFactory {
    static func make() -> IntentionRepository {
        FirestoreIntentionRepository()
    }
}

private final class FirestoreIntentionRepository: IntentionRepository {
    private var cachedDatabase: Firestore?

    func listen(
        uid: String,
        onChange: @escaping (Result<IntentionSnapshot, Error>) -> Void
    ) -> ListenerRegistration {
        intentions(uid: uid)
            .order(by: "createdAt", descending: false)
            .addSnapshotListener(includeMetadataChanges: true) { snapshot, error in
                if let error {
                    onChange(.failure(error))
                    return
                }
                guard let snapshot else { return }

                let values = snapshot.documents.compactMap { document in
                    OfferIntention(firestoreId: document.documentID, data: document.data())
                }
                let confirmed = Set(snapshot.documents.compactMap { document in
                    document.metadata.hasPendingWrites ? nil : UUID(uuidString: document.documentID)
                })
                onChange(.success(IntentionSnapshot(
                    intentions: values,
                    confirmedIDs: confirmed,
                    isFromCache: snapshot.metadata.isFromCache
                )))
            }
    }

    func upsert(_ intention: OfferIntention, uid: String) async throws {
        let ref = document(id: intention.id, uid: uid)
        _ = try await database().runTransaction { transaction, errorPointer in
            do {
                let snapshot = try transaction.getDocument(ref)
                let existing = snapshot.data().flatMap { OfferIntention(firestoreId: intention.id.uuidString, data: $0) }
                let value: OfferIntention
                if let existing {
                    let metadata = (intention.updatedAt ?? .distantPast) > (existing.updatedAt ?? .distantPast) ? intention : existing
                    value = intention.mergingCarry(with: existing, metadata: metadata)
                } else { value = intention }
                transaction.setData(value.firestoreData(), forDocument: ref)
                return nil
            } catch {
                errorPointer?.pointee = error as NSError
                return nil
            }
        }
    }

    func delete(id: UUID, uid: String) async throws {
        try await document(id: id, uid: uid).delete()
    }

    func fetchAll(uid: String) async throws -> [OfferIntention] {
        let snapshot = try await intentions(uid: uid).getDocuments()
        return snapshot.documents.compactMap { document in
            OfferIntention(firestoreId: document.documentID, data: document.data())
        }
    }

    func deleteAll(uid: String) async throws {
        let snapshot = try await intentions(uid: uid).getDocuments()
        guard !snapshot.documents.isEmpty else { return }

        var batch = database().batch()
        var count = 0
        for document in snapshot.documents {
            batch.deleteDocument(document.reference)
            count += 1
            if count == 450 {
                try await batch.commit()
                batch = database().batch()
                count = 0
            }
        }

        if count > 0 {
            try await batch.commit()
        }
    }

    func clearLocalCache() async throws {
        guard let database = cachedDatabase else { return }
        try await database.terminate()
        try await database.clearPersistence()
        cachedDatabase = nil
    }

    private func intentions(uid: String) -> CollectionReference {
        database().collection("users").document(uid).collection("intentions")
    }

    private func document(id: UUID, uid: String) -> DocumentReference {
        intentions(uid: uid).document(id.uuidString)
    }

    private func database() -> Firestore {
        if let cachedDatabase {
            return cachedDatabase
        }
        let database = Firestore.firestore()
        cachedDatabase = database
        return database
    }
}

extension OfferIntention {
    init?(firestoreId: String, data: [String: Any]) {
        guard
            let id = UUID(uuidString: firestoreId),
            let title = data["title"] as? String,
            let timesCarried = data["timesCarried"] as? Int,
            let isPinned = data["isPinned"] as? Bool,
            let createdAt = (data["createdAt"] as? Timestamp)?.dateValue(),
            let categoryRaw = data["category"] as? String,
            let accentRaw = data["accent"] as? String,
            let category = IntentionCategory(rawValue: categoryRaw)
        else {
            return nil
        }

        let accent = IntentionAccent.firestoreValue(accentRaw)
        let note = data["note"] as? String
        let lastCarriedAt = (data["lastCarriedAt"] as? Timestamp)?.dateValue()
        let expiresAt = (data["expiresAt"] as? Timestamp)?.dateValue()
        let sourceId = data["sourceId"] as? String
        let emoji = data["emoji"] as? String
        let suggestOn = (data["suggestOn"] as? [String] ?? []).compactMap(MysterySetKind.init(rawValue:))
        // Older documents hold the server's arrival time here; newer ones the edit time.
        let updatedAt = (data["updatedAt"] as? Timestamp)?.dateValue().syncRounded
        let archivedAt = (data["archivedAt"] as? Timestamp)?.dateValue()

        self.init(
            id: id,
            title: title,
            note: note?.isEmpty == false ? note : nil,
            timesCarried: timesCarried,
            isPinned: isPinned,
            createdAt: createdAt,
            lastCarriedAt: lastCarriedAt,
            expiresAt: expiresAt,
            sourceId: sourceId?.isEmpty == false ? sourceId : nil,
            category: category,
            accent: accent,
            emoji: emoji?.isEmpty == false ? emoji : nil,
            suggestOn: suggestOn,
            updatedAt: updatedAt,
            archivedAt: archivedAt,
            carryBase: data["carryBase"] as? Int,
            carryCounts: (data["carryCounts"] as? [String: Int] ?? [:]).filter { UUID(uuidString: $0.key) != nil && (0...100000).contains($0.value) }
        )
    }

    func firestoreData() -> [String: Any] {
        var data: [String: Any] = [
            "schemaVersion": 1,
            "title": title,
            "timesCarried": timesCarried,
            "isPinned": isPinned,
            "createdAt": Timestamp(date: createdAt),
            "category": category.rawValue,
            "accent": accent.rawValue,
            "suggestOn": suggestOn.map(\.rawValue),
            // The edit time, so an older offline edit cannot overwrite a newer one.
            "updatedAt": updatedAt.map { Timestamp(date: $0) as Any } ?? FieldValue.serverTimestamp()
        ]

        if let carryBase { data["carryBase"] = carryBase }
        if !carryCounts.isEmpty { data["carryCounts"] = carryCounts }
        if let note { data["note"] = note }
        if let lastCarriedAt {
            data["lastCarriedAt"] = Timestamp(date: lastCarriedAt)
        }
        if let expiresAt {
            data["expiresAt"] = Timestamp(date: expiresAt)
        }
        if let sourceId {
            data["sourceId"] = sourceId
        }
        if let emoji {
            data["emoji"] = emoji
        }
        // Absent when active: writes replace the whole document, so unarchiving clears it.
        if let archivedAt {
            data["archivedAt"] = Timestamp(date: archivedAt)
        }

        return data
    }
}

private extension IntentionAccent {
    static func firestoreValue(_ rawValue: String) -> IntentionAccent {
        switch rawValue {
        case "mintGreen": .mintGreen
        case "purple": .purple
        default: .skyBlue
        }
    }
}
