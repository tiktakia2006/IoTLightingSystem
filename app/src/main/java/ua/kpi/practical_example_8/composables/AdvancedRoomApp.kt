package ua.kpi.practical_example_8.composables

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ua.kpi.practical_example_5.composables.MenuScreen
import ua.kpi.practical_example_5.navigation.MenuItem
import ua.kpi.practical_example_6.forms.LampForm
import ua.kpi.practical_example_7.composables.DashboardScreen
import ua.kpi.practical_example_7.composables.MessageEffect
import ua.kpi.practical_example_7.viewmodel.LightingViewModel
import ua.kpi.practical_example_8.navigation.SystemRoutes
import ua.kpi.practical_example_8.viewmodel.RoomLightingViewModelFactory

private val systemMenu = listOf(
    MenuItem("Панель керування", "Режими та яскравість світильників", SystemRoutes.DASHBOARD, Icons.Filled.Dashboard),
    MenuItem("Світильники", "Список, додавання, видалення", SystemRoutes.DEVICES, Icons.Filled.Lightbulb),
    MenuItem("Додати світильник", "Форма з перевіркою даних", SystemRoutes.ADD, Icons.Filled.Add),
    MenuItem("Енергоспоживання", "Споживання, економія, вартість", SystemRoutes.ENERGY, Icons.Filled.Bolt),
    MenuItem("Журнал вимірювань", "Історія у базі Room", SystemRoutes.HISTORY, Icons.Filled.History),
    MenuItem("Про систему", "Автор і версія", SystemRoutes.ABOUT, Icons.Filled.Info)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedRoomApp() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: LightingViewModel = viewModel(factory = RoomLightingViewModelFactory(application))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    MessageEffect(state.message, snackbarHostState) { viewModel.messageShown() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(SystemRoutes.title(route)) },
                navigationIcon = {
                    if (route != null && route != SystemRoutes.MENU) {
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
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = SystemRoutes.MENU,
            modifier = Modifier.padding(padding)
        ) {
            composable(SystemRoutes.MENU) {
                MenuScreen(
                    menuItems = systemMenu,
                    onItemClick = { navController.navigate(it.route) }
                )
            }
            composable(SystemRoutes.DASHBOARD) { DashboardScreen(viewModel) }
            composable(SystemRoutes.DEVICES) {
                DevicesScreen(
                    viewModel = viewModel,
                    onAdd = { navController.navigate(SystemRoutes.ADD) }
                )
            }
            composable(SystemRoutes.ADD) {
                LampForm(onSubmit = { form ->
                    viewModel.addLamp(form.toLamp())
                    navController.popBackStack()
                })
            }
            composable(SystemRoutes.ENERGY) { EnergyScreen(viewModel) }
            composable(SystemRoutes.HISTORY) { HistoryScreen() }
            composable(SystemRoutes.ABOUT) { AboutScreen() }
        }
    }
}
