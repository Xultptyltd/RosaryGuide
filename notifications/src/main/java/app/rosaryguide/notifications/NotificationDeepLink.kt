package app.rosaryguide.notifications

import android.content.Intent
import app.rosaryguide.core.data.notify.NotificationPayload
import app.rosaryguide.core.data.notify.NotificationRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds a feast-day notification tap until the Feasts tab can open the info page.
 * Installed on the launch activity so a cold start from a notification is not missed,
 * even before Home or the tab bar has appeared. Also handles [onNewIntent] from the background.
 */
object NotificationDeepLink {
    private val _pending = MutableStateFlow<NotificationRoute?>(null)
    val pending: StateFlow<NotificationRoute?> = _pending.asStateFlow()

    fun handle(intent: Intent?) {
        if (intent == null || !looksLikeNotification(intent)) return
        _pending.value = NotificationRoute.from(intent.notificationUserInfo())
    }

    fun clear() {
        _pending.value = null
    }

    fun looksLikeNotification(intent: Intent): Boolean {
        if (intent.action == ReminderScheduler.ACTION_OPEN) return true
        val type = intent.getStringExtra(NotificationPayload.TYPE)
        val feastId = intent.getStringExtra(NotificationPayload.FEAST_ID)
        return type == NotificationPayload.TYPE_FEAST ||
            type == NotificationPayload.TYPE_QUOTE ||
            !feastId.isNullOrBlank()
    }
}

fun Intent.notificationUserInfo(): Map<String, Any?> = mapOf(
    NotificationPayload.TYPE to getStringExtra(NotificationPayload.TYPE),
    NotificationPayload.FEAST_ID to getStringExtra(NotificationPayload.FEAST_ID),
    NotificationPayload.FEAST_DATE to getStringExtra(NotificationPayload.FEAST_DATE),
    NotificationPayload.FEAST_IDS to getStringArrayListExtra(NotificationPayload.FEAST_IDS),
    NotificationPayload.QUOTE_ID to getStringExtra(NotificationPayload.QUOTE_ID),
)
