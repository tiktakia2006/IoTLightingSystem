package ua.kpi.practical_example_5.composables

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ua.kpi.practical_example_5.data.SampleZones
import ua.kpi.practical_example_5.navigation.MenuItems
import ua.kpi.practical_example_5.navigation.Routes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumNavApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(Routes.title(route)) },
                navigationIcon = {
                    if (route != null && route != Routes.MENU) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад"
                            )
                        }
                    }
                }
            )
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
            composable(Routes.ZONES) { ZonesScreen(zones = SampleZones.all) }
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
