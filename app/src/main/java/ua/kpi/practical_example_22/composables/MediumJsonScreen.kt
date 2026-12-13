package ua.kpi.practical_example_22.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.common.AppInfo
import ua.kpi.practical_example_22.di.Lab22Graph
import ua.kpi.practical_example_22.viewmodel.DataExchangeViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun MediumJsonScreen() {
    val context = LocalContext.current
    val viewModel: DataExchangeViewModel = viewModel(
        key = "lab22-medium",
        factory = ViewModelBuilderFactory { Lab22Graph.exchange(AppInfo.versionName(context)) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Імпорт і експорт CSV та JSON",
                subtitle = "Вміст можна змінити вручну: перевірка покаже рядок із помилкою, імпорт додасть лише коректні станції й пропустить дублікати"
            ) {
                ExchangeEditor(state = state, viewModel = viewModel)
            }
        }
    }
}
