package ua.kpi.practical_example_20.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_20.viewmodel.MotionState
import ua.kpi.sensors.model.SensorChannel
import ua.kpi.sensors.model.SensorLimits
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.ChannelState
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.GaugeMeter
import ua.kpi.widgets.GaugeZones
import ua.kpi.widgets.LevelBubble

@Composable
fun ChannelGauge(
    channel: SensorChannel,
    state: ChannelState?,
    modifier: Modifier = Modifier,
    limits: SensorLimits? = channel.limits
) {
    val value = state?.latest
    val status = if (value == null) ThresholdStatus.NORMAL else limits?.evaluate(value) ?: ThresholdStatus.NORMAL
    GaugeMeter(
        value = value,
        min = channel.displayMin,
        max = channel.displayMax,
        title = channel.title,
        unit = channel.quantity.unit,
        modifier = modifier,
        decimals = channel.quantity.decimals,
        zones = GaugeZones.build(limits, channel.displayMin, channel.displayMax),
        status = status
    )
}

@Composable
fun TwoColumns(left: @Composable (Modifier) -> Unit, right: @Composable (Modifier) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        left(Modifier.weight(1f))
        right(Modifier.weight(1f))
    }
}

@Composable
fun LevelSection(motion: MotionState, onCalibrate: (() -> Unit)? = null, onReset: (() -> Unit)? = null) {
    SectionCard(
        title = "Рівень",
        subtitle = if (motion.accelerometerAvailable) "Акселерометр: бульбашка тікає до вищої сторони." else "Акселерометра немає, показано симуляцію або нуль."
    ) {
        LevelBubble(
            offsetX = motion.bubble.x,
            offsetY = motion.bubble.y,
            tilt = motion.tilt,
            isLevel = motion.isLevel,
            modifier = Modifier.fillMaxWidth(0.7f)
        )
        if (onCalibrate != null && onReset != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCalibrate, enabled = motion.acceleration != null) {
                    Text("Калібрувати нуль")
                }
                OutlinedButton(onClick = onReset, enabled = motion.calibrated) { Text("Скинути") }
            }
            if (motion.calibrated) Text("Нуль відкалібровано за поточним положенням.", style = MaterialTheme.typography.bodySmall)
        }
        motion.error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
