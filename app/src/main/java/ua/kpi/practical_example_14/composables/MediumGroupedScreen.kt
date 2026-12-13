package ua.kpi.practical_example_14.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import ua.kpi.practical_example_14.di.Lab14Graph
import ua.kpi.practical_example_14.viewmodel.StationListViewModel
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.ui.StationCard
import ua.kpi.stations.ui.StationSummaryCard

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediumGroupedScreen() {
    val viewModel: StationListViewModel = viewModel(
        key = "lab14-medium",
        factory = ViewModelBuilderFactory { Lab14Graph.stationList() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val showUp by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

    ListEventEffect(event = state.event, host = snackbarHost, onShown = { viewModel.eventShown(it) })

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        floatingActionButton = {
            AnimatedVisibility(visible = showUp) {
                SmallFloatingActionButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                    Icon(imageVector = Icons.Filled.KeyboardArrowUp, contentDescription = "Нагору")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                StationSummaryCard(
                    summary = state.summary,
                    modifier = Modifier.padding(16.dp),
                    title = "Станції за районами"
                )
            }
            state.grouped.forEach { (district, stations) ->
                stickyHeader(key = "header-$district") {
                    DistrictHeader(district = district, stations = stations)
                }
                items(stations, key = { it.id }) { station ->
                    val expanded = station.id in state.expandedIds
                    StationCard(
                        station = station,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .animateItemPlacement(),
                        selected = state.selectedId == station.id,
                        onClick = {
                            viewModel.select(station.id)
                            viewModel.toggleExpanded(station.id)
                        },
                        actions = {
                            if (expanded) {
                                Text("${station.address} · останній сигнал ${station.lastSeenMinutesAgo} хв тому")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LightingMode.values().forEach { mode ->
                                        FilledTonalButton(
                                            onClick = { viewModel.setMode(station, mode) },
                                            enabled = station.mode != mode && station.status == StationStatus.ONLINE
                                        ) { Text(mode.title, maxLines = 1) }
                                    }
                                }
                                OutlinedButton(onClick = { viewModel.toggleMaintenance(station) }) {
                                    Text(
                                        if (station.status == StationStatus.MAINTENANCE) {
                                            "Завершити обслуговування"
                                        } else {
                                            "Перевести на обслуговування"
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
