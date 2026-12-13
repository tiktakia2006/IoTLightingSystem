package ua.kpi.practical_example_26.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ua.kpi.animation.formatKpi
import ua.kpi.charts.ChartPoint
import ua.kpi.charts.ChartSeries
import ua.kpi.common.ui.StatRow
import ua.kpi.resources.ResourceLimits
import ua.kpi.resources.ResourceSnapshot
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.widgets.BatteryView
import ua.kpi.widgets.GaugeMeter
import ua.kpi.widgets.GaugeZones

@Composable
fun ResourceGauges(snapshot: ResourceSnapshot?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GaugeMeter(
            value = snapshot?.cpuPercent,
            min = 0.0,
            max = 100.0,
            title = "Процесор застосунку",
            unit = "%",
            modifier = Modifier
                .weight(1f)
                .height(150.dp),
            decimals = 0,
            zones = GaugeZones.build(ResourceLimits.cpu, 0.0, 100.0),
            status = snapshot?.let { ResourceLimits.cpu.evaluate(it.cpuPercent) } ?: ThresholdStatus.NORMAL
        )
        GaugeMeter(
            value = snapshot?.heapPercent,
            min = 0.0,
            max = 100.0,
            title = "Купа застосунку",
            unit = "%",
            modifier = Modifier
                .weight(1f)
                .height(150.dp),
            decimals = 0,
            zones = GaugeZones.build(ResourceLimits.heap, 0.0, 100.0),
            status = snapshot?.let { ResourceLimits.heap.evaluate(it.heapPercent) } ?: ThresholdStatus.NORMAL
        )
    }
}

@Composable
fun ResourceDetails(snapshot: ResourceSnapshot?, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (snapshot == null) {
            Text("Очікування першого вимірювання", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        StatRow("Купа", formatKpi(snapshot.heapUsedMb) + " з " + formatKpi(snapshot.heapMaxMb, 0) + " МБ")
        StatRow("Оперативна пам'ять системи", formatKpi(snapshot.systemMemoryPercent, 0) + "%")
        StatRow("Мало пам'яті", if (snapshot.lowMemory) "Так" else "Ні")
        StatRow("Мережа", snapshot.network.title)
        StatRow("Прийом", formatKpi(snapshot.rxKbps, 0) + " кбіт/с")
        StatRow("Передача", formatKpi(snapshot.txKbps, 0) + " кбіт/с")
        BatteryView(percent = snapshot.batteryPercent, charging = snapshot.charging, modifier = Modifier.fillMaxWidth())
    }
}

fun series(name: String, color: Color, history: List<ResourceSnapshot>, value: (ResourceSnapshot) -> Double): ChartSeries {
    val start = history.firstOrNull()?.timestampMs ?: 0L
    return ChartSeries(
        name = name,
        points = history.map { ChartPoint((it.timestampMs - start) / 1000.0, value(it)) },
        color = color
    )
}
