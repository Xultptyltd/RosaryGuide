package app.rosaryguide.core.data.notify

import app.rosaryguide.core.data.catalog.FeastCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Mirrors iOS `NotificationRouteTests` from b93d21b. */
class NotificationRouteTest {
    private fun date(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    @Test
    fun feastUserInfoPutsPrimaryIdAndDate() {
        val allSaints = FeastCatalog.feast(id = "all-saints")!!
        val day = date(2026, 11, 1)
        val info = NotificationPayload.feastUserInfo(listOf(allSaints), day)

        assertEquals(NotificationPayload.TYPE_FEAST, info.type)
        assertEquals("all-saints", info.feastId)
        assertEquals("2026-11-01", info.feastDate)
        assertEquals(listOf("all-saints"), info.feastIds)

        val route = NotificationRoute.from(
            mapOf(
                NotificationPayload.TYPE to info.type,
                NotificationPayload.FEAST_ID to info.feastId,
                NotificationPayload.FEAST_DATE to info.feastDate,
                NotificationPayload.FEAST_IDS to info.feastIds,
            ),
        )
        val feast = route as NotificationRoute.Feast
        assertEquals("all-saints", feast.id)
        assertEquals(day, feast.date)
    }

    @Test
    fun feastUserInfoPrefersHighestRankWhenSeveralShareADay() {
        val rosary = FeastCatalog.feast(id = "rosary")!!
        val peterPaul = FeastCatalog.feast(id = "peter-paul")!!
        val info = NotificationPayload.feastUserInfo(listOf(rosary, peterPaul), date(2026, 6, 29))
        assertEquals("peter-paul", info.feastId)
        assertEquals(listOf("peter-paul", "rosary"), info.feastIds)
    }

    @Test
    fun routeIsNilWhenFeastIdIsMissing() {
        val info = mapOf(
            NotificationPayload.TYPE to NotificationPayload.TYPE_FEAST,
            NotificationPayload.FEAST_DATE to "2026-11-01",
        )
        assertNull(NotificationRoute.from(info))
        assertNull(NotificationRoute.from(emptyMap()))
        assertNull(NotificationRoute.from(mapOf(NotificationPayload.FEAST_ID to "  ")))
    }

    @Test
    fun routeResolvesDatedFeastFromPayloadDate() {
        val christmas = FeastCatalog.feast(id = "christmas")!!
        val day = date(2026, 12, 25)
        val info = NotificationPayload.feastUserInfo(listOf(christmas), day)
        val route = NotificationRoute.from(
            mapOf(
                NotificationPayload.FEAST_ID to info.feastId,
                NotificationPayload.FEAST_DATE to info.feastDate,
            ),
        )
        val item = route?.datedFeast(from = date(2026, 1, 2))
        assertEquals("christmas", item?.feast?.id)
        assertEquals(day, item?.date)
    }

    @Test
    fun routeWithoutDateUsesNextUpcomingOccurrence() {
        val from = date(2026, 6, 1)
        val route = NotificationRoute.from(mapOf(NotificationPayload.FEAST_ID to "assumption"))
        val item = route?.datedFeast(from = from)
        assertEquals("assumption", item?.feast?.id)
        assertEquals(8, item?.date?.monthValue)
        assertEquals(15, item?.date?.dayOfMonth)
        assertTrue(item!!.date >= from)
    }
}
