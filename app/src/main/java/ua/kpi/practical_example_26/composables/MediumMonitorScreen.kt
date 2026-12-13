package ua.kpi.practical_example_26.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.animation.formatKpi
import ua.kpi.charts.CanvasLineChart
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_26.di.Lab26Graph
import ua.kpi.practical_example_26.viewmodel.ResourceViewModel
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun MediumMonitorScreen() {
    val context = LocalContext.current
    val viewModel: ResourceViewModel = viewModel(
        key = "lab26-medium",
        factory = ViewModelBuilderFactory { Lab26Graph.resources(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val chartModifier = Modifier
        .fillMaxWidth()
        .height(170.dp)
    val history = remember(state.history) { state.history }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (error != null) {
            item { MessageCard(text = error, isError = true) }
        }
        item {
            SectionCard(
                title = "Графіки в реальному часі",
                subtitle = "Історія до ${ResourceViewModel.MAX_HISTORY} вимірювань; інтервал залежить від профілю інтерфейсу"
            ) {
                LabeledSwitch(
                    label = "Моніторинг",
                    checked = state.running,
                    onCheckedChange = { if (it) viewModel.start() else viewModel.stop() },
                    tag = "res_running"
                )
                LabeledSwitch(
                    label = "Симуляція навантаження",
                    checked = state.simulation,
                    onCheckedChange = { viewModel.setSimulation(it) },
                    tag = "res_simulation"
                )
            }
        }
        item {
            SectionCard(title = "Процесор застосунку, %") {
                CanvasLineChart(
                    series = listOf(series("Процесор", primary, history) { it.cpuPercent }),
                    modifier = chartModifier,
                    yMin = 0.0,
                    yMax = 100.0,
                    unit = "%",
                    animate = false
                )
                StatRow("Середнє", formatKpi(state.averageCpu) + "%")
                StatRow("Пік", formatKpi(state.peakCpu) + "%")
            }
        }
        item {
            SectionCard(title = "Купа застосунку, МБ") {
                CanvasLineChart(
                    series = listOf(series("Купа", primary, history) { it.heapUsedMb }),
                    modifier = chartModifier,
                    yMin = 0.0,
                    unit = "МБ",
                    animate = false
                )
                StatRow("Пік", formatKpi(state.peakHeapMb) + " МБ")
            }
        }
        item {
            SectionCard(title = "Мережа, кбіт/с") {
                CanvasLineChart(
                    series = listOf(
                        series("Прийом", primary, history) { it.rxKbps },
                        series("Передача", secondary, history) { it.txKbps }
                    ),
                    modifier = chartModifier,
                    yMin = 0.0,
                    unit = "кбіт/с",
                    animate = false
                )
            }
        }
    }
}
