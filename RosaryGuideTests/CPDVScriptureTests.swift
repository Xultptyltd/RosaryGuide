import XCTest
@testable import RosaryGuide

/// The Catholic Public Domain Version (CPDV) is the default Bible translation, with the
/// Douay-Rheims and the Latin Vulgate as alternatives.
final class CPDVScriptureTests: XCTestCase {
    private func freshDefaults(_ name: String = #function) -> UserDefaults {
        let suite = "CPDVScriptureTests.\(name)"
        let defaults = UserDefaults(suiteName: suite)!
        defaults.removePersistentDomain(forName: suite)
        return defaults
    }

    // MARK: - Coverage: no passage falls back to another translation

    func testEveryMysteryHasCPDVText() {
        XCTAssertEqual(MysteryCatalog.all.count, 20)
        for mystery in MysteryCatalog.all {
            let text = CPDVScripture.mystery(mystery.id)
            XCTAssertNotNil(text, "No CPDV text for \(mystery.id)")
            XCTAssertNotEqual(text, mystery.scriptureExcerpt.english, "\(mystery.id) still shows the Douay-Rheims")
            XCTAssertEqual(MysteryScripture.excerpt(for: mystery, translation: .cpdv), text)
        }
        XCTAssertEqual(Set(CPDVScripture.mysteries.keys), Set(MysteryCatalog.all.map(\.id)))
    }

    func testEveryFeastPassageHasCPDVText() {
        var count = 0
        for id in FeastScriptures.coveredIds.sorted() {
            let douay = FeastScriptures.passages(for: id)
            let cpdv = FeastScriptures.passages(for: id, translation: .cpdv)
            XCTAssertEqual(douay.map(\.id), cpdv.map(\.id))
            for (old, new) in zip(douay, cpdv) {
                count += 1
                XCTAssertNotNil(CPDVScripture.feastPassages[old.id], "No CPDV text for feast passage \(old.id) (\(old.reference))")
                XCTAssertNotEqual(new.excerpt, old.excerpt, "\(old.id) still shows the Douay-Rheims")
                XCTAssertFalse(new.excerpt.isEmpty)
                XCTAssertEqual(new.reference, old.reference, "Citations keep modern names and numbering")
                XCTAssertEqual(new.title, old.title)
            }
        }
        XCTAssertEqual(count, CPDVScripture.feastPassages.count, "CPDV has a passage the app does not use")
        // Douay-Rheims and Vulgate settings keep the Douay-Rheims English.
        for translation in [BibleTranslation.douayRheims, .vulgate] {
            XCTAssertEqual(FeastScriptures.passages(for: "annunciation", translation: translation),
                           FeastScriptures.passages(for: "annunciation"))
        }
    }

    func testEveryHomeVerseHasCPDVText() {
        var identical = 0
        for id in LiturgicalVerseCatalog.featuredFeastIds {
            let douay = LiturgicalVerseCatalog.featured(id, translation: .douayRheims)!
            let cpdv = LiturgicalVerseCatalog.featured(id, translation: .cpdv)!
            XCTAssertNotNil(CPDVScripture.featured[id], "No CPDV text for the Home verse of \(id)")
            // Some short verses read the same in both translations.
            XCTAssertEqual(cpdv.fullText, CPDVScripture.featured[id]?.text, id)
            XCTAssertEqual(cpdv.reference, douay.reference)
            XCTAssertFalse(cpdv.homeExcerpt.isEmpty)
            if cpdv.fullText == douay.fullText { identical += 1 }
        }
        XCTAssertLessThanOrEqual(identical, 3, "Too many Home verses still read as the Douay-Rheims")
        XCTAssertEqual(Set(CPDVScripture.featured.keys), LiturgicalVerseCatalog.featuredFeastIds)
        let daily = LiturgicalVerseCatalog.dailyVerseIds
        identical = 0
        XCTAssertEqual(Set(CPDVScripture.daily.keys), Set(daily))
        for id in daily {
            let douay = LiturgicalVerseCatalog.dailyVerse(id, translation: .douayRheims)!
            let cpdv = LiturgicalVerseCatalog.dailyVerse(id, translation: .cpdv)!
            XCTAssertNotNil(CPDVScripture.daily[id], "No CPDV text for \(id) (\(douay.reference))")
            XCTAssertEqual(cpdv.fullText, CPDVScripture.daily[id]?.text, id)
            XCTAssertEqual(cpdv.reference, douay.reference)
            XCTAssertFalse(cpdv.homeExcerpt.isEmpty)
            if cpdv.fullText == douay.fullText { identical += 1 }
        }
        XCTAssertLessThanOrEqual(identical, 3, "Too many verses of the day still read as the Douay-Rheims")
    }

