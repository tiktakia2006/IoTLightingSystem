package ua.kpi.practical_example_19.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.charts.ChartPalette
import ua.kpi.charts.MpBarChart
import ua.kpi.charts.MpLineChart
import ua.kpi.charts.MpPieChart
import ua.kpi.practical_example_19.di.Lab19Graph
import ua.kpi.practical_example_19.viewmodel.ChartPeriod
import ua.kpi.practical_example_19.viewmodel.ChartsViewModel
import ua.kpi.practical_example_19.viewmodel.Distribution
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.stationsCount
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediumChartsScreen() {
    val viewModel: ChartsViewModel = viewModel(key = "lab19-medium", factory = ViewModelBuilderFactory { Lab19Graph.charts() })
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SummaryCards(state.summary) }
        item {
            SectionCard(title = "Період") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChartPeriod.values().forEach { period ->
                        FilterChip(selected = state.period == period, onClick = { viewModel.setPeriod(period) }, label = { Text(period.title) })
                    }
                }
            }
        }
        item {
            if (state.period == ChartPeriod.DAY) {
                SectionCard(title = "Потужність за годинами, кВт") {
                    MpLineChart(
                        values = state.hourly.map { it.powerKw.toFloat() },
                        labels = hourLabels(),
                        seriesName = "Потужність, кВт",
                        color = ChartPalette.blue,
                        modifier = Modifier.fillMaxWidth().height(240.dp)
                    )
                }
            } else {
                SectionCard(title = "Споживання за тиждень, кВт·год") {
                    MpBarChart(
                        values = state.weekly.map { it.energyKwh.toFloat() },
                        labels = state.weekly.map { it.label },
                        seriesName = "кВт·год",
                        color = ChartPalette.green,
                        modifier = Modifier.fillMaxWidth().height(240.dp)
                    )
                }
            }
        }
        item {
            SectionCard(title = "Розподіл станцій") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Distribution.values().forEach { option ->
                        FilterChip(selected = state.distribution == option, onClick = { viewModel.setDistribution(option) }, label = { Text(option.title) })
                    }
                }
                MpPieChart(
                    slices = slicesFor(state),
                    centerText = stationsCount(state.statusCounts.values.sum()),
                    modifier = Modifier.fillMaxWidth().height(260.dp)
                )
            }
        }
    }
}
