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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.charts.BarItem
import ua.kpi.charts.CanvasBarChart
import ua.kpi.charts.CanvasDonutChart
import ua.kpi.charts.CanvasLineChart
import ua.kpi.charts.ChartPalette
import ua.kpi.charts.ChartPoint
import ua.kpi.charts.ChartSeries
import ua.kpi.charts.RankBarChart
import ua.kpi.charts.formatChartNumber
import ua.kpi.practical_example_19.di.Lab19Graph
import ua.kpi.practical_example_19.viewmodel.ChartPeriod
import ua.kpi.practical_example_19.viewmodel.ChartsViewModel
import ua.kpi.practical_example_19.viewmodel.Distribution
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedChartsApp() {
    val viewModel: ChartsViewModel = viewModel(key = "lab19-advanced", factory = ViewModelBuilderFactory { Lab19Graph.charts() })
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val baseline = state.summary.baselineKwh / 24.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SummaryCards(state.summary) }
        item {
            SectionCard(title = "Період", subtitle = "Торкніться графіка або проведіть пальцем, щоб побачити значення.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChartPeriod.values().forEach { period ->
                        FilterChip(selected = state.period == period, onClick = { viewModel.setPeriod(period) }, label = { Text(period.title) })
                    }
                }
            }
        }
        item {
            if (state.period == ChartPeriod.DAY) {
                SectionCard(title = "Навантаження за добу", subtitle = "Синя лінія: з регулюванням яскравості, зелена: без регулювання") {
                    CanvasLineChart(
                        series = listOf(
                            ChartSeries("З регулюванням", state.hourly.map { ChartPoint(it.hour.toDouble(), it.powerKw) }, ChartPalette.blue, fill = true),
                            ChartSeries("Без регулювання", state.hourly.map { ChartPoint(it.hour.toDouble(), baseline) }, ChartPalette.green)
                        ),
                        modifier = Modifier.fillMaxWidth().height(250.dp),
                        xTicks = listOf(0.0, 4.0, 8.0, 12.0, 16.0, 20.0, 23.0),
                        xFormat = { String.format(java.util.Locale.ROOT, "%02d:00", it.toInt()) },
                        yFormat = { formatChartNumber(it, 0) },
                        unit = "кВт",
                        animationKey = state.period
                    )
                }
            } else {
                SectionCard(title = "Споживання за тиждень, кВт·год") {
                    CanvasBarChart(
                        items = state.weekly.map { BarItem(it.label, it.energyKwh, ChartPalette.green) },
                        modifier = Modifier.fillMaxWidth().height(250.dp),
                        unit = "кВт·год",
                        animationKey = state.period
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
                CanvasDonutChart(slices = slicesFor(state), centerTitle = "станцій")
            }
        }
        item {
            SectionCard(title = "Споживання за районами", subtitle = "кВт·год на добу") {
                RankBarChart(
                    items = state.byDistrict.mapIndexed { index, (district, energy) ->
                        BarItem(district, energy, ChartPalette.series[index % ChartPalette.series.size])
                    },
                    unit = "кВт·год"
                )
            }
        }
        item {
            SectionCard(title = "Телеметрія в реальному часі", subtitle = "Сумарна потужність станцій, що працюють") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.startLive() }, enabled = !state.liveRunning) { Text("Запустити") }
                    OutlinedButton(onClick = { viewModel.stopLive() }, enabled = state.liveRunning) { Text("Зупинити") }
                }
                if (state.live.size < 2) {
                    Text("Запустіть потік, щоб побачити графік.")
                } else {
                    CanvasLineChart(
                        series = listOf(ChartSeries("Потужність", state.live.map { ChartPoint(it.seconds, it.powerKw) }, ChartPalette.orange, fill = true)),
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        xFormat = { formatChartNumber(it, 0) + " с" },
                        yFormat = { formatChartNumber(it, 1) },
                        unit = "кВт",
                        animate = false
                    )
                }
            }
        }
    }
}
