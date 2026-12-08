import Foundation

/// A short verse for Home “Daily scripture”.
/// Feast days use curated feast-linked excerpts; ordinary days use a rotating
/// contemplative catalog that does **not** claim to be today’s liturgy.
struct LiturgicalVerse: Identifiable, Hashable, Sendable {
    var id: String
    /// A deliberate Home-sized excerpt: one meaningful sentence, kept separate
    /// from the fuller passage shown after tapping.
    var homeExcerpt: String
    /// Fuller Scripture context for the Home bottom sheet.
    var fullText: String
    /// Book, chapter, and verse (e.g. "John 1:51").
    var reference: String
    /// Soft reading label when known (e.g. “From the Gospel”), feast days only.
    var readingLabel: String?
    /// Secondary Home label under the citation.
    /// Ordinary days: “A verse for today”. Feast days: “Scripture for this feast”.
    var sourceLabel: String?

    /// Compatibility accessor for callers that treated `text` as the Home copy.
    var text: String { homeExcerpt }

    /// Home presentation: editorial smart quotes, with an ellipsis when this
    /// deliberately shorter copy does not include the full citation passage.
    var homeDisplayExcerpt: String {
        let excerpt = homeExcerpt.trimmingCharacters(in: .whitespacesAndNewlines)
        let full = fullText.trimmingCharacters(in: .whitespacesAndNewlines)
        let isShortened = !full.isEmpty && excerpt != full
        let trimmed = isShortened
            ? excerpt.trimmingCharacters(in: CharacterSet(charactersIn: ".!?… "))
            : excerpt
        // The excerpt is wrapped in a pair of quote marks here, so any speech quoted
        // inside it (the Catholic Public Domain Version marks speech) uses single marks.
        let body = trimmed
            .replacingOccurrences(of: "“", with: "‘")
            .replacingOccurrences(of: "”", with: "’")
        return "“\(body)\(isShortened ? "…" : "")”"
    }

    init(
        id: String,
        text: String,
        reference: String,
        readingLabel: String? = nil,
        sourceLabel: String? = nil,
        fullText: String? = nil,
        homeExcerpt: String? = nil
    ) {
        self.id = id
        self.fullText = fullText ?? text
        self.homeExcerpt = homeExcerpt ?? Self.firstSentence(from: text)
        self.reference = reference
        self.readingLabel = readingLabel
        self.sourceLabel = sourceLabel
    }

    var secondaryCitation: String? {
        if let sourceLabel, !sourceLabel.isEmpty {
            return sourceLabel
        }
        let value = readingLabel
        return value?.isEmpty == false ? value : nil
    }

    var citationLine: String {
        if let secondaryCitation {
            return "\(reference) · \(secondaryCitation)"
        }
        return reference
    }

    fileprivate static func firstSentence(from text: String) -> String {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return trimmed }
        guard let end = trimmed.firstIndex(where: { ".!?".contains($0) }) else {
            return trimmed
        }
        return String(trimmed[...end]).trimmingCharacters(in: .whitespacesAndNewlines)
    }
}

enum LiturgicalVerseCatalog {
    /// Today's Home verse for the user's local calendar date.
    ///
    /// `translation` is the user's Bible translation setting. The Catholic Public Domain
    /// Version (the default) has its own text for every verse; the Douay-Rheims and the
    /// Latin Vulgate settings show the Douay-Rheims English, as the Home verses always have.
    static func verse(
        for date: Date = .now,
        calendar: Calendar = .current,
        translation: BibleTranslation = .default
    ) -> LiturgicalVerse {
        let day = calendar.startOfDay(for: date)

        // 1. Feast already modeled in the app with feast-linked Scripture.
        if let feastVerse = feastVerse(on: day, calendar: calendar, translation: translation) {
            return feastVerse
        }

        // 2. Ordinary day: curated verse of the day (not claimed as liturgy).
        return verseOfTheDay(on: day, calendar: calendar, translation: translation)
    }

    // MARK: - Feast resolution

    private static func feastVerse(on date: Date, calendar: Calendar, translation: BibleTranslation) -> LiturgicalVerse? {
        let feasts = FeastCatalog.feasts(on: date, calendar: calendar)
        for item in feasts {
            if let curated = featured(item.feast.id, translation: translation) {
                return curated
            }
            let passages = FeastScriptures.passages(for: item.feast.id, translation: translation)
            if let fromScripture = highlight(from: passages, feastId: item.feast.id) {
                return fromScripture
            }
        }
        return nil
    }

    /// Prefer Gospel, then First Reading; keep a Home-length window of the excerpt.
    private static func highlight(from passages: [FeastScripturePassage], feastId: String) -> LiturgicalVerse? {
        guard !passages.isEmpty else { return nil }
        let preferred = passages.first { $0.title.localizedCaseInsensitiveContains("Gospel") }
            ?? passages.first { $0.title.localizedCaseInsensitiveContains("First") }
            ?? passages[0]
        return LiturgicalVerse(
            id: "feast-\(feastId)-\(preferred.id)",
            text: preferred.excerpt,
            reference: preferred.reference,
            readingLabel: preferred.title,
            sourceLabel: "Scripture for this feast",
            fullText: preferred.excerpt,
            homeExcerpt: preferred.homeExcerpt ?? homeLength(preferred.excerpt)
        )
    }

