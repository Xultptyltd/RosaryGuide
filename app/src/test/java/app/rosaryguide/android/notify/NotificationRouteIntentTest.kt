package app.rosaryguide.android.notify

import android.content.Intent
import app.rosaryguide.core.data.notify.NotificationPayload
import app.rosaryguide.core.data.notify.NotificationRoute
import app.rosaryguide.notifications.NotificationDeepLink
import app.rosaryguide.notifications.notificationUserInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.app.Application
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class NotificationRouteIntentTest {
    @Test
    fun extrasParseToAFeastRoute() {
        val intent = Intent().apply {
            putExtra(NotificationPayload.TYPE, NotificationPayload.TYPE_FEAST)
            putExtra(NotificationPayload.FEAST_ID, "all-saints")
            putExtra(NotificationPayload.FEAST_DATE, "2026-11-01")
            putStringArrayListExtra(NotificationPayload.FEAST_IDS, arrayListOf("all-saints"))
        }
        val route = NotificationRoute.from(intent.notificationUserInfo()) as NotificationRoute.Feast
        assertEquals("all-saints", route.id)
        assertEquals(LocalDate.of(2026, 11, 1), route.date)
        val item = route.datedFeast(from = LocalDate.of(2026, 1, 2))
        assertEquals("all-saints", item?.feast?.id)
        assertEquals(LocalDate.of(2026, 11, 1), item?.date)
    }

    @Test
    fun missingFeastIdDoesNothing() {
        val intent = Intent().apply {
            putExtra(NotificationPayload.TYPE, NotificationPayload.TYPE_FEAST)
            putExtra(NotificationPayload.FEAST_DATE, "2026-11-01")
        }
        assertTrue(NotificationDeepLink.looksLikeNotification(intent))
        assertNull(NotificationRoute.from(intent.notificationUserInfo()))
        NotificationDeepLink.handle(intent)
        assertNull(NotificationDeepLink.pending.value)
    }

    @Test
    fun unknownFeastIdClearsWithoutOpening() {
        val intent = Intent().apply {
            putExtra(NotificationPayload.FEAST_ID, "not-a-real-feast")
            putExtra(NotificationPayload.FEAST_DATE, "2026-11-01")
        }
        val route = NotificationRoute.from(intent.notificationUserInfo()) as NotificationRoute.Feast
        assertEquals("not-a-real-feast", route.id)
        assertNull(route.datedFeast(from = LocalDate.of(2026, 11, 1)))
    }

    @Test
    fun ordinaryLaunchIntentIsIgnored() {
        NotificationDeepLink.clear()
        NotificationDeepLink.handle(Intent(Intent.ACTION_MAIN))
        assertNull(NotificationDeepLink.pending.value)
    }
}