    func testEveryDayOfTheYearShowsCPDVByDefaultAndKeepsDouayRheimsOnRequest() {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC")!
        let start = calendar.date(from: DateComponents(year: 2026, month: 1, day: 1))!
        for offset in 0..<(366 * 2) {
            let day = calendar.date(byAdding: .day, value: offset, to: start)!
            let byDefault = LiturgicalVerseCatalog.verse(for: day, calendar: calendar)
            let cpdv = LiturgicalVerseCatalog.verse(for: day, calendar: calendar, translation: .cpdv)
            let douay = LiturgicalVerseCatalog.verse(for: day, calendar: calendar, translation: .douayRheims)
            XCTAssertEqual(byDefault, cpdv)
            XCTAssertEqual(cpdv.reference, douay.reference)
            XCTAssertFalse(cpdv.homeExcerpt.isEmpty)
            XCTAssertFalse(cpdv.fullText.isEmpty)
            XCTAssertEqual(LiturgicalVerseCatalog.verse(for: day, calendar: calendar, translation: .vulgate), douay)
        }
    }

    // MARK: - Text quality

    func testCPDVTextIsCleanAndQuotesBalance() {
        var texts: [String] = []
        texts += CPDVScripture.mysteries.values.map(\.text)
        for table in [CPDVScripture.feastPassages, CPDVScripture.featured, CPDVScripture.daily] {
            for entry in table.values { texts += [entry.text] + [entry.home].compactMap { $0 } }
        }
        XCTAssertGreaterThan(texts.count, 200)
        for text in texts {
            XCTAssertEqual(text, text.trimmingCharacters(in: .whitespacesAndNewlines))
            XCTAssertEqual(text.filter { $0 == "“" }.count, text.filter { $0 == "”" }.count, text)
            XCTAssertFalse(text.contains("  "), text)
            XCTAssertFalse(text.contains("\""), text)
            XCTAssertTrue(".!?”’…".contains(text.last!) || text.hasSuffix("."), "ends mid-sentence: \(text)")
            let first = text.first!
            XCTAssertFalse(first.isLowercase, "starts lower-case: \(text)")
            // Verse numbers or HTML left over from the source.
            XCTAssertNil(text.range(of: "<|>|&[a-z]+;|\\[\\d|\\d+:\\d+", options: .regularExpression), text)
        }
    }

    func testHomeExcerptsAreSentencesOfTheirFullText() {
        for (id, entry) in CPDVScripture.featured.merging(CPDVScripture.daily, uniquingKeysWith: { a, _ in a }) {
            let home = entry.home ?? ""
            let words = home.split(separator: " ").map(String.init)
            XCTAssertFalse(words.isEmpty, id)
            // Every word of the Home excerpt is in the full text, in order.
            var rest = Substring(entry.text)
            for raw in words {
                // Compare words without their punctuation: a cut sentence ends with a full stop.
                let word = raw.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
                if word.isEmpty { continue }
                // A cut-out sentence can start with a capital where the full text continues one.
                guard let range = rest.range(of: word, options: .caseInsensitive) else {
                    XCTFail("\(id): “\(word)” of the Home excerpt is not in the full text"); break
                }
                rest = rest[range.upperBound...]
            }
        }
    }

    func testHomeDisplayShowsSpeechWithSingleMarksInsideTheOuterQuotes() {
        let verse = LiturgicalVerse(
            id: "x", text: "He said: “Hail.” … And she said: “Be it done.”", reference: "Luke 1",
            fullText: "Longer text", homeExcerpt: "He said: “Hail.” … And she said: “Be it done.”"
        )
        XCTAssertEqual(verse.homeDisplayExcerpt, "“He said: ‘Hail.’ … And she said: ‘Be it done.’…”")
    }