    /// Curated feast verse in the chosen translation (`nil` when the feast has none).
    static func featured(_ feastId: String, translation: BibleTranslation) -> LiturgicalVerse? {
        guard var verse = byFeastId[feastId] else { return nil }
        if translation.resolved == .cpdv, let entry = CPDVScripture.featured[feastId] {
            verse.fullText = entry.text
            verse.homeExcerpt = entry.home ?? LiturgicalVerse.firstSentence(from: entry.text)
        }
        return verse
    }

    /// Feast ids that have a curated Home verse.
    static var featuredFeastIds: Set<String> { Set(byFeastId.keys) }

    /// Ids of the rotating verses of the day (`v01` …).
    static var dailyVerseIds: [String] { dailyVerses.map(\.id) }

    /// Keep Home to one complete sentence; the full reading remains available on tap.
    private static func homeLength(_ excerpt: String, maxChars: Int = 220) -> String {
        let sentence = LiturgicalVerse.firstSentence(from: excerpt)
        // A few liturgical sentences are naturally longer than the Home target;
        // SwiftUI's five-line limit keeps those from becoming a wall of text.
        return sentence.isEmpty ? String(excerpt.prefix(maxChars)) : sentence
    }

    // MARK: - Curated by feast id (short, real Mass-reading verses)

