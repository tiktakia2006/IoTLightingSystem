package ua.kpi.practical_example_15.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import ua.kpi.stations.ui.EmptyState
import ua.kpi.stations.ui.StationCard

@Composable
fun BasicSearchScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: StationCatalogViewModel = viewModel(
        key = "lab15-basic",
        factory = ViewModelBuilderFactory { Lab15Graph.catalog(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            SearchField(
                value = state.query.text,
                onValueChange = { viewModel.setText(it) },
                onSearch = { viewModel.commitSearch() },
                onClear = { viewModel.clearText() },
                searching = state.searching
            )
        }
        item { ResultsSummaryText(shown = state.results.size, total = state.total) }
        if (state.results.isEmpty() && !state.searching) {
            item {
                EmptyState(
                    title = "Нічого не знайдено",
                    message = "Спробуйте інший запит: частину назви, район або код станції.",
                    actionLabel = "Скинути пошук",
                    onAction = { viewModel.clearText() }
                )
            }
        }
        items(state.results, key = { it.id }) { station ->
            StationCard(station = station, tokens = state.tokens)
        }
    }
}
