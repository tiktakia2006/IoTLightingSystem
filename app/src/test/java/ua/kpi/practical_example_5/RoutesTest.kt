package ua.kpi.practical_example_5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ua.kpi.practical_example_5.data.SampleZones
import ua.kpi.practical_example_5.navigation.Routes

class RoutesTest {
    @Test
    fun titles_matchMenuItems() {
        assertEquals("Головне меню", Routes.title(Routes.MENU))
        assertEquals("Освітлення", Routes.title(Routes.LIGHTING))
        assertEquals("Зони", Routes.title(Routes.ZONES))
        assertEquals("Енергоспоживання", Routes.title(Routes.ENERGY))
        assertEquals("Журнал подій", Routes.title(Routes.HISTORY))
        assertEquals("Про систему", Routes.title(Routes.ABOUT))
    }

    @Test
    fun zoneDetailRoute_carriesTheZoneId() {
        assertEquals("zone/3", Routes.zoneDetail(3))
        assertEquals("zone/{zoneId}", Routes.ZONE_DETAIL)
        assertEquals("Зона", Routes.title(Routes.zoneDetail(3)))
    }

    @Test
    fun unknownRoute_getsDefaultTitle() {
        assertEquals("Система освітлення", Routes.title(null))
        assertEquals("Система освітлення", Routes.title("something-else"))
    }

    @Test
    fun zones_canBeFoundById() {
        assertEquals("Кухня", SampleZones.find(2)?.name)
        assertNull(SampleZones.find(99))
        assertNotNull(SampleZones.find(5))
    }

    @Test
    fun zones_haveUniqueIdsAndKnownTotalPower() {
        assertEquals(5, SampleZones.all.map { it.id }.toSet().size)
        assertEquals(176, SampleZones.totalPowerW())
    }
}
