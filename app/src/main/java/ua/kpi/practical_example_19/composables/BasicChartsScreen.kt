package ua.kpi.practical_example_19.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.charts.ChartPalette
import ua.kpi.charts.MpLineChart
import ua.kpi.charts.MpPieChart
import ua.kpi.practical_example_19.di.Lab19Graph
import ua.kpi.practical_example_19.viewmodel.ChartsViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.stationsCount
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicChartsScreen() {
    val viewModel: ChartsViewModel = viewModel(key = "lab19-basic", factory = ViewModelBuilderFactory { Lab19Graph.charts() })
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SummaryCards(state.summary) }
        item {
            SectionCard(title = "Навантаження мережі за добу", subtitle = "Бібліотека MPAndroidChart: можна масштабувати й гортати пальцями") {
                MpLineChart(
                    values = state.hourly.map { it.powerKw.toFloat() },
                    labels = hourLabels(),
                    seriesName = "Потужність, кВт",
                    color = ChartPalette.blue,
                    modifier = Modifier.fillMaxWidth().height(240.dp)
                )
            }
        }
        item {
            SectionCard(title = "Станції за станом") {
                MpPieChart(
                    slices = statusSlices(state),
                    centerText = stationsCount(state.statusCounts.values.sum()),
                    modifier = Modifier.fillMaxWidth().height(260.dp)
                )
            }
        }
    }
}
