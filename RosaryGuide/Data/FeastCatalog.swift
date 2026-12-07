import Foundation

enum FeastCatalog {
    static let all: [Feast] = fixed + movable

    static func feasts(on date: Date, calendar: Calendar = .current) -> [DatedFeast] {
        let year = LiturgicalCalendar.year(of: date)
        return dated(in: year, calendar: calendar).filter { calendar.isDate($0.date, inSameDayAs: date) }
    }

    static func upcoming(from date: Date = .now, limit: Int = 12, calendar: Calendar = .current) -> [DatedFeast] {
        let year = LiturgicalCalendar.year(of: date)
        let nextYear = year + 1
        let combined = dated(in: year, calendar: calendar) + dated(in: nextYear, calendar: calendar)
        return combined
            .filter { $0.date >= calendar.startOfDay(for: date) }
            .sorted { $0.date < $1.date }
            .prefix(limit)
            .map { $0 }
    }

    static func dated(in year: Int, calendar: Calendar = .current) -> [DatedFeast] {
        all.compactMap { feast in
            guard let date = feast.dateProvider(year) else { return nil }
            return DatedFeast(feast: feast, date: calendar.startOfDay(for: date))
        }
        .sorted { $0.date != $1.date ? $0.date < $1.date : $0.feast.rank.precedence > $1.feast.rank.precedence }
    }

    static func feast(id: String) -> Feast? {
        all.first { $0.id == id }
    }

    /// The occurrence a feast-day notification should open. Prefers the day in `date`
    /// (the notification's feast date); if that is missing or cannot be matched, the
    /// next upcoming occurrence from `from`.
    static func datedOccurrence(
        id: String,
        on date: Date?,
        from now: Date = .now,
        calendar: Calendar = .current
    ) -> DatedFeast? {
        if let date {
            let year = LiturgicalCalendar.year(of: date)
            if let match = dated(in: year, calendar: calendar).first(where: {
                $0.feast.id == id && calendar.isDate($0.date, inSameDayAs: date)
            }) {
                return match
            }
        }
        return upcoming(from: now, limit: 800, calendar: calendar).first { $0.feast.id == id }
    }

    // MARK: - Fixed