    /// Curated Home excerpts for every FeastCatalog id (Gospel preferred;
    /// First Reading when that is the feast’s distinctive proper). Unknown
    /// ids still fall through to FeastScriptures. Labels are feast-linked,
    /// not a claim of unique daily Mass propers.
    private static let byFeastId: [String: LiturgicalVerse] = [
        // MARK: Fixed calendar
        "mary-mother-of-god": LiturgicalVerse(
            id: "feast-mary-mother-of-god",
            text: "And they came with haste; and they found Mary and Joseph, and the infant lying in the manger. … But Mary kept all these words, pondering them in her heart.",
            reference: "Luke 2:16, 19",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "But Mary kept all these words, pondering them in her heart."
        ),
        "epiphany": LiturgicalVerse(
            id: "feast-epiphany",
            text: "When Jesus therefore was born in Bethlehem of Juda, in the days of king Herod, behold, there came wise men from the east to Jerusalem. Saying, Where is he that is born king of the Jews? For we have seen his star in the east, and are come to adore him. … And entering into the house, they found the child with Mary his mother, and falling down they adored him; and opening their treasures, they offered him gifts; gold, frankincense, and myrrh.",
            reference: "Matthew 2:1-2, 11",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Where is he that is born king of the Jews? For we have seen his star in the east, and are come to adore him."
        ),
        "presentation": LiturgicalVerse(
            id: "feast-presentation",
            text: "Now thou dost dismiss thy servant, O Lord, according to thy word in peace; Because my eyes have seen thy salvation, Which thou hast prepared before the face of all peoples: A light to the revelation of the Gentiles, and the glory of thy people Israel.",
            reference: "Luke 2:29-32",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Now thou dost dismiss thy servant, O Lord, according to thy word in peace; Because my eyes have seen thy salvation."
        ),
        "lourdes": LiturgicalVerse(
            id: "feast-lourdes",
            text: "And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women.",
            reference: "Luke 1:28",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Hail, full of grace, the Lord is with thee: blessed art thou among women."
        ),
        "joseph": LiturgicalVerse(
            id: "feast-joseph",
            text: "But while he thought on these things, behold the angel of the Lord appeared to him in his sleep, saying: Joseph, son of David, fear not to take unto thee Mary thy wife, for that which is conceived in her, is of the Holy Ghost. And she shall bring forth a son: and thou shalt call his name JESUS. For he shall save his people from their sins.",
            reference: "Matthew 1:20-21",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Joseph, son of David, fear not to take unto thee Mary thy wife, for that which is conceived in her, is of the Holy Ghost."
        ),
        "annunciation": LiturgicalVerse(
            id: "feast-annunciation",
            text: "And Mary said: Behold the handmaid of the Lord; be it done to me according to thy word. And the angel departed from her.",
            reference: "Luke 1:38",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Behold the handmaid of the Lord; be it done to me according to thy word."
        ),
        "fatima": LiturgicalVerse(
            id: "feast-fatima",
            text: "And Mary said: Behold the handmaid of the Lord; be it done to me according to thy word. And the angel departed from her.",
            reference: "Luke 1:38",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Behold the handmaid of the Lord; be it done to me according to thy word."
        ),
        "visitation": LiturgicalVerse(
            id: "feast-visitation",
            text: "And it came to pass, that when Elizabeth heard the salutation of Mary, the infant leaped in her womb. And Elizabeth was filled with the Holy Ghost: And she cried out with a loud voice, and said: Blessed art thou among women, and blessed is the fruit of thy womb.",
            reference: "Luke 1:41-42",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Blessed art thou among women, and blessed is the fruit of thy womb."
        ),
        "peter-paul": LiturgicalVerse(
            id: "feast-peter-paul",
            text: "Simon Peter answered and said: Thou art Christ, the Son of the living God. And Jesus answering, said to him: Blessed art thou, Simon Bar-Jona: because flesh and blood hath not revealed it to thee, but my Father who is in heaven. And I say to thee: That thou art Peter; and upon this rock I will build my church, and the gates of hell shall not prevail against it.",
            reference: "Matthew 16:16-18",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Thou art Peter; and upon this rock I will build my church, and the gates of hell shall not prevail against it."
        ),
        "carmel": LiturgicalVerse(
            id: "feast-carmel",
            text: "And it came to pass, as he spoke these things, a certain woman from the crowd, lifting up her voice, said to him: Blessed is the womb that bore thee, and the paps that gave thee suck. But he said: Yea rather, blessed are they who hear the word of God, and keep it.",
            reference: "Luke 11:27-28",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Blessed are they who hear the word of God, and keep it."
        ),
        "assumption": LiturgicalVerse(
            id: "feast-assumption",
            text: "And Mary said: My soul doth magnify the Lord. And my spirit hath rejoiced in God my Saviour. Because he hath regarded the humility of his handmaid; for behold from henceforth all generations shall call me blessed.",
            reference: "Luke 1:46-48",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "My soul doth magnify the Lord. And my spirit hath rejoiced in God my Saviour."
        ),
        "queenship": LiturgicalVerse(
            id: "feast-queenship",
            text: "And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus. He shall be great, and shall be called the Son of the most High; and the Lord God shall give unto him the throne of David his father; and he shall reign in the house of Jacob for ever. And of his kingdom there shall be no end.",
            reference: "Luke 1:30-33",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "He shall be great, and shall be called the Son of the most High; … And of his kingdom there shall be no end."
        ),
        "nativity-mary": LiturgicalVerse(
            id: "feast-nativity-mary",
            text: "And Jacob begot Joseph the husband of Mary, of whom was born Jesus, who is called Christ. … Now the generation of Christ was in this wise. When as his mother Mary was espoused to Joseph, before they came together, she was found with child, of the Holy Ghost.",
            reference: "Matthew 1:16, 18",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Mary, of whom was born Jesus, who is called Christ."
        ),
        "holy-name-mary": LiturgicalVerse(
            id: "feast-holy-name-mary",
            text: "And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus.",
            reference: "Luke 1:30-31",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Fear not, Mary, for thou hast found grace with God."
        ),
        "sorrows": LiturgicalVerse(
            id: "feast-sorrows",
            text: "Now there stood by the cross of Jesus, his mother, and his mother’s sister, Mary of Cleophas, and Mary Magdalen. When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own.",
            reference: "John 19:25-27",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son."
        ),
        "michael": LiturgicalVerse(
            id: "feast-michael",
            text: "And there was a great battle in heaven, Michael and his angels fought with the dragon, and the dragon fought and his angels: And they prevailed not, neither was their place found any more in heaven.",
            reference: "Revelation 12:7–8",
            readingLabel: "From the First Reading",
            sourceLabel: "Scripture for this feast"
        ),
        "guardian-angels": LiturgicalVerse(
            id: "feast-guardian-angels",
            text: "See that you despise not one of these little ones: for I say to you, that their angels in heaven always see the face of my Father who is in heaven.",
            reference: "Matthew 18:10",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast"
        ),
        "rosary": LiturgicalVerse(
            id: "feast-rosary",
            text: "And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women.",
            reference: "Luke 1:28",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Hail, full of grace, the Lord is with thee: blessed art thou among women."
        ),
        "all-saints": LiturgicalVerse(
            id: "feast-all-saints",
            text: "Blessed are the clean of heart: for they shall see God. Blessed are the peacemakers: for they shall be called children of God.",
            reference: "Matthew 5:8-9",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast"
        ),
        "all-souls": LiturgicalVerse(
            id: "feast-all-souls",
            text: "All that the Father giveth to me shall come to me; and him that cometh to me, I will not cast out. … And this is the will of my Father that sent me: that every one who seeth the Son, and believeth in him, may have life everlasting, and I will raise him up in the last day.",
            reference: "John 6:37, 40",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Him that cometh to me, I will not cast out. … I will raise him up in the last day."
        ),
        "presentation-mary": LiturgicalVerse(
            id: "feast-presentation-mary",
            text: "For whosoever shall do the will of my Father, that is in heaven, he is my brother, and sister, and mother.",
            reference: "Matthew 12:50",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast"
        ),
        "immaculate-conception": LiturgicalVerse(
            id: "feast-immaculate-conception",
            text: "And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women.",
            reference: "Luke 1:28",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Hail, full of grace, the Lord is with thee: blessed art thou among women."
        ),
        "guadalupe": LiturgicalVerse(
            id: "feast-guadalupe",
            text: "And whence is this to me, that the mother of my Lord should come to me? For behold as soon as the voice of thy salutation sounded in my ears, the infant in my womb leaped for joy. And blessed art thou that hast believed, because those things shall be accomplished that were spoken to thee by the Lord.",
            reference: "Luke 1:43-45",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "And whence is this to me, that the mother of my Lord should come to me?"
        ),
        "christmas": LiturgicalVerse(
            id: "feast-christmas",
            text: "And the angel said to them: Fear not; for, behold, I bring you good tidings of great joy, that shall be to all the people: For, this day, is born to you a Saviour, who is Christ the Lord, in the city of David.",
            reference: "Luke 2:10-11",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Fear not; for, behold, I bring you good tidings of great joy, that shall be to all the people."
        ),

        // MARK: Movable (Easter / Advent cycle)
        "ash-wednesday": LiturgicalVerse(
            id: "feast-ash-wednesday",
            text: "Now therefore saith the Lord: Be converted to me with all your heart, in fasting, and in weeping, and in mourning. And rend your hearts, and not your garments, and turn to the Lord your God: for he is gracious and merciful, patient and rich in mercy, and ready to repent of the evil.",
            reference: "Joel 2:12-13",
            readingLabel: "From the First Reading",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Be converted to me with all your heart, in fasting, and in weeping, and in mourning. … And rend your hearts, and not your garments."
        ),
        "palm-sunday": LiturgicalVerse(
            id: "feast-palm-sunday",
            text: "And the multitudes that went before and that followed, cried, saying: Hosanna to the son of David: Blessed is he that cometh in the name of the Lord: Hosanna in the highest.",
            reference: "Matthew 21:9",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Hosanna to the son of David: Blessed is he that cometh in the name of the Lord: Hosanna in the highest."
        ),
        "holy-thursday": LiturgicalVerse(
            id: "feast-holy-thursday",
            text: "If then I being your Lord and Master, have washed your feet; you also ought to wash one another’s feet. For I have given you an example, that as I have done to you, so you do also.",
            reference: "John 13:14-15",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast"
        ),
        "good-friday": LiturgicalVerse(
            id: "feast-good-friday",
            text: "When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own. … Jesus therefore, when he had taken the vinegar, said: It is consummated. And bowing his head, he gave up the ghost.",
            reference: "John 19:26-27, 30",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Jesus therefore, when he had taken the vinegar, said: It is consummated. And bowing his head, he gave up the ghost."
        ),
        "holy-saturday": LiturgicalVerse(
            id: "feast-holy-saturday",
            text: "And the angel answering, said to the women: Fear not you; for I know that you seek Jesus who was crucified. He is not here, for he is risen, as he said. Come, and see the place where the Lord was laid.",
            reference: "Matthew 28:5-6",
            readingLabel: "From the Easter Vigil (Gospel)",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "He is not here, for he is risen, as he said."
        ),
        "easter": LiturgicalVerse(
            id: "feast-easter",
            text: "And the angel answering, said to the women: Fear not you; for I know that you seek Jesus who was crucified. He is not here, for he is risen, as he said. Come, and see the place where the Lord was laid.",
            reference: "Matthew 28:5-6",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Fear not you; for I know that you seek Jesus who was crucified."
        ),
        "divine-mercy": LiturgicalVerse(
            id: "feast-divine-mercy",
            text: "Now when it was late that same day, the first of the week, and the doors were shut, where the disciples were gathered together, for fear of the Jews, Jesus came and stood in the midst, and said to them: Peace be to you. … Thomas answered, and said to him: My Lord, and my God.",
            reference: "John 20:19, 28",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Peace be to you. … Thomas answered, and said to him: My Lord, and my God."
        ),
        "ascension": LiturgicalVerse(
            id: "feast-ascension",
            text: "And when he had said these things, while they looked on, he was raised up: and a cloud received him out of their sight. And while they were beholding him going up to heaven, behold two men stood by them in white garments. Who also said: Ye men of Galilee, why stand you looking up to heaven? This Jesus who is taken up from you into heaven, shall so come, as you have seen him going into heaven.",
            reference: "Acts 1:9-11",
            readingLabel: "From the First Reading",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "While they looked on, he was raised up: and a cloud received him out of their sight."
        ),
        "pentecost": LiturgicalVerse(
            id: "feast-pentecost",
            text: "And they were all filled with the Holy Ghost, and they began to speak with divers tongues, according as the Holy Ghost gave them to speak.",
            reference: "Acts 2:4",
            readingLabel: "From the First Reading",
            sourceLabel: "Scripture for this feast"
        ),
        "mother-of-the-church": LiturgicalVerse(
            id: "feast-mother-of-the-church",
            text: "When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own.",
            reference: "John 19:26-27",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Woman, behold thy son. … Behold thy mother."
        ),
        "trinity": LiturgicalVerse(
            id: "feast-trinity",
            text: "Going therefore, teach ye all nations; baptizing them in the name of the Father, and of the Son, and of the Holy Ghost. Teaching them to observe all things whatsoever I have commanded you: and behold I am with you all days, even to the consummation of the world.",
            reference: "Matthew 28:19-20",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Baptizing them in the name of the Father, and of the Son, and of the Holy Ghost. … and behold I am with you all days, even to the consummation of the world."
        ),
        "corpus-christi": LiturgicalVerse(
            id: "feast-corpus-christi",
            text: "I am the living bread which came down from heaven.",
            reference: "John 6:51",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast"
        ),
        "sacred-heart": LiturgicalVerse(
            id: "feast-sacred-heart",
            text: "But one of the soldiers with a spear opened his side, and immediately there came out blood and water. … And again another scripture saith: They shall look on him whom they pierced.",
            reference: "John 19:34, 37",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "But one of the soldiers with a spear opened his side, and immediately there came out blood and water."
        ),
        "immaculate-heart": LiturgicalVerse(
            id: "feast-immaculate-heart",
            text: "And he went down with them, and came to Nazareth, and was subject to them. And his mother kept all these words in her heart.",
            reference: "Luke 2:51",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "And his mother kept all these words in her heart."
        ),
        "christ-the-king": LiturgicalVerse(
            id: "feast-christ-the-king",
            text: "Jesus answered: My kingdom is not of this world. If my kingdom were of this world, my servants would certainly strive that I should not be delivered to the Jews: but now my kingdom is not from hence. Pilate therefore said to him: Art thou a king then? Jesus answered: Thou sayest that I am a king. For this was I born, and for this came I into the world; that I should give testimony to the truth. Every one that is of the truth, heareth my voice.",
            reference: "John 18:36-37",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "For this was I born, and for this came I into the world; that I should give testimony to the truth."
        ),
        "advent-1": LiturgicalVerse(
            id: "feast-advent-1",
            text: "Watch ye therefore, because ye know not what hour your Lord will come. … Wherefore be you also ready, because at what hour you know not the Son of man will come.",
            reference: "Matthew 24:42, 44",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "Watch ye therefore, because ye know not what hour your Lord will come."
        ),
        "baptism-movable": LiturgicalVerse(
            id: "feast-baptism-movable",
            text: "And Jesus being baptized, forthwith came out of the water: and lo, the heavens were opened to him: and he saw the Spirit of God descending as a dove, and coming upon him. And behold a voice from heaven, saying: This is my beloved Son, in whom I am well pleased.",
            reference: "Matthew 3:16-17",
            readingLabel: "From the Gospel",
            sourceLabel: "Scripture for this feast",
            homeExcerpt: "This is my beloved Son, in whom I am well pleased."
        )
    ]


