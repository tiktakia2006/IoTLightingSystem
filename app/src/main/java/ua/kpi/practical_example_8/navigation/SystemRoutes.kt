package ua.kpi.practical_example_8.navigation

object SystemRoutes {
    const val MENU = "menu"
    const val DASHBOARD = "dashboard"
    const val DEVICES = "devices"
    const val ADD = "add"
    const val ENERGY = "energy"
    const val HISTORY = "history"
    const val ABOUT = "about"

    fun title(route: String?): String = when (route) {
        MENU -> "Головне меню"
        DASHBOARD -> "Панель керування"
        DEVICES -> "Світильники"
        ADD -> "Новий світильник"
        ENERGY -> "Енергоспоживання"
        HISTORY -> "Журнал вимірювань"
        ABOUT -> "Про систему"
        else -> "Система освітлення"
    }
}