    private static let fixed: [Feast] = [
        fixedFeast("mary-mother-of-god", "Mary, Mother of God", "Sancta María, Dei Génitrix", 1, 1, .solemnity, marian: true, set: .joyful,
                   "The octave of Christmas honors Mary as Theotokos, Mother of God."),
        Feast(
            id: "epiphany",
            name: BilingualText(english: "Epiphany of the Lord", latin: "Epiphanía Dómini"),
            summary: "Christ is revealed to the nations. In the United States this solemnity is observed on the Sunday after January 1.",
            suggestedMysterySet: .joyful,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in LiturgicalCalendar.epiphany(year: year) }
        ),
        fixedFeast("presentation", "Presentation of the Lord", "Præsentátio Dómini", 2, 2, .feast, marian: true, set: .joyful,
                   "Candlemas: Jesus is presented in the Temple; Simeon and Anna confess the Light."),
        fixedFeast("lourdes", "Our Lady of Lourdes", "Beáta María Virgo de Lúrdibus", 2, 11, .optionalMemorial, marian: true, set: .joyful,
                   "The Immaculate Virgin appears to St. Bernadette. World Day of the Sick."),
        Feast(
            id: "joseph",
            name: BilingualText(english: "Saint Joseph, Spouse of the Blessed Virgin Mary", latin: "Sanctus Ioseph"),
            summary: "Guardian of the Redeemer and chaste spouse of Mary. On a Sunday of Lent the solemnity is kept the next day; in Holy Week it is kept on the Saturday before Palm Sunday.",
            suggestedMysterySet: .joyful,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in LiturgicalCalendar.saintJoseph(year: year) }
        ),
        Feast(
            id: "annunciation",
            name: BilingualText(english: "The Annunciation of the Lord", latin: "Annuntiátio Dómini"),
            summary: "The Word becomes flesh in the womb of the Virgin. On a Sunday of Lent it is kept the next day. In Holy Week or the Octave of Easter it moves to the Monday after Divine Mercy Sunday.",
            suggestedMysterySet: .joyful,
            isMarian: true,
            rank: .solemnity,
            dateProvider: { year in LiturgicalCalendar.annunciation(year: year) }
        ),
        fixedFeast("fatima", "Our Lady of Fatima", "Beáta María Virgo de Fátima", 5, 13, .optionalMemorial, marian: true, set: .joyful,
                   "Mary asks for daily Rosary and conversion of heart."),
        fixedFeast("visitation", "The Visitation of the Blessed Virgin Mary", "Visitátio Beátæ Maríæ Vírginis", 5, 31, .feast, marian: true, set: .joyful,
                   "Mary carries Christ to Elizabeth; the infant leaps, and the Magnificat is sung."),
        Feast(
            id: "john-baptist",
            name: BilingualText(english: "The Nativity of Saint John the Baptist", latin: "Natívitas Sancti Ioánnis Baptístæ"),
            summary: "The forerunner of the Lord is born to Elizabeth and Zechariah. If the Sacred Heart falls on June 24, this solemnity is kept on June 23.",
            suggestedMysterySet: .joyful,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                guard let jun24 = LiturgicalCalendar.date(year: year, month: 6, day: 24) else { return nil }
                if let sacredHeart = LiturgicalCalendar.sacredHeart(year: year),
                   LiturgicalCalendar.gregorian.isDate(sacredHeart, inSameDayAs: jun24) {
                    return LiturgicalCalendar.addingDays(-1, to: jun24)
                }
                return jun24
            }
        ),
        fixedFeast("peter-paul", "Saints Peter and Paul", "Sancti Petrus et Paulus", 6, 29, .solemnity, set: .glorious,
                   "The apostles on whom the Church is built."),
        fixedFeast("carmel", "Our Lady of Mount Carmel", "Beáta María Virgo de Monte Carmélo", 7, 16, .optionalMemorial, marian: true, set: .glorious,
                   "Mary of Carmel, associated with the Brown Scapular."),
        fixedFeast("joachim-anne", "Saints Joachim and Anne, Parents of the Blessed Virgin Mary", "Sancti Ióachim et Anna, paréntes Beátæ Maríæ Vírginis", 7, 26, .memorial, set: .joyful,
                   "The parents of Mary and grandparents of Jesus."),
        fixedFeast("transfiguration", "The Transfiguration of the Lord", "In Transfiguratióne Dómini", 8, 6, .feast, set: .luminous,
                   "Christ is transfigured before Peter, James and John. The fourth Luminous Mystery."),
        fixedFeast("assumption", "The Assumption of the Blessed Virgin Mary", "Assúmptio Beátæ Maríæ Vírginis", 8, 15, .solemnity, marian: true, set: .glorious,
                   "Mary is taken body and soul into heavenly glory."),
        fixedFeast("queenship", "The Queenship of the Blessed Virgin Mary", "Beáta María Virgo Regína", 8, 22, .memorial, marian: true, set: .glorious,
                   "The octave of the Assumption: Mary is Queen beside her Son."),
        fixedFeast("nativity-mary", "The Nativity of the Blessed Virgin Mary", "Natívitas Beátæ Maríæ Vírginis", 9, 8, .feast, marian: true, set: .joyful,
                   "The birthday of the Mother of God."),
        fixedFeast("holy-name-mary", "The Most Holy Name of Mary", "Sanctíssimum Nomen Maríæ", 9, 12, .optionalMemorial, marian: true, set: .joyful,
                   "The name of Mary is our sweetness and defense."),
        fixedFeast("holy-cross", "The Exaltation of the Holy Cross", "In Exaltatióne Sanctæ Crucis", 9, 14, .feast, set: .sorrowful,
                   "The Cross, instrument of death, is honored as the sign of victory and salvation."),
        fixedFeast("sorrows", "Our Lady of Sorrows", "Beáta María Virgo Perdolens", 9, 15, .memorial, marian: true, set: .sorrowful,
                   "Mary stands at the Cross. The seven sorrows keep company with the Sorrowful Mysteries."),
        fixedFeast("michael", "Saints Michael, Gabriel, and Raphael, Archangels", "Sancti Míchael, Gábriel et Ráphael", 9, 29, .feast, set: .glorious,
                   "The holy angels who serve the throne of God. Saint Michael is invoked as defender in battle."),
        fixedFeast("guardian-angels", "The Holy Guardian Angels", "Sancti Ángeli Custódes", 10, 2, .memorial, set: .glorious,
                   "Each soul is entrusted to an angel’s care."),
        fixedFeast("rosary", "Our Lady of the Rosary", "Beáta María Virgo a Sacratíssimo Rosário", 10, 7, .memorial, marian: true, set: .glorious,
                   "Instituted after Lepanto. The memorial invites the whole Church to the daily Rosary."),
        fixedFeast("all-saints", "All Saints", "Omnium Sanctórum", 11, 1, .solemnity, set: .glorious,
                   "The Church in glory, with Mary Queen of All Saints."),
        fixedFeast("all-souls", "The Commemoration of All the Faithful Departed", "Commemorátio ómnium fidélium defunctórum", 11, 2, .seasonal, set: .sorrowful,
                   "Pray the Rosary for the holy souls, especially with the Fatima prayer."),
        fixedFeast("presentation-mary", "The Presentation of the Blessed Virgin Mary", "Præsentátio Beátæ Maríæ Vírginis", 11, 21, .memorial, marian: true, set: .joyful,
                   "Mary is offered in the Temple; a feast of consecration."),
        Feast(
            id: "immaculate-conception",
            name: BilingualText(english: "The Immaculate Conception of the Blessed Virgin Mary", latin: "Immaculáta Conceptio Beátæ Maríæ Vírginis"),
            summary: "Mary is preserved from original sin from the first instant of her conception. Patronal solemnity of the United States. When 8 December is a Sunday, it is kept the next day.",
            suggestedMysterySet: .joyful,
            isMarian: true,
            rank: .solemnity,
            dateProvider: { year in LiturgicalCalendar.immaculateConception(year: year) }
        ),
        fixedFeast("loreto", "Our Lady of Loreto", "Beáta María Virgo de Laureto", 12, 10, .optionalMemorial, marian: true, set: .joyful,
                   "The Holy House of Loreto recalls the home of Nazareth, where the Word was made flesh."),
        fixedFeast("guadalupe", "Our Lady of Guadalupe", "Sancta María de Guadalupe", 12, 12, .feast, marian: true, set: .joyful,
                   "Mary appears to St. Juan Diego. Patroness of the Americas."),
        fixedFeast("christmas", "The Nativity of the Lord", "Natívitas Dómini", 12, 25, .solemnity, marian: true, set: .joyful,
                   "The Word is made flesh and dwells among us. The Joyful Mysteries are especially fitting."),
        Feast(
            id: "holy-family",
            name: BilingualText(english: "The Holy Family of Jesus, Mary and Joseph", latin: "Sancta Família Iesu, Maríæ et Ioseph"),
            summary: "The Sunday within the Octave of Christmas, or December 30 when Christmas falls on a Sunday.",
            suggestedMysterySet: .joyful,
            isMarian: true,
            rank: .feast,
            dateProvider: { year in LiturgicalCalendar.holyFamily(year: year) }
        )
    ]

    // MARK: - Movable (depend on Easter / Advent)

    private static let movable: [Feast] = [
        Feast(
            id: "ash-wednesday",
            name: BilingualText(english: "Ash Wednesday", latin: "Feria IV Cínerum"),
            summary: "Lent begins. The Sorrowful Mysteries accompany this season of conversion.",
            suggestedMysterySet: .sorrowful,
            isMarian: false,
            rank: .seasonal,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(-46, to: $0) }
            }
        ),
        Feast(
            id: "palm-sunday",
            name: BilingualText(english: "Palm Sunday of the Passion of the Lord", latin: "Dóminica in Palmis"),
            summary: "Holy Week begins. The Sorrowful Mysteries trace the road from the garden to the Cross.",
            suggestedMysterySet: .sorrowful,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(-7, to: $0) }
            }
        ),
        Feast(
            id: "holy-thursday",
            name: BilingualText(english: "Thursday of the Lord’s Supper", latin: "Feria V in Cena Dómini"),
            summary: "The Triduum opens with the Eucharist and the washing of feet. The fifth Luminous Mystery is especially fitting.",
            suggestedMysterySet: .luminous,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(-3, to: $0) }
            }
        ),
        Feast(
            id: "good-friday",
            name: BilingualText(english: "Friday of the Passion of the Lord", latin: "Feria VI in Passióne Dómini"),
            summary: "Christ is crucified. Pray the Sorrowful Mysteries slowly.",
            suggestedMysterySet: .sorrowful,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(-2, to: $0) }
            }
        ),
        Feast(
            id: "holy-saturday",
            name: BilingualText(english: "Holy Saturday", latin: "Sábbatum Sanctum"),
            summary: "The Church keeps silence at the tomb. The Sorrowful Mysteries still belong to this day; the Vigil already tastes Easter.",
            suggestedMysterySet: .sorrowful,
            isMarian: false,
            rank: .seasonal,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(-1, to: $0) }
            }
        ),
        Feast(
            id: "easter",
            name: BilingualText(english: "Easter Sunday of the Resurrection of the Lord", latin: "Dóminica Resurrectiónis"),
            summary: "Christ is risen. The Glorious Mysteries are the prayer of this day and of the whole Easter season.",
            suggestedMysterySet: .glorious,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in LiturgicalCalendar.easter(year: year) }
        ),
        Feast(
            id: "divine-mercy",
            name: BilingualText(english: "Second Sunday of Easter (Divine Mercy)", latin: "Dóminica in Albis"),
            summary: "The octave of Easter. From the wounds of the Risen Lord flow mercy.",
            suggestedMysterySet: .glorious,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(7, to: $0) }
            }
        ),
        Feast(
            id: "ascension",
            name: BilingualText(english: "The Ascension of the Lord", latin: "Ascénsio Dómini"),
            summary: "In the United States this solemnity is commonly observed on the Sunday after the traditional Thursday (forty days after Easter). The second Glorious Mystery.",
            suggestedMysterySet: .glorious,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                // US: many dioceses transfer Ascension to the following Sunday (+42).
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(42, to: $0) }
            }
        ),
        Feast(
            id: "pentecost",
            name: BilingualText(english: "Pentecost Sunday", latin: "Dóminica Pentecóstes"),
            summary: "The Holy Spirit is poured out. The third Glorious Mystery. Easter Time ends at this vespers.",
            suggestedMysterySet: .glorious,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(49, to: $0) }
            }
        ),
        Feast(
            id: "mother-of-the-church",
            name: BilingualText(english: "The Blessed Virgin Mary, Mother of the Church", latin: "Beáta María Virgo, Ecclésiæ Mater"),
            summary: "Obligatory memorial on the Monday after Pentecost. Mary, present with the disciples at the Spirit’s coming, is honored as Mother of the Church.",
            suggestedMysterySet: .glorious,
            isMarian: true,
            rank: .memorial,
            dateProvider: { year in
                // Monday after Pentecost = Easter + 50 (Pentecost is Easter + 49).
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(50, to: $0) }
            }
        ),
        Feast(
            id: "trinity",
            name: BilingualText(english: "The Most Holy Trinity", latin: "Sanctíssima Trínitas"),
            summary: "The Sunday after Pentecost.",
            suggestedMysterySet: .glorious,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(56, to: $0) }
            }
        ),
        Feast(
            id: "corpus-christi",
            name: BilingualText(english: "The Most Holy Body and Blood of Christ", latin: "Sanctíssimum Corpus et Sanguis Christi"),
            summary: "In the United States this solemnity is commonly observed on the Sunday after Trinity Sunday. The fifth Luminous Mystery.",
            suggestedMysterySet: .luminous,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                // US: typically the Sunday after Trinity (+63 from Easter) rather than Thursday (+60).
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(63, to: $0) }
            }
        ),
        Feast(
            id: "sacred-heart",
            name: BilingualText(english: "The Most Sacred Heart of Jesus", latin: "Sacratíssimum Cor Iesu"),
            summary: "Friday after the second Sunday after Pentecost.",
            suggestedMysterySet: .sorrowful,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                LiturgicalCalendar.sacredHeart(year: year)
            }
        ),
        Feast(
            id: "immaculate-heart",
            name: BilingualText(english: "The Immaculate Heart of the Blessed Virgin Mary", latin: "Cor Immaculátum Beátæ Maríæ Vírginis"),
            summary: "Saturday after the Sacred Heart.",
            suggestedMysterySet: .joyful,
            isMarian: true,
            rank: .memorial,
            dateProvider: { year in
                LiturgicalCalendar.easter(year: year).flatMap { LiturgicalCalendar.addingDays(69, to: $0) }
            }
        ),
        Feast(
            id: "christ-the-king",
            name: BilingualText(english: "Our Lord Jesus Christ, King of the Universe", latin: "Dóminus Noster Iesus Christus Univérsorum Rex"),
            summary: "The last Sunday of Ordinary Time, immediately before Advent.",
            suggestedMysterySet: .glorious,
            isMarian: false,
            rank: .solemnity,
            dateProvider: { year in
                guard let advent = LiturgicalCalendar.firstSundayOfAdvent(year: year) else { return nil }
                return LiturgicalCalendar.addingDays(-7, to: advent)
            }
        ),
        Feast(
            id: "advent-1",
            name: BilingualText(english: "First Sunday of Advent", latin: "Dóminica I Advéntus"),
            summary: "The liturgical year begins",
            suggestedMysterySet: .joyful,
            isMarian: false,
            rank: .seasonal,
            dateProvider: { year in LiturgicalCalendar.firstSundayOfAdvent(year: year) }
        ),
        Feast(
            id: "baptism-movable",
            name: BilingualText(english: "The Baptism of the Lord", latin: "Baptísma Dómini"),
            summary: "Christmas Time ends. The first Luminous Mystery.",
            suggestedMysterySet: .luminous,
            isMarian: false,
            rank: .feast,
            dateProvider: { year in LiturgicalCalendar.baptismOfTheLord(year: year) }
        )
    ]

    private static func fixedFeast(
        _ id: String,
        _ en: String,
        _ la: String,
        _ month: Int,
        _ day: Int,
        _ rank: FeastRank,
        marian: Bool = false,
        set: MysterySetKind?,
        _ summary: String
    ) -> Feast {
        Feast(
            id: id,
            name: BilingualText(english: en, latin: la),
            summary: summary,
            suggestedMysterySet: set,
            isMarian: marian,
            rank: rank,
            dateProvider: { year in LiturgicalCalendar.date(year: year, month: month, day: day) }
        )
    }
}

