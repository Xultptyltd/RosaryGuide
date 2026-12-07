package app.rosaryguide.core.data.session

import app.rosaryguide.core.model.MysterySetKind
import kotlinx.serialization.Serializable

@Serializable
enum class IntentionCategory {
    Personal,
    Someone,
    World,
    ;

    val title: String
        get() = when (this) {
            Personal -> "Personal"
            Someone -> "Someone else"
            World -> "Church & world"
        }

    val storageName: String
        get() = when (this) {
            Personal -> "personal"
            Someone -> "someone"
            World -> "world"
        }

    val defaultAccent: IntentionAccent
        get() = when (this) {
            Personal -> IntentionAccent.MintGreen
            Someone -> IntentionAccent.SkyBlue
            World -> IntentionAccent.Purple
        }

    companion object {
        fun fromStorage(raw: String?): IntentionCategory? = when (raw) {
            "personal" -> Personal
            "someone" -> Someone
            "world" -> World
            "papal" -> World
            else -> null
        }
    }
}

@Serializable
enum class IntentionAccent {
    MintGreen,
    SkyBlue,
    Purple,
    ;

    val storageName: String
        get() = when (this) {
            MintGreen -> "mintGreen"
            SkyBlue -> "skyBlue"
            Purple -> "purple"
        }

    companion object {
        fun fromStorage(raw: String?): IntentionAccent? = when (raw) {
            "mintGreen" -> MintGreen
            "skyBlue" -> SkyBlue
            "purple" -> Purple
            else -> null
        }
    }
}

@Serializable
data class OfferIntention(
    val id: String,
    val title: String,
    val note: String? = null,
    val category: IntentionCategory = IntentionCategory.Personal,
    val accent: IntentionAccent = IntentionAccent.MintGreen,
    val emoji: String? = "🙏",
    val sourceId: String? = null,
    val isPinned: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val archivedAtEpochMs: Long? = null,
    val expiresAtEpochMs: Long? = null,
    val suggestOn: List<String> = emptyList(),
    val timesCarried: Int = 0,
    /** Last time a Rosary was offered for it (synced as `lastCarriedAt`). */
    val lastCarriedAtEpochMs: Long? = null,
    /** Last edit on any device (synced as `updatedAt`); newest edit wins a sync conflict. */
    val updatedAtEpochMs: Long? = null,
) {
    val isPapal: Boolean get() = sourceId?.startsWith("pope-") == true
    val isArchived: Boolean get() = archivedAtEpochMs != null
    val displayEmoji: String get() = emoji?.takeIf { it.isNotBlank() } ?: "🙏"
}

object IntentionPrivacy {
    const val MASKED_TEXT = "Hidden"

    fun hides(intention: OfferIntention, hidden: Boolean): Boolean =
        hidden && !intention.isPapal

    fun displayTitle(intention: OfferIntention, hidden: Boolean): String =
        if (hides(intention, hidden)) MASKED_TEXT else intention.title
}

/** "Last prayed" on the intention detail screen (iOS `lastPrayedRelative` / `lastPrayedExact`). */
object IntentionLastPrayed {
    const val NOT_YET = "Not yet prayed"

    fun relative(
        lastCarriedAtEpochMs: Long?,
        nowEpochMs: Long,
        zone: java.time.ZoneId,
        locale: java.util.Locale = java.util.Locale.getDefault(),
    ): String {
        val last = lastCarriedAtEpochMs ?: return NOT_YET
        val date = java.time.Instant.ofEpochMilli(last).atZone(zone).toLocalDate()
        val today = java.time.Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate()
        if (date == today) return "Today"
        if (date == today.minusDays(1)) return "Yesterday"
        val days = maxOf(0L, java.time.temporal.ChronoUnit.DAYS.between(date, today))
        if (days in 2..6) return date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale)
        if (days < 28) {
            val weeks = maxOf(1L, days / 7)
            return if (weeks == 1L) "1 week ago" else "$weeks weeks ago"
        }
        val period = java.time.Period.between(date, today)
        if (period.years >= 1) return if (period.years == 1) "1 year ago" else "${period.years} years ago"
        val months = maxOf(1, period.months)
        return if (months == 1) "1 month ago" else "$months months ago"
    }

    fun exact(lastCarriedAtEpochMs: Long?, zone: java.time.ZoneId, locale: java.util.Locale = java.util.Locale.getDefault()): String {
        val last = lastCarriedAtEpochMs ?: return NOT_YET
        return java.time.Instant.ofEpochMilli(last).atZone(zone).toLocalDate()
            .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG).withLocale(locale))
    }
}

/** True when [expiresAtEpochMs] is in the past. Nil expiry never expires. */
fun OfferIntention.isExpired(nowEpochMs: Long): Boolean =
    expiresAtEpochMs?.let { it <= nowEpochMs } ?: false

/** First mystery set in [OfferIntention.suggestOn], if it parses. */
fun OfferIntention.associatedMystery(): MysterySetKind? =
    suggestOn.firstNotNullOfOrNull { raw ->
        MysterySetKind.entries.find { it.name.equals(raw, ignoreCase = true) }
    }

fun OfferIntention.isSuggested(on: MysterySetKind): Boolean = associatedMystery() == on
