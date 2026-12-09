import Foundation

/// A short Scripture passage associated with a feast (Mass proper when general, or a classic
/// traditional association). Titles avoid claiming a year A/B/C proper or “today’s Mass” uniquely.
/// Excerpts are the Douay-Rheims Bible, Challoner revision, 1899 American edition
/// (eBible.org, public domain), in the brief liturgical windows used in MysteryCatalog.
/// On-screen references keep modern Catholic book names and numbering (for example
/// Psalm 23, 2 Samuel, Revelation); the wording is the corresponding Challoner text.
struct FeastScripturePassage: Identifiable, Hashable, Sendable {
    var id: String
    var reference: String
    /// Soft label (e.g. "From the Gospel", "From the First Reading", or an associated/Common note).
    var title: String
    var excerpt: String
    /// Home-sized sentence for the Catholic Public Domain Version; `nil` for the
    /// Douay-Rheims text (Home derives its first sentence).
    var homeExcerpt: String? = nil
}

enum FeastScriptures {
    /// Douay-Rheims passages (the app's original text).
    static func passages(for id: String) -> [FeastScripturePassage] {
        table[id] ?? []
    }

    /// Passages in the chosen translation. The Catholic Public Domain Version (and the
    /// hidden legacy value that reads as it) comes from `CPDVScripture`; the
    /// Douay-Rheims and the Vulgate show the Douay-Rheims English, as before.
    static func passages(for id: String, translation: BibleTranslation) -> [FeastScripturePassage] {
        let base = passages(for: id)
        guard translation.resolved == .cpdv else { return base }
        return base.map { passage in
            guard let entry = CPDVScripture.feastPassages[passage.id] else { return passage }
            var copy = passage
            copy.excerpt = entry.text
            copy.homeExcerpt = entry.home
            return copy
        }
    }

    static var coveredIds: Set<String> { Set(table.keys) }

    private static func p(_ id: String, _ reference: String, _ title: String, _ excerpt: String) -> FeastScripturePassage {
        FeastScripturePassage(id: id, reference: reference, title: title, excerpt: excerpt)
    }

    // MARK: - Catalog (feast-linked excerpts; not a claim of unique daily Mass propers)

