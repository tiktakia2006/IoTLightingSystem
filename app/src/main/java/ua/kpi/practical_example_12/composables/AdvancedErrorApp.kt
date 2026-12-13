package ua.kpi.practical_example_12.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_10.composables.CallLogCard
import ua.kpi.practical_example_11.composables.AuthGate
import ua.kpi.practical_example_11.composables.SessionCard
import ua.kpi.practical_example_11.viewmodel.AuthViewModel
import ua.kpi.practical_example_11.viewmodel.AuthViewModelFactory
import ua.kpi.practical_example_12.di.Lab12Graph
import ua.kpi.practical_example_12.error.ErrorPresenter
import ua.kpi.practical_example_12.error.ScreenState
import ua.kpi.practical_example_12.error.screenStateOf
import ua.kpi.practical_example_9.composables.LampsManagementScreen
import ua.kpi.practical_example_9.composables.OperationLogCard
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.LampsViewModelFactory

@Composable
fun AdvancedErrorApp() {
    val application = LocalContext.current.applicationContext as Application
    val env = Lab12Graph.environment(application)
    val authViewModel: AuthViewModel = viewModel(
        key = "lab12-advanced-auth",
        factory = AuthViewModelFactory { Lab12Graph.authViewModel(application) }
    )
    val lampsViewModel: LampsViewModel = viewModel(
        key = "lab12-advanced-lamps",
        factory = LampsViewModelFactory { Lab12Graph.lampsViewModel(application) }
    )
    val lamps by lampsViewModel.lamps.collectAsStateWithLifecycle()
    val sync by lampsViewModel.syncState.collectAsStateWithLifecycle()
    val online by env.connectivity.isOnline.collectAsStateWithLifecycle()
    val retryStatus by env.tracker.status.collectAsStateWithLifecycle()
    val records by env.base.client.callLog.records.collectAsStateWithLifecycle()
    val logEntries by env.base.log.entries.collectAsStateWithLifecycle()
    val screenState = screenStateOf(lamps, sync)

    AuthGate(authViewModel) { user ->
        LaunchedEffect(user.id) { lampsViewModel.refresh() }
        RefreshOnReconnect(online = env.connectivity.isOnline, onReconnect = { lampsViewModel.refresh() })
        LampsManagementScreen(
            viewModel = lampsViewModel,
            title = "Повна система",
            showHubSwitch = false,
            showSyncCard = false,
            canDelete = user.isAdmin,
            retryEnabled = true,
            eventText = { event ->
                val error = event.error
                if (error != null) ErrorPresenter.snackbarText(error, event.operation) else event.defaultText()
            },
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
                if (!online || sync.lastError != null) {
                    item {
                        ConnectionBanner(
                            online = online,
                            sync = sync,
                            onRetry = { lampsViewModel.refresh() }
                        )
                    }
                }
                if (retryStatus != null) {
                    item { RetryStatusBanner(status = retryStatus) }
                }
                if (screenState !is ScreenState.Content) {
                    item {
                        when (val current = screenState) {
                            ScreenState.Loading -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text("Завантаження світильників…")
                            }
                            ScreenState.Empty -> Card(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Світильників поки немає. Додайте перший.",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            is ScreenState.Failed -> ErrorPanel(
                                info = ErrorPresenter.present(current.error),
                                onRetry = { lampsViewModel.refresh() }
                            )
                            is ScreenState.Content -> Unit
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { lampsViewModel.refresh() },
                        enabled = !sync.isSyncing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (sync.isSyncing) "Оновлення…" else "Оновити з сервера")
                    }
                }
                item { SessionCard(user = user, viewModel = authViewModel) }
            },
            bottomContent = {
                item { NetworkSimulatorCard(server = env.base.server) }
                item { CallLogCard(records = records) }
                item { OperationLogCard(entries = logEntries, title = "Журнал операцій") }
            }
        )
    }
}