    // MARK: - Verse of the day (ordinary / non-catalogued feast days)

    private static let verseOfDaySourceLabel = "A verse for today"

    private static func verseOfTheDay(on date: Date, calendar: Calendar, translation: BibleTranslation) -> LiturgicalVerse {
        let dayOfYear = calendar.ordinality(of: .day, in: .year, for: date) ?? 1
        let index = (dayOfYear - 1) % dailyVerses.count
        return dailyVerse(dailyVerses[index].id, translation: translation) ?? dailyVerse(dailyVerses[0].id, translation: .douayRheims)!
    }

    /// One verse of the day by id (`v01` …) in the chosen translation.
    static func dailyVerse(_ id: String, translation: BibleTranslation) -> LiturgicalVerse? {
        guard let entry = dailyVerses.first(where: { $0.id == id }) else { return nil }
        var full = entry.full
        var home = entry.excerpt ?? LiturgicalVerse.firstSentence(from: entry.full)
        if translation.resolved == .cpdv, let cpdv = CPDVScripture.daily[id] {
            full = cpdv.text
            home = cpdv.home ?? LiturgicalVerse.firstSentence(from: cpdv.text)
        }
        return LiturgicalVerse(
            id: "daily-\(entry.id)",
            text: full,
            reference: entry.reference,
            readingLabel: nil,
            sourceLabel: verseOfDaySourceLabel,
            fullText: full,
            homeExcerpt: home
        )
    }

