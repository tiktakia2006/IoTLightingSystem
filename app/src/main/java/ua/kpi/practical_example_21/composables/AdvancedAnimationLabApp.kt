package ua.kpi.practical_example_21.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ua.kpi.animation.AnimationKind
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.EasingCurve
import ua.kpi.animation.LoadBands
import ua.kpi.animation.formatKpi
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_21.di.Lab21Graph
import ua.kpi.practical_example_21.viewmodel.LiveLabViewModel
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.StatusColors

private suspend fun runCurve(
    progress: Animatable<Float, AnimationVector1D>,
    settings: AnimationSettings,
    recorded: SnapshotStateList<Offset>
): Long {
    recorded.clear()
    progress.snapTo(0f)
    val started = System.nanoTime()
    recorded.add(Offset(0f, 0f))
    progress.animateTo(targetValue = 1f, animationSpec = settings.spec<Float>()) {
        recorded.add(Offset((System.nanoTime() - started) / 1_000_000f, value))
    }
    return (System.nanoTime() - started) / 1_000_000L
}

@Composable
fun AdvancedAnimationLabApp() {
    val viewModel: LiveLabViewModel = viewModel(
        key = "lab21-advanced",
        factory = ViewModelBuilderFactory { Lab21Graph.liveLab() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })

    val settings = state.settings
    val progress = remember { Animatable(0f) }
    val recorded = remember { mutableStateListOf<Offset>() }
    var lastRunMs by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()
    val loadPercent = if (state.ratedKw > 0.0) (state.totalKw / state.ratedKw * 100.0).roundToInt() else 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Лабораторія кривих",
                subtitle = "Оберіть тип анімації й запустіть: крива будується з реальних значень Animatable"
            ) {
                ChoiceChips(
                    options = AnimationKind.values().toList(),
                    selected = settings.kind,
                    label = { it.title },
                    onSelect = { viewModel.setKind(it) },
                    tagPrefix = "lab_kind_"
                )
                Text("Тривалість: ${settings.durationMs} мс", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.durationMs.toFloat(),
                    onValueChange = { viewModel.setDuration(it.roundToInt()) },
                    valueRange = LiveLabViewModel.MIN_DURATION_MS.toFloat()..LiveLabViewModel.MAX_DURATION_MS.toFloat()
                )
                Text("Швидкість: ${formatKpi(settings.speed.toDouble(), 2)}x", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.speed,
                    onValueChange = { viewModel.setSpeed(it) },
                    valueRange = AnimationSettings.MIN_SPEED..AnimationSettings.MAX_SPEED
                )
                LabeledSwitch(
                    label = "Анімації ввімкнено",
                    checked = settings.enabled,
                    onCheckedChange = { viewModel.setEnabled(it) }
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val travel = maxWidth - 28.dp
                    Box(
                        modifier = Modifier
                            .offset(x = 4.dp + travel * progress.value.coerceIn(0f, 1f), y = 4.dp)
                            .size(28.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
                Button(
                    onClick = {
                        scope.launch { lastRunMs = runCurve(progress, settings, recorded) }
                    },
                    modifier = Modifier.testTag("lab_run")
                ) {
                    Text("Запустити")
                }
                CurvePlot(
                    recorded = recorded.toList(),
                    ideal = settings.kind.easing?.let { EasingCurve.curve(it, 40) }
                )
                Text(
                    text = if (lastRunMs > 0L) "Фактичний час: $lastRunMs мс" else "Натисніть «Запустити», щоб побачити криву",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            SectionCard(
                title = "Живий дашборд",
                subtitle = "Числа, смуги й рейтинг оновлюються з телеметрії станцій та підпорядковуються налаштуванням лабораторії"
            ) {
                LabeledSwitch(
                    label = "Отримувати дані",
                    checked = state.running,
                    onCheckedChange = { if (it) viewModel.start() else viewModel.stop() },
                    tag = "lab_live_switch"
                )
                AnimatedContent(
                    targetState = formatKpi(state.totalKw),
                    transitionSpec = {
                        (slideInVertically { height -> height / 2 } + fadeIn()) togetherWith
                            (slideOutVertically { height -> -height / 2 } + fadeOut())
                    },
                    label = "totalPower"
                ) { shown ->
                    Text("$shown кВт", style = MaterialTheme.typography.headlineMedium)
                }
                AnimatedBar(
                    fraction = loadPercent / 100f,
                    color = StatusColors.of(LoadBands.status(loadPercent)),
                    settings = settings
                )
                StatRow("Завантаження мережі", "$loadPercent%")
                StatRow("Номінальна потужність", "${formatKpi(state.ratedKw)} кВт")
                Sparkline(values = state.history)
            }
        }
        item {
            SectionCard(
                title = "Рейтинг станцій за потужністю",
                subtitle = "Гонка стовпців: позиції змінюються плавно, коли станції обганяють одна одну"
            ) {
                if (state.race.isEmpty()) {
                    Text("Увімкніть отримання даних, щоб побачити рейтинг", style = MaterialTheme.typography.bodyMedium)
                }
                BarRaceChart(rows = state.race, settings = settings)
            }
        }
    }
}
