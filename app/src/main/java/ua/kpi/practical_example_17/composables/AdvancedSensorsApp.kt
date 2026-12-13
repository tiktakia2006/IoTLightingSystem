package ua.kpi.practical_example_17.composables

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.charts.CanvasLineChart
import ua.kpi.charts.ChartLimit
import ua.kpi.charts.ChartPoint
import ua.kpi.charts.ChartSeries
import ua.kpi.charts.formatChartNumber
import ua.kpi.practical_example_17.di.Lab17Graph
import ua.kpi.practical_example_17.viewmodel.SensorMonitorViewModel
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.SensorOrigin
import ua.kpi.sensors.processing.ChannelState
import ua.kpi.sensors.ui.ChannelCard
import ua.kpi.sensors.ui.IntervalChips
import ua.kpi.sensors.ui.MonitorEventLog
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.LuxMeter
import ua.kpi.widgets.StatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSensorsApp() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: SensorMonitorViewModel = viewModel(
        key = "lab17-advanced",
        factory = ViewModelBuilderFactory { Lab17Graph.monitor(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stations by viewModel.stations.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })

    val choices = remember(stations) { viewModel.stationChoices }
    val allStates = state.board.states.values.toList()
    val phone = allStates.filter { it.channel.origin == SensorOrigin.PHONE }
    val stationStates = allStates.filter { it.channel.origin == SensorOrigin.STATION }
    var chartedId by rememberSaveable { mutableStateOf<String?>(null) }
    val charted = allStates.firstOrNull { it.channel.id == chartedId && it.hasData }
        ?: allStates.firstOrNull { it.hasData }
    val lux = state.board.value(SensorChannels.PHONE_LIGHT.id)
    val selectedStation = stations.firstOrNull { it.id == state.stationId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonitorControls(
                state = state,
                onStart = { viewModel.start() },
                onStop = { viewModel.stop() },
                onSimulation = { viewModel.setSimulation(it) },
                title = "Кіберфізичний моніторинг"
            )
        }
        item {
            SectionCard(title = "Параметри опитування") {
                IntervalChips(state.intervalMs, INTERVALS, onSelect = { viewModel.setInterval(it) })
            }
        }
        item {
            SectionCard(
                title = "Станція для керування",
                subtitle = "Показники станції беруться з телеметрії: струм обчислюється як потужність, поділена на напругу."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.stationId == null,
                        onClick = { viewModel.selectStation(null) },
                        label = { Text("Без станції") }
                    )
                    choices.forEach { station ->
                        FilterChip(
                            selected = state.stationId == station.id,
                            onClick = { viewModel.selectStation(station.id) },
                            label = { Text(station.code) }
                        )
                    }
                }
                if (selectedStation != null) {
                    Text(
                        "${selectedStation.name} · ${selectedStation.status.title} · режим «${selectedStation.mode.title}», навантаження ${selectedStation.loadPercent}%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Автоматично змінювати режим за датчиком світла", modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.autoControl,
                        onCheckedChange = { viewModel.setAutoControl(it) },
                        enabled = state.stationId != null
                    )
                }
                LuxMeter(lux = lux, advisedMode = state.advisedMode)
            }
        }
        if (charted != null) {
            item {
                SectionCard(title = "Графік показника", subtitle = charted.channel.title) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allStates.filter { it.hasData }.forEach { channelState ->
                            FilterChip(
                                selected = channelState.channel.id == charted.channel.id,
                                onClick = { chartedId = channelState.channel.id },
                                label = { Text(shortTitle(channelState)) }
                            )
                        }
                    }
                    ChannelChart(charted)
                }
            }
        }
        items(stationStates, key = { it.channel.id }) { ChannelCard(it) }
        items(phone, key = { it.channel.id }) { ChannelCard(it) }
        item { MonitorEventLog(events = state.events, onClear = { viewModel.clearEvents() }) }
    }
}

@Composable
private fun ChannelChart(state: ChannelState) {
    val channel = state.channel
    val first = state.history.firstOrNull()?.timestamp ?: 0L
    val points = state.history.map { ChartPoint((it.timestamp - first) / 1000.0, it.value) }
    val limits = listOfNotNull(
        channel.limits?.criticalHigh?.let { ChartLimit(it, "небезпека", StatusColors.critical) },
        channel.limits?.warningHigh?.let { ChartLimit(it, "увага", StatusColors.warning) },
        channel.limits?.warningLow?.let { ChartLimit(it, "увага", StatusColors.warning) },
        channel.limits?.criticalLow?.let { ChartLimit(it, "небезпека", StatusColors.critical) }
    ).filter { it.value in channel.displayMin..channel.displayMax }
    CanvasLineChart(
        series = listOf(ChartSeries(channel.title, points, Color(0xFF3F6FD8), fill = true)),
        modifier = Modifier.fillMaxWidth().height(220.dp),
        xFormat = { formatChartNumber(it, 0) + " с" },
        yFormat = { formatChartNumber(it, channel.quantity.decimals) },
        limits = limits,
        unit = channel.quantity.unit,
        animate = false
    )
}

private fun shortTitle(state: ChannelState): String =
    state.channel.title.substringAfter(": ").ifEmpty { state.channel.title }.take(22)

private val INTERVALS = listOf(250L, 500L, 1_000L, 2_000L)
