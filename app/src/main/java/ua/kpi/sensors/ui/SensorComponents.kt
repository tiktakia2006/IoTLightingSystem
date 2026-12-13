package ua.kpi.sensors.ui

import ua.kpi.common.SeriesDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ua.kpi.notifications.model.AlertSpecs
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.sensors.MonitorEvent
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.ChannelState
import ua.kpi.sensors.source.DeviceSensorSummary
import ua.kpi.widgets.StatusColors

fun formatSensorValue(value: Double?, channel: SensorChannel): String =
    if (value == null) "-" else channel.format(value)

@Composable
fun SensorLifecycleEffect(onForeground: () -> Unit, onBackground: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val foreground by rememberUpdatedState(onForeground)
    val background by rememberUpdatedState(onBackground)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground()
                Lifecycle.Event.ON_STOP -> background()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            background()
        }
    }
}

@Composable
fun StatusDot(status: ThresholdStatus, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(12.dp)
            .background(StatusColors.of(status), CircleShape)
            .semantics { contentDescription = "Стан: " + status.title }
    )
}

@Composable
fun SensorSparkline(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .semantics { contentDescription = SeriesDescription.of(values) }
    ) {
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
        if (values.size < 2) return@Canvas
        val low = values.min()
        val high = values.max()
        val range = if (high - low > 1e-9) high - low else 1.0
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - ((value - low) / range).toFloat() * (size.height - 4.dp.toPx()) - 2.dp.toPx()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun ChannelRow(state: ChannelState, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatusDot(state.status)
        Column(modifier = Modifier.weight(1f)) {
            Text(state.channel.title, style = MaterialTheme.typography.bodyMedium)
            Text(state.channel.origin.title, style = MaterialTheme.typography.labelSmall)
        }
        if (state.hasData) {
            Text(
                formatSensorValue(state.latest, state.channel),
                style = MaterialTheme.typography.titleMedium,
                color = StatusColors.of(state.status)
            )
        } else {
            Text("немає даних", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ChannelCard(state: ChannelState, modifier: Modifier = Modifier) {
    val channel = state.channel
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusDot(state.status)
                Text(channel.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${state.status.title} ${state.trend.symbol}", style = MaterialTheme.typography.labelMedium)
            }
            if (!state.hasData) {
                Text("Чекаємо на перші вимірювання…", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(
                    formatSensorValue(state.latest, channel),
                    style = MaterialTheme.typography.headlineSmall,
                    color = StatusColors.of(state.status)
                )
                Text(
                    "мін ${formatSensorValue(state.min, channel)} · середнє ${formatSensorValue(state.average, channel)} · макс ${formatSensorValue(state.max, channel)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Тренд: ${state.trend.title} · вимірювань: ${state.count}",
                    style = MaterialTheme.typography.labelSmall
                )
                SensorSparkline(
                    values = state.history.map { it.value }.takeLast(SPARK_POINTS),
                    color = StatusColors.of(state.status)
                )
                Text(AlertSpecs.describeLimits(channel), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntervalChips(selected: Long, options: List<Long>, onSelect: (Long) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Інтервал:", style = MaterialTheme.typography.bodyMedium)
        options.forEach { option ->
            FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text("$option мс") })
        }
    }
}

@Composable
fun MonitorEventLog(events: List<MonitorEvent>, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Журнал подій", style = MaterialTheme.typography.titleSmall)
            if (events.isEmpty()) {
                Text("Подій ще немає. Тут з'являться перевищення порогів і зміни режиму станції.", style = MaterialTheme.typography.bodySmall)
            } else {
                events.take(MAX_EVENTS).forEach { event ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        StatusDot(event.level, Modifier.padding(top = 4.dp))
                        Text("${formatClock(event.timestamp)} · ${event.text}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedButton(onClick = onClear) { Text("Очистити журнал") }
            }
        }
    }
}

@Composable
fun DeviceSensorsCard(summary: DeviceSensorSummary, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Датчики пристрою", style = MaterialTheme.typography.titleSmall)
            Text("Усього датчиків: ${summary.total}", style = MaterialTheme.typography.bodyMedium)
            Text(
                if (summary.available.isEmpty()) "Потрібних датчиків не знайдено" else summary.available.joinToString(", "),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Заряд, температура, напруга і струм акумулятора доступні завжди, а решта залежить від моделі.",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

private const val SPARK_POINTS = 60
private const val MAX_EVENTS = 8