extension FeastCatalog {
    /// Familiar names already used in feast copy when they are not part of the liturgical title.
    /// Keys are existing feast ids from `FeastCatalog.all`.
    static let searchAliases: [String: [String]] = [
        "presentation": ["Candlemas"],
        "mary-mother-of-god": ["Theotokos"],
        "holy-thursday": ["Holy Thursday"],
        "good-friday": ["Good Friday"],
        "corpus-christi": ["Corpus Christi"],
        "divine-mercy": ["Divine Mercy Sunday"],
        "christ-the-king": ["Christ the King"],
        "all-souls": ["All Souls Day"]
    ]

    static func matchesSearch(_ feast: Feast, query: String) -> Bool {
        let query = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return false }
        let fields = [feast.name.english, feast.name.latin, feast.shortTitle] + (searchAliases[feast.id] ?? [])
        return fields.contains { $0.localizedStandardContains(query) }
    }

    /// Feasts whose name, Latin title, short title, or known alias matches `query`,
    /// each paired with its next celebration on or after `date`.
    static func searchResults(matching query: String, from date: Date = .now, calendar: Calendar = .current) -> [DatedFeast] {
        let query = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return [] }
        let start = calendar.startOfDay(for: date)
        let year = LiturgicalCalendar.year(of: date)
        let upcoming = (year...year + 1)
            .flatMap { dated(in: $0, calendar: calendar) }
            .filter { $0.date >= start }
        var seen = Set<String>()
        return upcoming.filter { item in
            guard seen.insert(item.feast.id).inserted else { return false }
            return matchesSearch(item.feast, query: query)
        }
    }
}