    /// Contemplative excerpts for a rosary home screen: Mary, prayer, mercy,
    /// trust, incarnation, and the life of Christ. Text is the Douay-Rheims Bible, Challoner revision, 1899 American edition,
    /// as in FeastScriptures and the mysteries (brief liturgical windows). On-screen
    /// references keep modern Catholic book names and numbering. Rotates deterministically by day-of-year.
    private static let dailyVerses: [(id: String, reference: String, full: String, excerpt: String?)] = [
        ("v01", "Luke 1:38",
         "And Mary said: Behold the handmaid of the Lord; be it done to me according to thy word. And the angel departed from her.", "And Mary said: Behold the handmaid of the Lord; be it done to me according to thy word."),
        ("v02", "Luke 1:46-47",
         "And Mary said: My soul doth magnify the Lord. And my spirit hath rejoiced in God my Saviour.", "And Mary said: My soul doth magnify the Lord."),
        ("v03", "Luke 1:28",
         "And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women.", nil),
        ("v04", "Luke 1:42",
         "And she cried out with a loud voice, and said: Blessed art thou among women, and blessed is the fruit of thy womb.", nil),
        ("v05", "Luke 2:19",
         "But Mary kept all these words, pondering them in her heart.", nil),
        ("v06", "Luke 11:28",
         "But he said: Yea rather, blessed are they who hear the word of God, and keep it.", nil),
        ("v07", "John 19:26-27",
         "When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own.", "When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son."),
        ("v08", "Matthew 11:28",
         "Come to me, all you that labour, and are burdened, and I will refresh you.", nil),
        ("v09", "Matthew 11:29",
         "Take up my yoke upon you, and learn of me, because I am meek, and humble of heart: and you shall find rest to your souls.", nil),
        ("v10", "John 14:27",
         "Peace I leave with you, my peace I give unto you: not as the world giveth, do I give unto you. Let not your heart be troubled, nor let it be afraid.", "Peace I leave with you, my peace I give unto you: not as the world giveth, do I give unto you."),
        ("v11", "John 15:5",
         "I am the vine: you the branches: he that abideth in me, and I in him, the same beareth much fruit: for without me you can do nothing.", nil),
        ("v12", "John 15:9",
         "As the Father hath loved me, I also have loved you.", nil),
        ("v13", "John 10:14-15",
         "I am the good shepherd; and I know mine, and mine know me. As the Father knoweth me, and I know the Father: and I lay down my life for my sheep.", "I am the good shepherd; and I know mine, and mine know me."),
        ("v14", "Matthew 6:33",
         "Seek ye therefore first the kingdom of God, and his justice, and all these things shall be added unto you.", nil),
        ("v15", "Matthew 5:8",
         "Blessed are the clean of heart: for they shall see God.", nil),
        ("v16", "Matthew 5:9",
         "Blessed are the peacemakers: for they shall be called children of God.", nil),
        ("v17", "Matthew 5:3",
         "Blessed are the poor in spirit: for theirs is the kingdom of heaven.", nil),
        ("v18", "Matthew 5:7",
         "Blessed are the merciful: for they shall obtain mercy.", nil),
        ("v19", "Luke 1:49",
         "Because he that is mighty, hath done great things to me; and holy is his name.", nil),
        ("v20", "Psalm 23:1-3",
         "A psalm for David. The Lord ruleth me: and I shall want nothing. He hath set me in a place of pasture. He hath brought me up, on the water of refreshment: He hath converted my soul. He hath led me on the paths of justice, for his own name’s sake.", "The Lord ruleth me: and I shall want nothing."),
        ("v21", "Psalm 27:1",
         "The psalm of David before he was anointed. The Lord is my light and my salvation, whom shall I fear? The Lord is the protector of my life: of whom shall I be afraid?", "The Lord is my light and my salvation, whom shall I fear?"),
        ("v22", "Psalm 46:10",
         "Be still and see that I am God; I will be exalted among the nations, and I will be exalted in the earth.", nil),
        ("v23", "Psalm 51:10",
         "Create a clean heart in me, O God: and renew a right spirit within my bowels.", nil),
        ("v24", "Psalm 130:5",
         "I have waited for thee, O Lord. My soul hath relied on his word: My soul hath hoped in the Lord.", nil),
        ("v25", "Psalm 34:8",
         "O taste, and see that the Lord is sweet: blessed is the man that hopeth in him.", nil),
        ("v26", "Psalm 91:11",
         "For he hath given his angels charge over thee; to keep thee in all thy ways.", nil),
        ("v27", "Isaiah 7:14",
         "Therefore the Lord himself shall give you a sign. Behold a virgin shall conceive, and bear a son, and his name shall be called Emmanuel.", "Therefore the Lord himself shall give you a sign."),
        ("v28", "Isaiah 9:6",
         "For a CHILD IS BORN to us, and a son is given to us, and the government is upon his shoulder: and his name shall be called, Wonderful, Counsellor, God the Mighty, the Father of the world to come, the Prince of Peace.", nil),
        ("v29", "Isaiah 40:31",
         "But they that hope in the Lord shall renew their strength, they shall take wings as eagles, they shall run and not be weary, they shall walk and not faint.", nil),
        ("v30", "Isaiah 41:10",
         "Fear not, for I am with thee: turn not aside, for I am thy God: I have strengthened thee, and have helped thee, and the right hand of my just one hath upheld thee.", nil),
        ("v31", "Isaiah 43:1",
         "And now thus saith the Lord that created thee, O Jacob, and formed thee, O Israel: Fear not, for I have redeemed thee, and called thee by thy name: thou art mine.", nil),
        ("v32", "Isaiah 55:6",
         "Seek ye the Lord, while he may be found: call upon him, while he is near.", nil),
        ("v33", "Micah 6:8",
         "I will shew thee, O man, what is good, and what the Lord requireth of thee: Verily, to do judgment, and to love mercy, and to walk solicitous with thy God.", nil),
        ("v34", "Jeremiah 29:11",
         "For I know the thoughts that I think towards you, saith the Lord, thoughts of peace, and not of affliction, to give you an end and patience.", nil),
        ("v35", "Lamentations 3:22-23",
         "Heth. The mercies of the Lord that we are not consumed: because his commiserations have not failed. Heth. They are new every morning, great is thy faithfulness.", "Heth."),
        ("v36", "Matthew 1:23",
         "Behold a virgin shall be with child, and bring forth a son, and they shall call his name Emmanuel, which being interpreted is, God with us.", nil),
        ("v37", "Matthew 6:9-10",
         "Thus therefore shall you pray: Our Father who art in heaven, hallowed be thy name. Thy kingdom come. Thy will be done on earth as it is in heaven.", "Thus therefore shall you pray: Our Father who art in heaven, hallowed be thy name."),
        ("v38", "Matthew 7:7",
         "Ask, and it shall be given you: seek, and you shall find: knock, and it shall be opened to you.", nil),
        ("v39", "Matthew 18:20",
         "For where there are two or three gathered together in my name, there am I in the midst of them.", nil),
        ("v40", "Matthew 28:20",
         "Teaching them to observe all things whatsoever I have commanded you: and behold I am with you all days, even to the consummation of the world.", nil),
        ("v41", "Mark 10:15",
         "Amen I say to you, whosoever shall not receive the kingdom of God as a little child, shall not enter into it.", nil),
        ("v42", "Luke 2:29-32",
         "Now thou dost dismiss thy servant, O Lord, according to thy word in peace; Because my eyes have seen thy salvation, Which thou hast prepared before the face of all peoples: A light to the revelation of the Gentiles, and the glory of thy people Israel.", nil),
        ("v43", "Luke 12:32",
         "Fear not, little flock, for it hath pleased your Father to give you a kingdom.", nil),
        ("v44", "Luke 18:13",
         "And the publican, standing afar off, would not so much as lift up his eyes towards heaven; but struck his breast, saying: O god, be merciful to me a sinner.", nil),
        ("v45", "John 1:14",
         "And the Word was made flesh, and dwelt among us, (and we saw his glory, the glory as it were of the only begotten of the Father,) full of grace and truth.", nil),
        ("v46", "John 3:16",
         "For God so loved the world, as to give his only begotten Son; that whosoever believeth in him, may not perish, but may have life everlasting.", nil),
        ("v47", "John 6:35",
         "And Jesus said to them: I am the bread of life: he that cometh to me shall not hunger: and he that believeth in me shall never thirst.", nil),
        ("v48", "John 8:12",
         "Again therefore, Jesus spoke to them, saying: I am the light of the world: he that followeth me, walketh not in darkness, but shall have the light of life.", nil),
        ("v49", "John 11:25-26",
         "Jesus said to her: I am the resurrection and the life: he that believeth in me, although he be dead, shall live: And every one that liveth, and believeth in me, shall not die for ever. Believest thou this?", "Jesus said to her: I am the resurrection and the life: he that believeth in me, although he be dead, shall live: And every one that liveth, and believeth in me, shall not die for ever."),
        ("v50", "John 13:34",
         "A new commandment I give unto you: That you love one another, as I have loved you, that you also love one another.", nil),
        ("v51", "John 16:33",
         "These things I have spoken to you, that in me you may have peace. In the world you shall have distress: but have confidence, I have overcome the world.", "These things I have spoken to you, that in me you may have peace."),
        ("v52", "John 20:29",
         "Jesus saith to him: Because thou hast seen me, Thomas, thou hast believed: blessed are they that have not seen, and have believed.", nil),
        ("v53", "Acts 2:42",
         "And they were persevering in the doctrine of the apostles, and in the communication of the breaking of bread, and in prayers.", nil),
        ("v54", "Romans 8:28",
         "And we know that to them that love God, all things work together unto good, to such as, according to his purpose, are called to be saints.", nil),
        ("v55", "Romans 8:38-39",
         "For I am sure that neither death, nor life, nor angels, nor principalities, nor powers, nor things present, nor things to come, nor might, Nor height, nor depth, nor any other creature, shall be able to separate us from the love of God, which is in Christ Jesus our Lord.", nil),
        ("v56", "Romans 12:12",
         "Rejoicing in hope. Patient in tribulation. Instant in prayer.", "Rejoicing in hope."),
        ("v57", "1 Corinthians 13:13",
         "And now there remain faith, hope, and charity, these three: but the greatest of these is charity.", nil),
        ("v58", "2 Corinthians 12:9",
         "And he said to me: My grace is sufficient for thee; for power is made perfect in infirmity. Gladly therefore will I glory in my infirmities, that the power of Christ may dwell in me.", "And he said to me: My grace is sufficient for thee; for power is made perfect in infirmity."),
        ("v59", "Galatians 2:20",
         "And I live, now not I; but Christ liveth in me. And that I live now in the flesh: I live in the faith of the Son of God, who loved me, and delivered himself for me.", "And I live, now not I; but Christ liveth in me."),
        ("v60", "Ephesians 3:17-19",
         "That Christ may dwell by faith in your hearts; that being rooted and founded in charity, You may be able to comprehend, with all the saints, what is the breadth, and length, and height, and depth: To know also the charity of Christ, which surpasseth all knowledge, that you may be filled unto all the fulness of God.", nil),
        ("v61", "Philippians 4:6-7",
         "Be nothing solicitous; but in every thing, by prayer and supplication, with thanksgiving, let your petitions be made known to God. And the peace of God, which surpasseth all understanding, keep your hearts and minds in Christ Jesus.", "Be nothing solicitous; but in every thing, by prayer and supplication, with thanksgiving, let your petitions be made known to God."),
        ("v62", "Philippians 4:13",
         "I can do all these things in him who strengtheneth me.", nil),
        ("v63", "Colossians 3:15",
         "And let the peace of Christ rejoice in your hearts, wherein also you are called in one body: and be ye thankful.", nil),
        ("v64", "1 Thessalonians 5:16-18",
         "Always rejoice. Pray without ceasing. In all things give thanks; for this is the will of God in Christ Jesus concerning you all.", "Always rejoice."),
        ("v65", "Hebrews 11:1",
         "Now faith is the substance of things to be hoped for, the evidence of things that appear not.", nil),
        ("v66", "Hebrews 12:1-2",
         "And therefore we also having so great a cloud of witnesses over our head, laying aside every weight and sin which surrounds us, let us run by patience to the fight proposed to us: Looking on Jesus, the author and finisher of faith, who having joy set before him, endured the cross, despising the shame, and now sitteth on the right hand of the throne of God.", nil),
        ("v67", "James 1:5",
         "But if any of you want wisdom, let him ask of God, who giveth to all men abundantly, and upbraideth not; and it shall be given him.", nil),
        ("v68", "1 Peter 5:7",
         "Casting all your care upon him, for he hath care of you.", nil),
        ("v69", "1 John 4:7",
         "Dearly beloved, let us love one another, for charity is of God. And every one that loveth, is born of God, and knoweth God.", nil),
        ("v70", "1 John 4:16",
         "And we have known, and have believed the charity, which God hath to us. God is charity: and he that abideth in charity, abideth in God, and God in him.", "And we have known, and have believed the charity, which God hath to us."),
        ("v71", "Revelation 21:4",
         "And God shall wipe away all tears from their eyes: and death shall be no more, nor mourning, nor crying, nor sorrow shall be any more, for the former things are passed away.", nil),
        ("v72", "Revelation 3:20",
         "Behold, I stand at the gate, and knock. If any man shall hear my voice, and open to me the door, I will come in to him, and will sup with him, and he with me.", "Behold, I stand at the gate, and knock."),
        ("v73", "Tobit 12:15",
         "For I am the angel Raphael, one of the seven, who stand before the Lord.", nil),
        ("v74", "Sirach 2:1",
         "Son, when thou comest to the service of God, stand in justice and in fear, and prepare thy soul for temptation.", nil),
        ("v75", "Wisdom 3:1",
         "But the souls of the just are in the hand of God, and the torment of death shall not touch them.", nil),
        ("v76", "Matthew 16:24",
         "Then Jesus said to his disciples: If any man will come after me, let him deny himself, and take up his cross, and follow me.", nil),
        ("v77", "Luke 1:30-31",
         "And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus.", "And the angel said to her: Fear not, Mary, for thou hast found grace with God."),
        ("v78", "John 2:5",
         "His mother saith to the waiters: Whatsoever he shall say to you, do ye.", nil),
        ("v79", "Acts 1:14",
         "All these were persevering with one mind in prayer with the women, and Mary the mother of Jesus, and with his brethren.", nil),
        ("v80", "Romans 5:5",
         "And hope confoundeth not: because the charity of God is poured forth in our hearts, by the Holy Ghost, who is given to us.", nil),
        ("v81", "2 Timothy 1:7",
         "For God hath not given us the spirit of fear: but of power, and of love, and of sobriety.", nil),
        ("v82", "Jude 1:24-25",
         "Now to him who is able to preserve you without sin, and to present you spotless before the presence of his glory with exceeding joy, in the coming of our Lord Jesus Christ, To the only God our Saviour through Jesus Christ our Lord, be glory and magnificence, empire and power, before all ages, and now, and for all ages of ages. Amen.", "Now to him who is able to preserve you without sin, and to present you spotless before the presence of his glory with exceeding joy, in the coming of our Lord Jesus Christ, To the only God our Saviour through Jesus Christ our Lord, be glory and magnificence, empire and power, before all ages, and now, and for all ages of ages."),
    ]
}
