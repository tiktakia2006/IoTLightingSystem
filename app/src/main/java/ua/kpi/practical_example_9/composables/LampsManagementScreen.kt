package ua.kpi.practical_example_9.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.kpi.practical_example_6.forms.LampForm
import ua.kpi.practical_example_7.composables.LampCard
import ua.kpi.practical_example_7.composables.ModeRow
import ua.kpi.practical_example_8.composables.toLamp
import ua.kpi.practical_example_9.viewmodel.LampsViewModel
import ua.kpi.practical_example_9.viewmodel.UiEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LampsManagementScreen(
    viewModel: LampsViewModel,
    title: String,
    modifier: Modifier = Modifier,
    showHubSwitch: Boolean = true,
    showSyncCard: Boolean = true,
    canDelete: Boolean = true,
    retryEnabled: Boolean = false,
    eventText: (UiEvent) -> String = { it.defaultText() },
    topBarActions: @Composable RowScope.() -> Unit = {},
    topContent: LazyListScope.() -> Unit = {},
    bottomContent: LazyListScope.() -> Unit = {}
) {
    val lamps by viewModel.lamps.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val hubAvailable by viewModel.hubAvailable.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showForm by rememberSaveable { mutableStateOf(false) }

    EventSnackbarEffect(
        event = event,
        host = snackbarHostState,
        onShown = { viewModel.eventShown(it) },
        onRetry = if (retryEnabled) ({ viewModel.retryLast() }) else null,
        textOf = eventText
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (showForm) "Новий світильник" else title) },
                navigationIcon = {
                    if (showForm) {
                        IconButton(onClick = { showForm = false }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад"
                            )
                        }
                    }
                },
                actions = { if (!showForm) topBarActions() }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (showForm) {
            Column(modifier = Modifier.padding(padding)) {
                LampForm(onSubmit = { form ->
                    viewModel.add(form.toLamp())
                    showForm = false
                })
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                topContent()
                if (showSyncCard) {
                    item {
                        SyncStatusCard(sync = sync, busy = busy, onRefresh = { viewModel.refresh() })
                    }
                }
                if (showHubSwitch) {
                    item {
                        HubSwitchRow(available = hubAvailable, onChange = { viewModel.setHubAvailable(it) })
                    }
                }
                item { ModeRow(onMode = { viewModel.applyMode(it) }) }
                item {
                    OutlinedButton(
                        onClick = { showForm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Додати світильник")
                    }
                }
                items(lamps, key = { it.id }) { lamp ->
                    LampCard(
                        lamp = lamp,
                        onToggle = { viewModel.toggle(lamp) },
                        onBrightness = { viewModel.setBrightness(lamp, it) },
                        onDelete = if (canDelete) ({ viewModel.delete(lamp) }) else null
                    )
                }
                bottomContent()
            }
        }
    }
}