/// A short line for Home on a major feast: what today celebrates, then "Many pray the X Mysteries <occasion>".
/// Only these feasts change Home's default set; other feasts follow the weekday there.
struct FeastCelebration: Equatable, Sendable {
    /// First sentence, e.g. "Today we celebrate the birth of our Lord."
    var today: String
    /// Ends the second sentence, e.g. "at Christmas".
    var occasion: String
}

extension Feast {
    var celebration: FeastCelebration? { FeastCatalog.celebrations[id] }
    /// Home and the Learn screen offer this feast's set instead of the weekday's.
    var recommendsOnHome: Bool { suggestedMysterySet != nil && celebration != nil }
}

extension FeastCatalog {
    static let celebrations: [String: FeastCelebration] = [
        "annunciation": FeastCelebration(today: "Today the angel Gabriel announces to Mary that she will bear the Son of God.", occasion: "on the Annunciation"),
        "assumption": FeastCelebration(today: "Today we celebrate Mary taken up body and soul into the glory of heaven.", occasion: "on the Assumption"),
        "immaculate-conception": FeastCelebration(today: "Today we celebrate Mary, conceived without original sin.", occasion: "on the Immaculate Conception"),
        "christmas": FeastCelebration(today: "Today we celebrate the birth of our Lord.", occasion: "at Christmas"),
        "ash-wednesday": FeastCelebration(today: "Today we begin Lent with prayer, fasting and repentance.", occasion: "on Ash Wednesday"),
        "holy-thursday": FeastCelebration(today: "Today we remember the Last Supper and the gift of the Eucharist.", occasion: "on Holy Thursday"),
        "good-friday": FeastCelebration(today: "Today we remember the Passion and death of our Lord on the Cross.", occasion: "on Good Friday"),
        "easter": FeastCelebration(today: "Today we celebrate the Resurrection of our Lord.", occasion: "at Easter"),
        "pentecost": FeastCelebration(today: "Today the Holy Spirit comes down upon Mary and the apostles.", occasion: "at Pentecost"),
        "corpus-christi": FeastCelebration(today: "Today we adore the Lord truly present in the Eucharist.", occasion: "on Corpus Christi"),
        "baptism-movable": FeastCelebration(today: "Today we celebrate the Lord's baptism in the Jordan.", occasion: "on the Baptism of the Lord"),
    ]
}

