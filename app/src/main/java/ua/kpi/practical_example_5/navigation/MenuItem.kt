package ua.kpi.practical_example_5.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.ui.graphics.vector.ImageVector

data class MenuItem(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector
)

object MenuItems {
    val all: List<MenuItem> = listOf(
        MenuItem("Освітлення", "Лампа та режими роботи", Routes.LIGHTING, Icons.Filled.Lightbulb),
        MenuItem("Зони", "Кімнати та світильники", Routes.ZONES, Icons.Filled.Dashboard),
        MenuItem("Енергоспоживання", "Потужність і вартість", Routes.ENERGY, Icons.Filled.Bolt),
        MenuItem("Журнал", "Останні події системи", Routes.HISTORY, Icons.Filled.History),
        MenuItem("Про систему", "Версія та автор", Routes.ABOUT, Icons.Filled.Info)
    )
}
