package ua.kpi.practical_example_9.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_7.composables.LampCard
import ua.kpi.practical_example_9.di.Lab9Graph
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.LampsViewModelFactory

@Composable
fun MediumRepositoryScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: LampsViewModel = viewModel(
        key = "lab9-medium",
        factory = LampsViewModelFactory { Lab9Graph.roomViewModel(application) }
    )
    val lamps by viewModel.lamps.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val hubAvailable by viewModel.hubAvailable.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    EventSnackbarEffect(
        event = event,
        host = snackbarHostState,
        onShown = { viewModel.eventShown(it) }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SyncStatusCard(sync = sync, busy = busy, onRefresh = { viewModel.refresh() })
            }
            item {
                HubSwitchRow(available = hubAvailable, onChange = { viewModel.setHubAvailable(it) })
            }
            item {
                Button(onClick = { viewModel.add(sampleLamp(lamps.size)) }) {
                    Text("Додати світильник")
                }
            }
            items(lamps, key = { it.id }) { lamp ->
                LampCard(
                    lamp = lamp,
                    onToggle = { viewModel.toggle(lamp) },
                    onBrightness = { viewModel.setBrightness(lamp, it) },
                    onDelete = { viewModel.delete(lamp) }
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
