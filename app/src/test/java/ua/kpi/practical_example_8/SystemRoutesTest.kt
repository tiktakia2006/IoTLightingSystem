package ua.kpi.practical_example_8

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.practical_example_8.navigation.SystemRoutes

class SystemRoutesTest {
    @Test
    fun everyScreenHasItsOwnTitle() {
        assertEquals("Головне меню", SystemRoutes.title(SystemRoutes.MENU))
        assertEquals("Панель керування", SystemRoutes.title(SystemRoutes.DASHBOARD))
        assertEquals("Світильники", SystemRoutes.title(SystemRoutes.DEVICES))
        assertEquals("Новий світильник", SystemRoutes.title(SystemRoutes.ADD))
        assertEquals("Енергоспоживання", SystemRoutes.title(SystemRoutes.ENERGY))
        assertEquals("Журнал вимірювань", SystemRoutes.title(SystemRoutes.HISTORY))
        assertEquals("Про систему", SystemRoutes.title(SystemRoutes.ABOUT))
    }

    @Test
    fun unknownRoute_getsDefaultTitle() {
        assertEquals("Система освітлення", SystemRoutes.title(null))
    }
}