extension FeastCatalog {
    /// One-line, calm subtitles for feast list rows. Sentence case, no full stop.
    static let taglines: [String: String] = [
        "mary-mother-of-god": "Honoring Mary as Mother of God",
        "epiphany": "Christ revealed to the nations",
        "presentation": "Jesus presented in the Temple",
        "lourdes": "Mary appears to Saint Bernadette",
        "joseph": "Guardian of the Redeemer",
        "annunciation": "The Word becomes flesh",
        "fatima": "Mary calls the world to prayer",
        "visitation": "Mary visits her cousin Elizabeth",
        "peter-paul": "Pillars of the early Church",
        "carmel": "Mary, mother of Carmel",
        "assumption": "Mary taken up into heaven",
        "queenship": "Mary crowned Queen of Heaven",
        "nativity-mary": "The birth of Our Lady",
        "holy-name-mary": "Honoring the name of Mary",
        "sorrows": "Mary stands beside the cross",
        "michael": "The archangels who serve God",
        "guardian-angels": "The angels who watch over us",
        "rosary": "Giving thanks for the Rosary",
        "all-saints": "Celebrating all the saints in heaven",
        "all-souls": "Remembering the faithful departed",
        "presentation-mary": "A life offered to God",
        "immaculate-conception": "Mary, conceived without sin",
        "guadalupe": "Mother of the Americas",
        "christmas": "The birth of Jesus",
        "ash-wednesday": "The season of Lent begins",
        "palm-sunday": "Jesus enters Jerusalem",
        "holy-thursday": "The Lord's Supper",
        "good-friday": "Christ dies on the cross",
        "holy-saturday": "Waiting in silence at the tomb",
        "easter": "Christ is risen",
        "divine-mercy": "Trusting in God's mercy",
        "ascension": "Jesus ascends into heaven",
        "pentecost": "The Holy Spirit comes down",
        "mother-of-the-church": "Mary, Mother of the Church",
        "trinity": "One God in three Persons",
        "corpus-christi": "The Body and Blood of Christ",
        "sacred-heart": "The loving heart of Jesus",
        "immaculate-heart": "The pure heart of Mary",
        "christ-the-king": "Christ, King of all creation",
        "advent-1": "Preparing for Christ's coming",
        "baptism-movable": "Jesus is baptized in the Jordan",
        "john-baptist": "The birth of the Lord's forerunner",
        "joachim-anne": "The parents of Mary",
        "transfiguration": "Christ's glory revealed on the mountain",
        "holy-cross": "The Cross, sign of salvation",
        "loreto": "The holy house of Nazareth",
        "holy-family": "Jesus, Mary and Joseph at home",
    ]
}

extension Feast {
    var tagline: String { FeastCatalog.taglines[id] ?? "" }
}
