package ua.kpi.practical_example_5.composables

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ua.kpi.practical_example_5.data.SampleZones
import ua.kpi.practical_example_5.navigation.MenuItems
import ua.kpi.practical_example_5.navigation.Routes

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab(Routes.MENU, "Головна", Icons.Filled.Home),
    BottomTab(Routes.ZONES, "Зони", Icons.Filled.Dashboard),
    BottomTab(Routes.ENERGY, "Енергія", Icons.Filled.Bolt),
    BottomTab(Routes.ABOUT, "Про систему", Icons.Filled.Info)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedNavApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val selectedRoute = if (route?.startsWith("zone/") == true) Routes.ZONES else route
    val isTopLevel = bottomTabs.any { it.route == route }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(Routes.title(route)) },
                navigationIcon = {
                    if (route != null && !isTopLevel) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад"
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                bottomTabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.MENU,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.MENU) {
                MenuScreen(
                    menuItems = MenuItems.all,
                    onItemClick = { navController.navigate(it.route) }
                )
            }
            composable(Routes.LIGHTING) { LightingScreen() }
            composable(Routes.ZONES) {
                ZonesScreen(
                    zones = SampleZones.all,
                    onZoneClick = { navController.navigate(Routes.zoneDetail(it.id)) }
                )
            }
            composable(
                route = Routes.ZONE_DETAIL,
                arguments = listOf(navArgument(Routes.ZONE_ARG) { type = NavType.IntType })
            ) { entry ->
                val zoneId = entry.arguments?.getInt(Routes.ZONE_ARG) ?: 0
                ZoneDetailScreen(
                    zone = SampleZones.find(zoneId),
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.ENERGY) { EnergyScreen() }
            composable(Routes.HISTORY) {
                TextScreen(
                    lines = listOf(
                        "08:00 - увімкнено режим «День»",
                        "18:30 - увімкнено режим «Вечір»",
                        "23:00 - увімкнено режим «Ніч»"
                    )
                )
            }
            composable(Routes.ABOUT) {
                TextScreen(
                    lines = listOf(
                        "Система освітлення з IoT",
                        "Версія 2.0",
                        "Провальський Тарас, ТВ-31"
                    )
                )
            }
        }
    }
}
