package ua.kpi.practical_example_26.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.animation.AnimationKind
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.LoadBands
import ua.kpi.animation.formatKpi
import ua.kpi.charts.CanvasLineChart
import ua.kpi.common.Sharing
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_21.composables.AnimatedBar
import ua.kpi.practical_example_26.di.Lab26Graph
import ua.kpi.practical_example_26.viewmodel.ResourceViewModel
import ua.kpi.resources.FrameMeter
import ua.kpi.resources.LoadScenario
import ua.kpi.resources.UiProfile
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.StatusColors

@Composable
fun AdvancedAdaptiveApp() {
    val context = LocalContext.current
    val viewModel: ResourceViewModel = viewModel(
        key = "lab26-advanced",
        factory = ViewModelBuilderFactory { Lab26Graph.resources(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })
    DisposableEffect(Unit) {
        val meter = FrameMeter(windowFrames = 30) { stats -> viewModel.onFrameStats(stats) }
        meter.start()
        onDispose { meter.stop() }
    }

    val profile = state.profile
    val cpu = state.latest?.cpuPercent ?: 0.0
    val settings = AnimationSettings(kind = AnimationKind.EASE_IN_OUT, durationMs = 500, enabled = profile.animations)
    val visible = state.history.takeLast(profile.chartPoints)
    val line = MaterialTheme.colorScheme.primary

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (error != null) {
            item {
                MessageCard(text = error, isError = true)
            }
        }
        item {
            SectionCard(
                title = "Адаптивний інтерфейс",
                subtitle = "Профіль змінюється сам: низький заряд, нестача пам'яті, висока завантаженість або низький FPS зменшують частоту оновлення й вимикають анімації"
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
                if (state.simulation) {
                    ChoiceChips(
                        options = LoadScenario.values().toList(),
                        selected = state.scenario,
                        label = { it.title },
                        onSelect = { viewModel.setScenario(it) },
                        tagPrefix = "res_scenario_"
                    )
                }
            }
        }
        item {
            SectionCard(title = "Поточний профіль: " + profile.title, subtitle = profile.description) {
                StatRow("Інтервал оновлення", (profile.refreshMs / 1000).toString() + " с")
                StatRow("Точок на графіку", profile.chartPoints.toString())
                StatRow("Анімації", if (profile.animations) "Увімкнені" else "Вимкнені")
                ChoiceChips(
                    options = listOf<UiProfile?>(null, UiProfile.FULL, UiProfile.BALANCED, UiProfile.ECONOMY),
                    selected = state.manualProfile,
                    label = { it?.title ?: "Авто" },
                    onSelect = { viewModel.setManualProfile(it) },
                    tagPrefix = "res_profile_"
                )
            }
        }
        item {
            SectionCard(title = "Вплив профілю", subtitle = "Смуга й графік підпорядковуються поточному профілю") {
                AnimatedBar(
                    fraction = (cpu / 100.0).toFloat(),
                    color = StatusColors.of(LoadBands.status(cpu.toInt())),
                    settings = settings
                )
                StatRow("Процесор застосунку", formatKpi(cpu) + "%")
                CanvasLineChart(
                    series = listOf(series("Процесор", line, visible) { it.cpuPercent }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    yMin = 0.0,
                    yMax = 100.0,
                    unit = "%",
                    animate = profile.animations
                )
            }
        }
        item {
            SectionCard(title = "Плавність інтерфейсу", subtitle = "FPS вимірюється через Choreographer у вікні з 30 кадрів") {
                val frames = state.frames
                if (frames == null) {
                    Text("Очікування кадрів", style = MaterialTheme.typography.bodyMedium)
                } else {
                    StatRow("Кадрів за секунду", formatKpi(frames.fps, 0))
                    StatRow("Пропущені кадри", formatKpi(frames.jankPercent, 0) + "%")
                }
            }
        }
        item {
            SectionCard(title = "Експорт", subtitle = "Історія вимірювань у CSV: ${state.history.size} рядків") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { Sharing.shareText(context, "resources.csv", viewModel.csv()) },
                        enabled = state.history.isNotEmpty(),
                        modifier = Modifier.testTag("res_export")
                    ) { Text("Поділитися CSV") }
                }
            }
        }
    }
}
