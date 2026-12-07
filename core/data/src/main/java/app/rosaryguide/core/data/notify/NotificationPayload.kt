package app.rosaryguide.core.data.notify

import app.rosaryguide.core.data.catalog.FeastCatalog
import app.rosaryguide.core.model.DatedFeast
import app.rosaryguide.core.model.Feast
import java.time.LocalDate

/**
 * Keys written into a notification's extras so a tap can be routed.
 * Names match iOS `NotificationService.UserInfoKey` / `PayloadType`.
 */
object NotificationPayload {
    const val TYPE = "type"
    const val FEAST_ID = "feastId"
    const val FEAST_IDS = "feastIds"
    const val FEAST_DATE = "feastDate"
    const val QUOTE_ID = "quoteId"

    const val TYPE_FEAST = "feast"
    const val TYPE_QUOTE = "quote"

    /** yyyy-MM-dd of the feast day, for extras and for resolving a tap. */
    fun feastDateString(date: LocalDate): String = date.toString()

    fun feastDate(from: String): LocalDate? = runCatching { LocalDate.parse(from) }.getOrNull()

    /**
     * Payload for a day's feast-day alert. The highest-rank feast is `feastId`
     * (the page a tap opens). Ties in rank break by id, ascending.
     */
    fun feastUserInfo(feasts: List<Feast>, day: LocalDate): ReminderPayload {
        val ranked = feasts.sortedWith(
            compareByDescending<Feast> { it.rank.precedence }.thenBy { it.id },
        )
        return ReminderPayload(
            type = TYPE_FEAST,
            feastId = ranked.firstOrNull()?.id,
            feastIds = ranked.map { it.id },
            feastDate = feastDateString(day),
        )
    }

    fun quoteUserInfo(quoteId: String): ReminderPayload =
        ReminderPayload(type = TYPE_QUOTE, quoteId = quoteId)
}

/** Structured extras carried on a scheduled reminder and copied onto the tap Intent. */
data class ReminderPayload(
    val type: String? = null,
    val feastId: String? = null,
    val feastIds: List<String> = emptyList(),
    val feastDate: String? = null,
    val quoteId: String? = null,
)

/**
 * A destination opened from a notification tap. Parsing is pure so it can be
 * unit-tested and stays aligned with iOS `NotificationRoute`.
 */
sealed class NotificationRoute {
    data class Feast(val id: String, val date: LocalDate?) : NotificationRoute()

    /**
     * Reads the feast id and optional day from a notification payload.
     * Returns null when the payload has no feast id (legacy notifications
     * scheduled before this key existed, or a non-feast notification).
     */
    companion object {
        fun from(userInfo: Map<String, Any?>, feastDate: (String) -> LocalDate? = NotificationPayload::feastDate): NotificationRoute? {
            val feastId = (userInfo[NotificationPayload.FEAST_ID] as? String)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
            val raw = userInfo[NotificationPayload.FEAST_DATE] as? String
            val date = raw?.let(feastDate)
            return Feast(id = feastId, date = date)
        }
    }

    /** Resolves this route to a dated feast for navigation, even if Home has not loaded. */
    fun datedFeast(from: LocalDate): DatedFeast? = when (this) {
        is Feast -> FeastCatalog.datedOccurrence(id = id, on = date, from = from)
    }
}
