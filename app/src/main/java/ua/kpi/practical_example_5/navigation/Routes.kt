package ua.kpi.practical_example_5.navigation

object Routes {
    const val MENU = "menu"
    const val LIGHTING = "lighting"
    const val ZONES = "zones"
    const val ENERGY = "energy"
    const val HISTORY = "history"
    const val ABOUT = "about"
    const val ZONE_ARG = "zoneId"
    const val ZONE_DETAIL = "zone/{$ZONE_ARG}"

    fun zoneDetail(zoneId: Int): String = "zone/$zoneId"

    fun title(route: String?): String = when {
        route == MENU -> "Головне меню"
        route == LIGHTING -> "Освітлення"
        route == ZONES -> "Зони"
        route == ENERGY -> "Енергоспоживання"
        route == HISTORY -> "Журнал подій"
        route == ABOUT -> "Про систему"
        route?.startsWith("zone/") == true -> "Зона"
        else -> "Система освітлення"
    }
}
