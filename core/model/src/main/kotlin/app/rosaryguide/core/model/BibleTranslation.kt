package app.rosaryguide.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Bible translation for the mystery scripture on each decade's announcement.
 * Catholic editions only, all public domain: the Douay-Rheims Bible (Challoner,
 * 1899 American edition, eBible.org) and the Clementine Vulgate. A hidden
 * `.webCatholic` case is kept so older stored values still decode.
 *
 * The deployed Firestore rules only allow 'rsv2ce', 'douayRheims' and 'vulgate'.
 * The hidden `.webCatholic` case still writes the legacy `rsv2ce` token so a
 * rules change is not required. New defaults write `douayRheims`. Displayed
 * English scripture is Douay-Rheims.
 */
@Serializable(with = BibleTranslationSerializer::class)
enum class BibleTranslation(val rawValue: String) {
    Cpdv("cpdv"),
    WebCatholic("webc"),
    DouayRheims("douayRheims"),
    Vulgate("vulgate"),
    ;

    val title: String
        get() = when (this) {
            Cpdv -> "Catholic Public Domain Version"
            WebCatholic -> "World English Bible (Catholic)"
            DouayRheims -> "Douay-Rheims (Challoner)"
            Vulgate -> "Latin Vulgate"
        }

    /**
     * Token for `rosaryConfig.translation` in Firestore. The hidden
     * `.webCatholic` case still writes the legacy `rsv2ce` token.
     */
    val firestoreValue: String
        get() = if (this == WebCatholic) LEGACY_MODERN_RAW_VALUE else rawValue

    /**
     * What is actually shown. The hidden legacy `.webCatholic` value (stored `webc` or
     * Firestore `rsv2ce`) was never a choice offered in Settings, so it reads as the
     * default. The stored or synced value itself is left alone.
     */
    val resolved: BibleTranslation
        get() = if (this == WebCatholic) DEFAULT else this

    companion object {
        /** Value saved by earlier builds for the app's original modern translation. */
        const val LEGACY_MODERN_RAW_VALUE = "rsv2ce"

        /**
         * Translations offered in Settings. `.webCatholic` remains a hidden legacy
         * case so stored `webc` / Firestore `rsv2ce` values still decode, without
         * changing the deployed rules.
         */
        /** The translation a user who never picked one gets: the Catholic Public Domain Version. */
        val DEFAULT: BibleTranslation = Cpdv

        /** Translations offered in Settings, in order: the default first. */
        val selectableCases: List<BibleTranslation> = listOf(Cpdv, DouayRheims, Vulgate)

        fun fromStoredValue(raw: String): BibleTranslation? =
            if (raw == LEGACY_MODERN_RAW_VALUE) WebCatholic
            else entries.firstOrNull { it.rawValue == raw }
    }
}

object BibleTranslationSerializer : KSerializer<BibleTranslation> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("BibleTranslation", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: BibleTranslation) {
        encoder.encodeString(value.rawValue)
    }

    override fun deserialize(decoder: Decoder): BibleTranslation {
        val raw = decoder.decodeString()
        return BibleTranslation.fromStoredValue(raw)
            ?: BibleTranslation.DEFAULT
    }
}
