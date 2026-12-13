package ua.kpi.practical_example_15.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_15.di.Lab15Graph
import ua.kpi.practical_example_15.viewmodel.StationCatalogViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.query.SortKey
import ua.kpi.stations.ui.EmptyState
import ua.kpi.stations.ui.StationCard

@Composable
fun MediumFilterScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: StationCatalogViewModel = viewModel(
        key = "lab15-medium",
        factory = ViewModelBuilderFactory { Lab15Graph.catalog(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query = state.query

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            SearchField(
                value = query.text,
                onValueChange = { viewModel.setText(it) },
                onSearch = { viewModel.commitSearch() },
                onClear = { viewModel.clearText() },
                searching = state.searching
            )
        }
        item { Text("Стан", style = MaterialTheme.typography.labelLarge) }
        item {
            StatusChips(
                selected = query.statuses,
                counts = state.summary.byStatus,
                onToggle = { viewModel.toggleStatus(it) }
            )
        }
        item { Text("Тип", style = MaterialTheme.typography.labelLarge) }
        item { TypeChips(selected = query.types, onToggle = { viewModel.toggleType(it) }) }
        item { Text("Сортування", style = MaterialTheme.typography.labelLarge) }
        item { SortChips(query = query, onSort = { viewModel.setSortKey(it) }) }
        item {
            ResultsSummaryText(shown = state.results.size, total = state.total)
        }
        if (query.sortKey == SortKey.DISTANCE) {
            item {
                Text(
                    "Відстань рахується від Майдану Незалежності.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (query.hasFilters) {
            item {
                OutlinedButton(onClick = { viewModel.reset() }) { Text("Скинути фільтри (${query.activeFilterCount})") }
            }
        }
        if (state.results.isEmpty() && !state.searching) {
            item {
                EmptyState(
                    title = "Нічого не знайдено",
                    message = "За вибраними умовами станцій немає. Послабте фільтри або змініть запит.",
                    actionLabel = "Скинути все",
                    onAction = { viewModel.reset() }
                )
            }
        }
        items(state.results, key = { it.id }) { station ->
            StationCard(
                station = station,
                tokens = state.tokens,
                distanceM = if (query.sortKey == SortKey.DISTANCE) state.distances[station.id] else null
            )
        }
    }
}