    private static let table: [String: [FeastScripturePassage]] = [
        "mary-mother-of-god": [
            p("mmog-1", "Galatians 4:4-5", "From the Second Reading",
              "But when the fulness of the time was come, God sent his Son, made of a woman, made under the law: That he might redeem them who were under the law: that we might receive the adoption of sons."),
            p("mmog-2", "Luke 2:16-19", "From the Gospel",
              "And they came with haste; and they found Mary and Joseph, and the infant lying in the manger. And seeing, they understood of the word that had been spoken to them concerning this child. And all that heard, wondered; and at those things that were told them by the shepherds. But Mary kept all these words, pondering them in her heart.")
        ],
        "epiphany": [
            p("eph-1", "Isaiah 60:1-3", "From the First Reading",
              "Arise, be enlightened, O Jerusalem: for thy light is come, and the glory of the Lord is risen upon thee. For behold darkness shall cover the earth, and a mist the people: but the Lord shall arise upon thee, and his glory shall be seen upon thee. And the Gentiles shall walk in thy light, and kings in the brightness of thy rising."),
            p("eph-2", "Matthew 2:1-2, 11", "From the Gospel",
              "When Jesus therefore was born in Bethlehem of Juda, in the days of king Herod, behold, there came wise men from the east to Jerusalem. Saying, Where is he that is born king of the Jews? For we have seen his star in the east, and are come to adore him. … And entering into the house, they found the child with Mary his mother, and falling down they adored him; and opening their treasures, they offered him gifts; gold, frankincense, and myrrh.")
        ],
        "mother-of-the-church": [
            p("motc-1", "John 19:25-27", "From the Gospel",
              "Now there stood by the cross of Jesus, his mother, and his mother’s sister, Mary of Cleophas, and Mary Magdalen. When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own."),
            p("motc-2", "Acts 1:14", "Associated reading",
              "All these were persevering with one mind in prayer with the women, and Mary the mother of Jesus, and with his brethren.")
        ],
        "baptism-movable": [
            p("bap-1", "Isaiah 42:1", "From the First Reading",
              "Behold my servant, I will uphold him: my elect, my soul delighteth in him: I have given my spirit upon him, he shall bring forth judgment to the Gentiles."),
            p("bap-2", "Matthew 3:16-17", "From the Gospel",
              "And Jesus being baptized, forthwith came out of the water: and lo, the heavens were opened to him: and he saw the Spirit of God descending as a dove, and coming upon him. And behold a voice from heaven, saying: This is my beloved Son, in whom I am well pleased.")
        ],
        "presentation": [
            p("pres-1", "Malachi 3:1", "From the First Reading",
              "Behold I send my angel, and he shall prepare the way before my face. And presently the Lord, whom you seek, and the angel of the testament, whom you desire, shall come to his temple. Behold he cometh, saith the Lord of hosts."),
            p("pres-2", "Luke 2:22, 29-32", "From the Gospel",
              "And after the days of her purification, according to the law of Moses, were accomplished, they carried him to Jerusalem, to present him to the Lord: … Now thou dost dismiss thy servant, O Lord, according to thy word in peace; Because my eyes have seen thy salvation, Which thou hast prepared before the face of all peoples: A light to the revelation of the Gentiles, and the glory of thy people Israel.")
        ],
        "lourdes": [
            p("lou-1", "Genesis 3:15", "First Reading (associated)",
              "I will put enmities between thee and the woman, and thy seed and her seed: she shall crush thy head, and thou shalt lie in wait for her heel."),
            p("lou-2", "Luke 1:28, 30-31", "Gospel (Common of the BVM)",
              "And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women. … And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus.")
        ],
        "ash-wednesday": [
            p("ash-1", "Joel 2:12-13", "From the First Reading",
              "Now therefore saith the Lord: Be converted to me with all your heart, in fasting, and in weeping, and in mourning. And rend your hearts, and not your garments, and turn to the Lord your God: for he is gracious and merciful, patient and rich in mercy, and ready to repent of the evil."),
            p("ash-2", "Matthew 6:16-18", "From the Gospel",
              "And when you fast, be not as the hypocrites, sad. For they disfigure their faces, that they may appear unto men to fast. Amen I say to you, they have received their reward. But thou, when thou fastest anoint thy head, and wash thy face; That thou appear not to men to fast, but to thy Father who is in secret: and thy Father who seeth in secret, will repay thee.")
        ],
        "joseph": [
            p("jos-1", "2 Samuel 7:12, 16", "From the First Reading",
              "And when thy days shall be fulfilled, and thou shalt sleep with thy fathers, I will raise up thy seed after thee, which shall proceed out of thy bowels, and I will establish his kingdom. … And thy house shall be faithful, and thy kingdom for ever before thy face, and thy throne shall be firm for ever."),
            p("jos-2", "Matthew 1:20-21, 24", "From the Gospel",
              "But while he thought on these things, behold the angel of the Lord appeared to him in his sleep, saying: Joseph, son of David, fear not to take unto thee Mary thy wife, for that which is conceived in her, is of the Holy Ghost. And she shall bring forth a son: and thou shalt call his name JESUS. For he shall save his people from their sins. … And Joseph rising up from sleep, did as the angel of the Lord had commanded him, and took unto him his wife.")
        ],
        "annunciation": [
            p("ann-1", "Isaiah 7:14", "From the First Reading",
              "Therefore the Lord himself shall give you a sign. Behold a virgin shall conceive, and bear a son, and his name shall be called Emmanuel."),
            p("ann-2", "Luke 1:26-28, 38", "From the Gospel",
              "And in the sixth month, the angel Gabriel was sent from God into a city of Galilee, called Nazareth, To a virgin espoused to a man whose name was Joseph, of the house of David; and the virgin’s name was Mary. And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women. … And Mary said: Behold the handmaid of the Lord; be it done to me according to thy word. And the angel departed from her.")
        ],
        "palm-sunday": [
            p("palm-1", "Philippians 2:6-8", "From the Second Reading",
              "Who being in the form of God, thought it not robbery to be equal with God: But emptied himself, taking the form of a servant, being made in the likeness of men, and in habit found as a man. He humbled himself, becoming obedient unto death, even to the death of the cross."),
            p("palm-2", "Matthew 21:9", "From the Gospel at the Procession",
              "And the multitudes that went before and that followed, cried, saying: Hosanna to the son of David: Blessed is he that cometh in the name of the Lord: Hosanna in the highest.")
        ],
        "holy-thursday": [
            p("ht-1", "1 Corinthians 11:23-25", "From the Second Reading",
              "For I have received of the Lord that which also I delivered unto you, that the Lord Jesus, the same night in which he was betrayed, took bread. And giving thanks, broke, and said: Take ye, and eat: this is my body, which shall be delivered for you: this do for the commemoration of me. In like manner also the chalice, after he had supped, saying: This chalice is the new testament in my blood: this do ye, as often as you shall drink, for the commemoration of me."),
            p("ht-2", "John 13:14-15", "From the Gospel",
              "If then I being your Lord and Master, have washed your feet; you also ought to wash one another’s feet. For I have given you an example, that as I have done to you, so you do also.")
        ],
        "good-friday": [
            p("gf-1", "Isaiah 53:4-5", "From the First Reading",
              "Surely he hath borne our infirmities and carried our sorrows: and we have thought him as it were a leper, and as one struck by God and afflicted. But he was wounded for our iniquities, he was bruised for our sins: the chastisement of our peace was upon him, and by his bruises we are healed."),
            p("gf-2", "John 19:26-27, 30", "From the Gospel",
              "When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own. … Jesus therefore, when he had taken the vinegar, said: It is consummated. And bowing his head, he gave up the ghost.")
        ],
        "holy-saturday": [
            p("hs-1", "Romans 6:3-4", "From the Easter Vigil (Epistle)",
              "Know you not that all we, who are baptized in Christ Jesus, are baptized in his death? For we are buried together with him by baptism into death; that as Christ is risen from the dead by the glory of the Father, so we also may walk in newness of life."),
            p("hs-2", "Matthew 28:5-6", "From the Easter Vigil (Gospel)",
              "And the angel answering, said to the women: Fear not you; for I know that you seek Jesus who was crucified. He is not here, for he is risen, as he said. Come, and see the place where the Lord was laid.")
        ],
        "easter": [
            p("eas-1", "Colossians 3:1-4", "From the Second Reading",
              "Therefore, if you be risen with Christ, seek the things that are above; where Christ is sitting at the right hand of God: Mind the things that are above, not the things that are upon the earth. For you are dead; and your life is hid with Christ in God. When Christ shall appear, who is your life, then you also shall appear with him in glory."),
            p("eas-2", "John 20:1, 6-8", "From the Gospel",
              "And on the first day of the week, Mary Magdalen cometh early, when it was yet dark, unto the sepulchre; and she saw the stone taken away from the sepulchre. … Then cometh Simon Peter, following him, and went into the sepulchre, and saw the linen cloths lying, And the napkin that had been about his head, not lying with the linen cloths, but apart, wrapped up into one place. Then that other disciple also went in, who came first to the sepulchre: and he saw, and believed.")
        ],
        "divine-mercy": [
            p("dm-1", "1 John 5:4-6", "Second Reading (associated)",
              "For whatsoever is born of God, overcometh the world: and this is the victory which overcometh the world, our faith. Who is he that overcometh the world, but he that believeth that Jesus is the Son of God? This is he that came by water and blood, Jesus Christ: not by water only, but by water and blood. And it is the Spirit which testifieth, that Christ is the truth."),
            p("dm-2", "John 20:19-22, 27-28", "From the Gospel",
              "Now when it was late that same day, the first of the week, and the doors were shut, where the disciples were gathered together, for fear of the Jews, Jesus came and stood in the midst, and said to them: Peace be to you. And when he had said this, he shewed them his hands and his side. The disciples therefore were glad, when they saw the Lord. He said therefore to them again: Peace be to you. As the Father hath sent me, I also send you. When he had said this, he breathed on them; and he said to them: Receive ye the Holy Ghost. … Then he saith to Thomas: Put in thy finger hither, and see my hands; and bring hither thy hand, and put it into my side; and be not faithless, but believing. Thomas answered, and said to him: My Lord, and my God.")
        ],
        "fatima": [
            p("fat-1", "Revelation 12:1", "First Reading (associated)",
              "And a great sign appeared in heaven: A woman clothed with the sun, and the moon under her feet, and on her head a crown of twelve stars:"),
            p("fat-2", "Luke 1:38", "Gospel (Common of the BVM)",
              "And Mary said: Behold the handmaid of the Lord; be it done to me according to thy word. And the angel departed from her.")
        ],
        "ascension": [
            p("asc-1", "Acts 1:8-11", "From the First Reading",
              "But you shall receive the power of the Holy Ghost coming upon you, and you shall be witnesses unto me in Jerusalem, and in all Judea, and Samaria, and even to the uttermost part of the earth. And when he had said these things, while they looked on, he was raised up: and a cloud received him out of their sight. And while they were beholding him going up to heaven, behold two men stood by them in white garments. Who also said: Ye men of Galilee, why stand you looking up to heaven? This Jesus who is taken up from you into heaven, shall so come, as you have seen him going into heaven."),
            p("asc-2", "Mark 16:15, 19", "From the Gospel",
              "And he said to them: Go ye into the whole world, and preach the gospel to every creature. … And the Lord Jesus, after he had spoken to them, was taken up into heaven, and sitteth on the right hand of God.")
        ],
        "pentecost": [
            p("pen-1", "Acts 2:1-4", "From the First Reading",
              "And when the days of the Pentecost were accomplished, they were all together in one place: And suddenly there came a sound from heaven, as of a mighty wind coming, and it filled the whole house where they were sitting. And there appeared to them parted tongues as it were of fire, and it sat upon every one of them: And they were all filled with the Holy Ghost, and they began to speak with divers tongues, according as the Holy Ghost gave them to speak."),
            p("pen-2", "John 20:21-22", "From the Gospel",
              "He said therefore to them again: Peace be to you. As the Father hath sent me, I also send you. When he had said this, he breathed on them; and he said to them: Receive ye the Holy Ghost.")
        ],
        "visitation": [
            p("vis-1", "Zephaniah 3:14, 17", "From the First Reading",
              "Give praise, O daughter of Sion: shout, O Israel: be glad, and rejoice with all thy heart, O daughter of Jerusalem. … The Lord thy God in the midst of thee is mighty, he will save: he will rejoice over thee with gladness, he will be silent in his love, he will be joyful over thee in praise."),
            p("vis-2", "Luke 1:39-42, 46-47", "From the Gospel",
              "And Mary rising up in those days, went into the hill country with haste into a city of Juda. And she entered into the house of Zachary, and saluted Elizabeth. And it came to pass, that when Elizabeth heard the salutation of Mary, the infant leaped in her womb. And Elizabeth was filled with the Holy Ghost: And she cried out with a loud voice, and said: Blessed art thou among women, and blessed is the fruit of thy womb. … And Mary said: My soul doth magnify the Lord. And my spirit hath rejoiced in God my Saviour.")
        ],
        "trinity": [
            p("tri-1", "Romans 5:1-2, 5", "From the Second Reading",
              "Being justified therefore by faith, let us have peace with God, through our Lord Jesus Christ: By whom also we have access through faith into this grace, wherein we stand, and glory in the hope of the glory of the sons of God. … And hope confoundeth not: because the charity of God is poured forth in our hearts, by the Holy Ghost, who is given to us."),
            p("tri-2", "Matthew 28:18-20", "From the Gospel",
              "And Jesus coming, spoke to them, saying: All power is given to me in heaven and in earth. Going therefore, teach ye all nations; baptizing them in the name of the Father, and of the Son, and of the Holy Ghost. Teaching them to observe all things whatsoever I have commanded you: and behold I am with you all days, even to the consummation of the world.")
        ],
        "corpus-christi": [
            p("cc-1", "1 Corinthians 10:16-17", "From the Second Reading",
              "The chalice of benediction, which we bless, is it not the communion of the blood of Christ? And the bread, which we break, is it not the partaking of the body of the Lord? For we, being many, are one bread, one body, all that partake of one bread."),
            p("cc-2", "John 6:51", "From the Gospel",
              "I am the living bread which came down from heaven.")
        ],
        "sacred-heart": [
            p("sh-1", "Hosea 11:3-4", "From the First Reading",
              "And I was like a foster father to Ephraim, I carried them in my arms: and they knew not that I healed them. I will draw them with the cords of Adam, with the bands of love: and I will be to them as one that taketh off the yoke on their jaws: and I put his meat to him that he might eat."),
            p("sh-2", "John 19:34-37", "From the Gospel",
              "But one of the soldiers with a spear opened his side, and immediately there came out blood and water. And he that saw it, hath given testimony, and his testimony is true. And he knoweth that he saith true; that you also may believe. For these things were done, that the scripture might be fulfilled: You shall not break a bone of him. And again another scripture saith: They shall look on him whom they pierced.")
        ],
        "immaculate-heart": [
            p("ih-1", "Isaiah 61:9-10", "First Reading (associated)",
              "And they shall know their seed among the Gentiles, and their offspring in the midst of peoples: all that shall see them, shall know them, that these are the seed which the Lord hath blessed. I will greatly rejoice in the Lord, and my soul shall be joyful in my God: for he hath clothed me with the garments of salvation: and with the robe of justice he hath covered me, as a bridegroom decked with a crown, and as a bride adorned with her jewels."),
            p("ih-2", "Luke 2:51", "From the Gospel",
              "And he went down with them, and came to Nazareth, and was subject to them. And his mother kept all these words in her heart.")
        ],
        "john-baptist": [
            p("jb-1", "Isaiah 49:1, 5-6", "From the First Reading",
              "Give ear, ye islands, and hearken, ye people from afar. The Lord hath called me from the womb, from the bowels of my mother he hath been mindful of my name. … And now saith the Lord, that formed me from the womb to be his servant, that I may bring back Jacob unto him, and Israel will not be gathered together: and I am glorified in the eyes of the Lord, and my God is made my strength. And he said: It is a small thing that thou shouldst be my servant to raise up the tribes of Jacob, and to convert the dregs of Israel. Behold, I have given thee to be the light of the Gentiles, that thou mayst be my salvation even to the farthest part of the earth."),
            p("jb-2", "Luke 1:57-66, 80", "From the Gospel",
              "Now Elizabeth’s full time of being delivered was come, and she brought forth a son. And her neighbours and kinsfolks heard that the Lord had shewed his great mercy towards her, and they congratulated with her. And it came to pass, that on the eighth day they came to circumcise the child, and they called him by his father’s name Zachary. And his mother answering, said: Not so; but he shall be called John. And they said to her: There is none of thy kindred that is called by this name. And they made signs to his father, how he would have him called. And demanding a writing table, he wrote, saying: John is his name. And they all wondered. And immediately his mouth was opened, and his tongue loosed, and he spoke, blessing God. And fear came upon all their neighbours; and all these things were noised abroad over all the hill country of Judea. And all they that had heard them laid them up in their heart, saying: What an one, think ye, shall this child be? For the hand of the Lord was with him. … And the child grew, and was strengthened in spirit; and was in the deserts until the day of his manifestation to Israel.")
        ],
        "peter-paul": [

            p("pp-1", "Acts 12:5-7, 11", "From the First Reading",
              "Peter therefore was kept in prison. But prayer was made without ceasing by the church unto God for him. And when Herod would have brought him forth, the same night Peter was sleeping between two soldiers, bound with two chains: and the keepers before the door kept the prison. And behold an angel of the Lord stood by him: and a light shined in the room: and he striking Peter on the side, raised him up, saying: Arise quickly. And the chains fell off from his hands. … And Peter coming to himself, said: Now I know in very deed, that the Lord hath sent his angel, and hath delivered me out of the hand of Herod, and from all the expectation of the people of the Jews."),
            p("pp-2", "Matthew 16:16-18", "From the Gospel",
              "Simon Peter answered and said: Thou art Christ, the Son of the living God. And Jesus answering, said to him: Blessed art thou, Simon Bar-Jona: because flesh and blood hath not revealed it to thee, but my Father who is in heaven. And I say to thee: That thou art Peter; and upon this rock I will build my church, and the gates of hell shall not prevail against it.")
        ],
        "carmel": [
            p("car-1", "1 Kings 18:36-39", "Classic associated (Elijah on Carmel)",
              "And when it was now time to offer the holocaust, Elias the prophet came near and said: O Lord God of Abraham, and Isaac, and Israel, shew this day that thou art the God of Israel, and I thy servant, and that according to thy commandment I have done all these things. Hear me, O Lord, hear me: that this people may learn, that thou art the Lord God, and that thou hast turned their heart again. Then the fire of the Lord fell, and consumed the holocaust, and the wood, and the stones, and the dust, and licked up the water that was in the trench. And when all the people saw this, they fell on their faces, and they said: The Lord he is God, the Lord he is God."),
            p("car-2", "Luke 11:27-28", "Gospel (Common of the BVM)",
              "And it came to pass, as he spoke these things, a certain woman from the crowd, lifting up her voice, said to him: Blessed is the womb that bore thee, and the paps that gave thee suck. But he said: Yea rather, blessed are they who hear the word of God, and keep it.")
        ],
        "assumption": [
            p("ass-1", "Revelation 11:19a; 12:1", "From the First Reading",
              "And the temple of God was opened in heaven … And a great sign appeared in heaven: A woman clothed with the sun, and the moon under her feet, and on her head a crown of twelve stars:"),
            p("ass-2", "Luke 1:46-49", "From the Gospel",
              "And Mary said: My soul doth magnify the Lord. And my spirit hath rejoiced in God my Saviour. Because he hath regarded the humility of his handmaid; for behold from henceforth all generations shall call me blessed. Because he that is mighty, hath done great things to me; and holy is his name.")
        ],
        "queenship": [
            p("que-1", "Revelation 12:1, 5", "First Reading (associated)",
              "And a great sign appeared in heaven: A woman clothed with the sun, and the moon under her feet, and on her head a crown of twelve stars: … And she brought forth a man child, who was to rule all nations with an iron rod: and her son was taken up to God, and to his throne."),
            p("que-2", "Luke 1:30-33", "From the Gospel",
              "And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus. He shall be great, and shall be called the Son of the most High; and the Lord God shall give unto him the throne of David his father; and he shall reign in the house of Jacob for ever. And of his kingdom there shall be no end.")
        ],
        "nativity-mary": [
            p("nm-1", "Micah 5:2-4a", "From the First Reading",
              "AND THOU, BETHLEHEM Ephrata, art a little one among the thousands of Juda: out of thee shall he come forth unto me that is to be the ruler in Israel: and his going forth is from the beginning, from the days of eternity. Therefore will he give them up even till the time wherein she that travaileth shall bring forth: and the remnant of his brethren shall be converted to the children of Israel. And he shall stand, and feed in the strength of the Lord, in the height of the name of the Lord his God"),
            p("nm-2", "Matthew 1:16, 18", "From the Gospel",
              "And Jacob begot Joseph the husband of Mary, of whom was born Jesus, who is called Christ. … Now the generation of Christ was in this wise. When as his mother Mary was espoused to Joseph, before they came together, she was found with child, of the Holy Ghost.")
        ],
        "holy-name-mary": [
            p("hnm-1", "Sirach 24:19-20", "First Reading (associated)",
              "Come over to me, all ye that desire me, and be filled with my fruits. For my spirit is sweet above honey, and my inheritance above honey and the honeycomb."),
            p("hnm-2", "Luke 1:26-27, 30-31", "From the Gospel",
              "And in the sixth month, the angel Gabriel was sent from God into a city of Galilee, called Nazareth, To a virgin espoused to a man whose name was Joseph, of the house of David; and the virgin’s name was Mary. … And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus.")
        ],
        "sorrows": [
            p("sor-1", "Hebrews 5:7-9", "From the First Reading",
              "Who in the days of his flesh, with a strong cry and tears, offering up prayers and supplications to him that was able to save him from death, was heard for his reverence. And whereas indeed he was the Son of God, he learned obedience by the things which he suffered: And being consummated, he became, to all that obey him, the cause of eternal salvation."),
            p("sor-2", "John 19:25-27", "From the Gospel",
              "Now there stood by the cross of Jesus, his mother, and his mother’s sister, Mary of Cleophas, and Mary Magdalen. When Jesus therefore had seen his mother and the disciple standing whom he loved, he saith to his mother: Woman, behold thy son. After that, he saith to the disciple: Behold thy mother. And from that hour, the disciple took her to his own."),
            p("sor-3", "Luke 2:34-35", "Classic associated",
              "And Simeon blessed them, and said to Mary his mother: Behold this child is set for the fall, and for the resurrection of many in Israel, and for a sign which shall be contradicted; And thy own soul a sword shall pierce, that, out of many hearts, thoughts may be revealed.")
        ],
        "michael": [
            p("mic-1", "Revelation 12:7-9", "From the First Reading",
              "And there was a great battle in heaven, Michael and his angels fought with the dragon, and the dragon fought and his angels: And they prevailed not, neither was their place found any more in heaven. And that great dragon was cast out, that old serpent, who is called the devil and Satan, who seduceth the whole world; and he was cast unto the earth, and his angels were thrown down with him."),
            p("mic-2", "John 1:51", "From the Gospel",
              "And he saith to him: Amen, amen I say to you, you shall see the heaven opened, and the angels of God ascending and descending upon the Son of man."),
            p("mic-3", "Luke 1:26, 28", "Gabriel (classic associated)",
              "And in the sixth month, the angel Gabriel was sent from God into a city of Galilee, called Nazareth, … And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women."),
            p("mic-4", "Tobit 12:15", "Raphael (classic associated)",
              "For I am the angel Raphael, one of the seven, who stand before the Lord.")
        ],
        "guardian-angels": [
            p("ga-1", "Exodus 23:20-21", "From the First Reading",
              "Behold I will send my angel, who shall go before thee, and keep thee in thy journey, and bring thee into the place that I have prepared. Take notice of him, and hear his voice, and do not think him one to be contemned: for he will not forgive when thou hast sinned, and my name is in him."),
            p("ga-2", "Matthew 18:1-5, 10", "From the Gospel",
              "At that hour the disciples came to Jesus, saying: Who thinkest thou is the greater in the kingdom of heaven? And Jesus calling unto him a little child, set him in the midst of them, And said: Amen I say to you, unless you be converted, and become as little children, you shall not enter into the kingdom of heaven. Whosoever therefore shall humble himself as this little child, he is the greater in the kingdom of heaven. And he that shall receive one such little child in my name, receiveth me. … See that you despise not one of these little ones: for I say to you, that their angels in heaven always see the face of my Father who is in heaven.")
        ],
        "rosary": [
            p("ros-1", "Acts 1:12, 14", "First Reading (associated)",
              "Then they returned to Jerusalem from the mount that is called Olivet, which is nigh Jerusalem, within a sabbath day’s journey. … All these were persevering with one mind in prayer with the women, and Mary the mother of Jesus, and with his brethren."),
            p("ros-2", "Luke 1:28, 42", "Gospel roots of the Hail Mary",
              "And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women. … And she cried out with a loud voice, and said: Blessed art thou among women, and blessed is the fruit of thy womb.")
        ],
        "all-saints": [
            p("as-1", "Revelation 7:9-10", "From the First Reading",
              "After this I saw a great multitude, which no man could number, of all nations, and tribes, and peoples, and tongues, standing before the throne, and in sight of the Lamb, clothed with white robes, and palms in their hands: And they cried with a loud voice, saying: Salvation to our God, who sitteth upon the throne, and to the Lamb."),
            p("as-2", "Matthew 5:3-10", "From the Gospel",
              "Blessed are the poor in spirit: for theirs is the kingdom of heaven. Blessed are the meek: for they shall possess the land. Blessed are they that mourn: for they shall be comforted. Blessed are they that hunger and thirst after justice: for they shall have their fill. Blessed are the merciful: for they shall obtain mercy. Blessed are the clean of heart: for they shall see God. Blessed are the peacemakers: for they shall be called children of God. Blessed are they that suffer persecution for justice’ sake: for theirs is the kingdom of heaven.")
        ],
        "all-souls": [
            p("aso-1", "Wisdom 3:1-3", "From the First Reading",
              "But the souls of the just are in the hand of God, and the torment of death shall not touch them. In the sight of the unwise they seemed to die: and their departure was taken for misery: And their going away from us, for utter destruction: but they are in peace."),
            p("aso-2", "John 6:37-40", "From the Gospel",
              "All that the Father giveth to me shall come to me; and him that cometh to me, I will not cast out. Because I came down from heaven, not to do my own will, but the will of him that sent me. Now this is the will of the Father who sent me: that of all that he hath given me, I should lose nothing; but should raise it up again in the last day. And this is the will of my Father that sent me: that every one who seeth the Son, and believeth in him, may have life everlasting, and I will raise him up in the last day.")
        ],
        "presentation-mary": [
            p("pm-1", "Zechariah 2:10-11", "First Reading (associated)",
              "Sing praise, and rejoice, O daughter of Sion: for behold I come, and I will dwell in the midst of thee: saith the Lord. And many nations shall be joined to the Lord in that day, and they shall be my people, and I will dwell in the midst of thee: and thou shalt know that the Lord of hosts hath sent me to thee."),
            p("pm-2", "Matthew 12:50", "Gospel (associated)",
              "For whosoever shall do the will of my Father, that is in heaven, he is my brother, and sister, and mother.")
        ],
        "christ-the-king": [
            p("ctk-1", "Daniel 7:13-14", "From the First Reading",
              "I beheld therefore in the vision of the night, and lo, one like the son of man came with the clouds of heaven, and he came even to the Ancient of days: and they presented him before him. And he gave him power, and glory, and a kingdom: and all peoples, tribes and tongues shall serve him: his power is an everlasting power that shall not be taken away: and his kingdom that shall not be destroyed."),
            p("ctk-2", "John 18:36-37", "From the Gospel",
              "Jesus answered: My kingdom is not of this world. If my kingdom were of this world, my servants would certainly strive that I should not be delivered to the Jews: but now my kingdom is not from hence. Pilate therefore said to him: Art thou a king then? Jesus answered: Thou sayest that I am a king. For this was I born, and for this came I into the world; that I should give testimony to the truth. Every one that is of the truth, heareth my voice.")
        ],
        "advent-1": [
            p("adv-1", "Isaiah 2:3-5", "From the First Reading",
              "And many people shall go, and say: Come and let us go up to the mountain of the Lord, and to the house of the God of Jacob, and he will teach us his ways, and we will walk in his paths: for the law shall come forth from Sion, and the word of the Lord from Jerusalem. And he shall judge the Gentiles, and rebuke many people: and they shall turn their swords into ploughshares, and their spears into sickles: nation shall not lift up sword against nation, neither shall they be exercised any more to war. O house of Jacob, come ye, and let us walk in the light of the Lord."),
            p("adv-2", "Matthew 24:42-44", "From the Gospel",
              "Watch ye therefore, because ye know not what hour your Lord will come. But know this ye, that if the goodman of the house knew at what hour the thief would come, he would certainly watch, and would not suffer his house to be broken open. Wherefore be you also ready, because at what hour you know not the Son of man will come.")
        ],
        "immaculate-conception": [
            p("ic-1", "Genesis 3:9, 14-15", "From the First Reading",
              "And the Lord God called Adam, and said to him: Where art thou? … And the Lord God said to the serpent: Because thou hast done this thing, thou art cursed among all cattle, and beasts of the earth: upon thy breast shalt thou go, and earth shalt thou eat all the days of thy life. I will put enmities between thee and the woman, and thy seed and her seed: she shall crush thy head, and thou shalt lie in wait for her heel."),
            p("ic-2", "Luke 1:26-28, 30-31", "From the Gospel",
              "And in the sixth month, the angel Gabriel was sent from God into a city of Galilee, called Nazareth, To a virgin espoused to a man whose name was Joseph, of the house of David; and the virgin’s name was Mary. And the angel being come in, said unto her: Hail, full of grace, the Lord is with thee: blessed art thou among women. … And the angel said to her: Fear not, Mary, for thou hast found grace with God. Behold thou shalt conceive in thy womb, and shalt bring forth a son; and thou shalt call his name Jesus.")
        ],
        "guadalupe": [
            p("gua-1", "Revelation 12:1", "First Reading (associated)",
              "And a great sign appeared in heaven: A woman clothed with the sun, and the moon under her feet, and on her head a crown of twelve stars:"),
            p("gua-2", "Luke 1:39-45", "From the Gospel",
              "And Mary rising up in those days, went into the hill country with haste into a city of Juda. And she entered into the house of Zachary, and saluted Elizabeth. And it came to pass, that when Elizabeth heard the salutation of Mary, the infant leaped in her womb. And Elizabeth was filled with the Holy Ghost: And she cried out with a loud voice, and said: Blessed art thou among women, and blessed is the fruit of thy womb. And whence is this to me, that the mother of my Lord should come to me? For behold as soon as the voice of thy salutation sounded in my ears, the infant in my womb leaped for joy. And blessed art thou that hast believed, because those things shall be accomplished that were spoken to thee by the Lord.")
        ],
        "christmas": [
            p("xmas-1", "Isaiah 9:6", "From the First Reading",
              "For a CHILD IS BORN to us, and a son is given to us, and the government is upon his shoulder: and his name shall be called, Wonderful, Counsellor, God the Mighty, the Father of the world to come, the Prince of Peace."),
            p("xmas-2", "Luke 2:7-14", "From the Gospel",
              "And she brought forth her firstborn son, and wrapped him up in swaddling clothes, and laid him in a manger; because there was no room for them in the inn. And there were in the same country shepherds watching, and keeping the night watches over their flock. And behold an angel of the Lord stood by them, and the brightness of God shone round about them; and they feared with a great fear. And the angel said to them: Fear not; for, behold, I bring you good tidings of great joy, that shall be to all the people: For, this day, is born to you a Saviour, who is Christ the Lord, in the city of David. And this shall be a sign unto you. You shall find the infant wrapped in swaddling clothes, and laid in a manger. And suddenly there was with the angel a multitude of the heavenly army, praising God, and saying: Glory to God in the highest; and on earth peace to men of good will.")
        ]
    ]
}

extension Feast {
    /// Feast-linked Scripture excerpts (Mass proper when general, or traditional association).
    var scripturePassages: [FeastScripturePassage] {
        FeastScriptures.passages(for: id)
    }

    /// Feast-linked Scripture in the chosen Bible translation.
    func scripturePassages(translation: BibleTranslation) -> [FeastScripturePassage] {
        FeastScriptures.passages(for: id, translation: translation)
    }
}