    func testSpotChecks() {
        XCTAssertEqual(CPDVScripture.mystery("joyful-2"),
                       "And it happened that, as Elizabeth heard the greeting of Mary, the infant leaped in her womb, and Elizabeth was filled with the Holy Spirit. And she cried out with a loud voice and said: Blessed are you among women, and blessed is the fruit of your womb.")
        XCTAssertEqual(CPDVScripture.mystery("luminous-3"),
                       "The time has been fulfilled and the kingdom of God has drawn near. Repent and believe in the Gospel.")
        XCTAssertEqual(CPDVScripture.mystery("glorious-1"), "Why do you seek the living with the dead? He is not here, for he has risen.")
        // Psalm 23 (modern) is Psalm 22 in the Vulgate numbering the CPDV uses.
        XCTAssertEqual(CPDVScripture.daily["v20"]?.text.hasPrefix("A Psalm of David. The Lord directs me, and nothing will be lacking to me."), true)
        // Sirach 24:19-20 (modern) is Sirach 24:26-27 in the CPDV.
        let sirach = FeastScriptures.passages(for: "holy-name-mary", translation: .cpdv).first { $0.reference == "Sirach 24:19-20" }
        XCTAssertEqual(sirach?.excerpt.hasPrefix("Journey toward me, all you who desire me"), true, sirach?.excerpt ?? "nil")
    }

    // MARK: - Default and saved choices

    func testPickerOrderAndLabels() {
        XCTAssertEqual(BibleTranslation.selectableCases, [.cpdv, .douayRheims, .vulgate])
        XCTAssertEqual(BibleTranslation.selectableCases.map(\.title),
                       ["Catholic Public Domain Version", "Douay-Rheims (Challoner)", "Latin Vulgate"])
        XCTAssertEqual(BibleTranslation.default, .cpdv)
        XCTAssertFalse(BibleTranslation.selectableCases.contains(.webCatholic))
    }

    func testDefaultIsCPDV() {
        XCTAssertEqual(RosaryConfig().translation, .cpdv)
        XCTAssertEqual(RosaryConfig.default.translation, .cpdv)
        let plate = RosarySequenceBuilder.build(set: .joyful, config: .default).first { $0.isPlate }
        XCTAssertEqual(plate?.body.english, CPDVScripture.mystery("joyful-1"))
        XCTAssertEqual(plate?.scriptureReference, "Luke 1:26-27")
    }

    func testFreshInstallGetsCPDVWithoutRecordingAUserChoice() {
        let defaults = freshDefaults()
        let settings = SettingsStore(defaults: defaults)
        XCTAssertEqual(settings.rosaryConfig.translation, .cpdv)
        XCTAssertNil(defaults.data(forKey: "settings.rosaryConfig"), "The default is not saved as if the user picked it")
        XCTAssertEqual(settings.preferencesUpdatedAt, .syncNever)
        XCTAssertEqual(SettingsStore(defaults: defaults).rosaryConfig.translation, .cpdv)
    }

