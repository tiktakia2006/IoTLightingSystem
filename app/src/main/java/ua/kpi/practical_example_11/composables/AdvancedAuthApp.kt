package ua.kpi.practical_example_11.composables

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_10.composables.CallLogCard
import ua.kpi.practical_example_11.di.Lab11Graph
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.AuthViewModelFactory
import ua.kpi.practical_example_9.composables.LampsManagementScreen
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.LampsViewModelFactory

@Composable
fun AdvancedAuthApp() {
    val application = LocalContext.current.applicationContext as Application
    val authViewModel: AuthViewModel = viewModel(
        key = "lab11-advanced-auth",
        factory = AuthViewModelFactory { Lab11Graph.authViewModel(application) }
    )
    val lampsViewModel: LampsViewModel = viewModel(
        key = "lab11-advanced-lamps",
        factory = LampsViewModelFactory { Lab11Graph.lampsViewModel(application) }
    )
    val records by Lab11Graph.environment(application).client.callLog.records.collectAsStateWithLifecycle()

    AuthGate(authViewModel) { user ->
        LaunchedEffect(user.id) { lampsViewModel.refresh() }
        LampsManagementScreen(
            viewModel = lampsViewModel,
            title = "Освітлення · ${user.displayName}",
            showHubSwitch = false,
            canDelete = user.isAdmin,
            topBarActions = {
                IconButton(onClick = {
                    lampsViewModel.clearLocalData()
                    authViewModel.logout()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Вийти"
                    )
                }
            },
            topContent = {
                item { SessionCard(user = user, viewModel = authViewModel) }
            },
            bottomContent = {
                item { CallLogCard(records = records) }
            }
        )
    }
}