    func testSavedChoicesAreKept() throws {
        for saved in [BibleTranslation.douayRheims, .vulgate, .cpdv] {
            let defaults = freshDefaults("saved-\(saved.rawValue)")
            var config = RosaryConfig()
            config.translation = saved
            defaults.set(try JSONEncoder().encode(config), forKey: "settings.rosaryConfig")
            XCTAssertEqual(SettingsStore(defaults: defaults).rosaryConfig.translation, saved)
        }
        // A config saved before `translation` existed, or with a token nobody knows, gets the default.
        let defaults = freshDefaults("no-translation")
        defaults.set(Data(#"{"memorare":true}"#.utf8), forKey: "settings.rosaryConfig")
        let settings = SettingsStore(defaults: defaults)
        XCTAssertEqual(settings.rosaryConfig.translation, .cpdv)
        XCTAssertTrue(settings.rosaryConfig.memorare)
    }

    func testChoosingATranslationIsSavedAndSurvivesRelaunch() {
        for choice in BibleTranslation.selectableCases {
            let defaults = freshDefaults("choose-\(choice.rawValue)")
            let settings = SettingsStore(defaults: defaults)
            settings.rosaryConfig.translation = choice
            XCTAssertEqual(SettingsStore(defaults: defaults).rosaryConfig.translation, choice)
        }
    }

    func testLegacyValuesStillDecodeAndReadAsTheDefault() throws {
        for token in ["webc", "rsv2ce"] {
            let stored = try JSONDecoder().decode(RosaryConfig.self, from: Data(#"{"translation":"\#(token)","memorare":true}"#.utf8))
            XCTAssertEqual(stored.translation, .webCatholic)
            XCTAssertEqual(stored.translation.resolved, .cpdv)
            XCTAssertTrue(stored.memorare)
            let mystery = MysteryCatalog.all.first { $0.id == "joyful-1" }!
            XCTAssertEqual(MysteryScripture.excerpt(for: mystery, translation: stored.translation), CPDVScripture.mystery("joyful-1"))
            XCTAssertEqual(MysteryScripture.display(for: mystery, translation: stored.translation, language: .latin), CPDVScripture.mystery("joyful-1"))
        }
        // The stored value is left as it was (it still writes the token the rules allowed before CPDV).
        XCTAssertEqual(BibleTranslation.webCatholic.firestoreValue, "rsv2ce")
        XCTAssertEqual(BibleTranslation.webCatholic.resolved, .cpdv)
        XCTAssertEqual(BibleTranslation.cpdv.resolved, .cpdv)
        XCTAssertEqual(BibleTranslation.douayRheims.resolved, .douayRheims)
        XCTAssertEqual(BibleTranslation.vulgate.resolved, .vulgate)
    }

    func testSavedDouayRheimsAndVulgateKeepTheirText() throws {
        let joyful = MysteryCatalog.all.first { $0.id == "joyful-1" }!
        XCTAssertTrue(MysteryScripture.excerpt(for: joyful, translation: .douayRheims).hasPrefix("And in the sixth month, the angel Gabriel"))
        XCTAssertTrue(MysteryScripture.excerpt(for: joyful, translation: .vulgate).hasPrefix("In mense autem sexto"))
        XCTAssertTrue(MysteryScripture.excerpt(for: joyful, translation: .cpdv).hasPrefix("Then, in the sixth month, the Angel Gabriel"))
    }

    func testFirestoreTokensAndDecoding() {
        XCTAssertEqual(BibleTranslation.cpdv.firestoreValue, "cpdv")
        XCTAssertEqual(RosaryConfig(firestore: ["translation": "cpdv"]).translation, .cpdv)
        XCTAssertEqual(RosaryConfig(firestore: ["translation": "douayRheims"]).translation, .douayRheims)
        XCTAssertEqual(RosaryConfig(firestore: ["translation": "vulgate"]).translation, .vulgate)
        XCTAssertEqual(RosaryConfig(firestore: ["translation": "rsv2ce"]).translation, .webCatholic)
        XCTAssertEqual(RosaryConfig(firestore: [:]).translation, .cpdv)
        XCTAssertEqual(RosaryConfig(firestore: ["translation": "kjv"]).translation, .cpdv)
        var config = RosaryConfig()
        XCTAssertEqual(config.firestoreData()["translation"] as? String, "cpdv")
        config.translation = .douayRheims
        XCTAssertEqual(config.firestoreData()["translation"] as? String, "douayRheims")
    }

    func testSyncedChoiceWinsOverFreshInstallDefault() {
        for remoteChoice in [BibleTranslation.douayRheims, .vulgate] {
            let settings = SettingsStore(defaults: freshDefaults("sync-\(remoteChoice.rawValue)"))
            XCTAssertEqual(settings.rosaryConfig.translation, .cpdv)
            var remote = SyncedPreferences.defaults
            var config = RosaryConfig()
            config.translation = remoteChoice
            remote.rosaryConfig = config
            remote.updatedAt = Date(timeIntervalSince1970: 1_790_000_000)
            remote.fieldUpdatedAt["rosaryConfig"] = remote.updatedAt
            let merged = SyncedPreferences.merge(local: settings.syncedPreferences, remote: remote)
            XCTAssertEqual(merged.rosaryConfig?.translation, remoteChoice)
            settings.applySynced(merged)
            XCTAssertEqual(settings.rosaryConfig.translation, remoteChoice)
        }
    }

    func testAccountWithoutAStoredConfigKeepsTheCPDVDefault() {
        let settings = SettingsStore(defaults: freshDefaults())
        var remote = SyncedPreferences.defaults
        remote.rosaryConfig = nil
        remote.updatedAt = Date(timeIntervalSince1970: 1_790_000_000)
        let merged = SyncedPreferences.merge(local: settings.syncedPreferences, remote: remote)
        settings.applySynced(merged)
        XCTAssertEqual(settings.rosaryConfig.translation, .cpdv)
    }
}
