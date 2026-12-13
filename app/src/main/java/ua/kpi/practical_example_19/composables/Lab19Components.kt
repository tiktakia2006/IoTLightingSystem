package ua.kpi.practical_example_19.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ua.kpi.charts.ChartPalette
import ua.kpi.charts.DaySummary
import ua.kpi.charts.PieSlice
import ua.kpi.charts.formatChartNumber
import ua.kpi.practical_example_19.viewmodel.ChartsState
import ua.kpi.practical_example_19.viewmodel.Distribution
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.widgets.StatusColors

@Composable
fun SummaryCards(summary: DaySummary, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Споживання за добу", style = MaterialTheme.typography.titleMedium)
            Text(
                "${formatChartNumber(summary.energyKwh, 0)} кВт·год · ${formatChartNumber(summary.cost, 0)} грн за тарифом ${formatChartNumber(summary.tariff, 2)} грн/кВт·год",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Пік ${formatChartNumber(summary.peakKw, 1)} кВт о ${summary.peakHour.toString().padStart(2, '0')}:00",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Економія від регулювання яскравості: ${formatChartNumber(summary.savingsKwh, 0)} кВт·год (${formatChartNumber(summary.savingsPercent, 0)}%)",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

fun statusSlices(state: ChartsState): List<PieSlice> =
    StationStatus.values().filter { (state.statusCounts[it] ?: 0) > 0 }.map {
        PieSlice(it.title, (state.statusCounts[it] ?: 0).toDouble(), statusColor(it))
    }

fun typeSlices(state: ChartsState): List<PieSlice> =
    StationType.values().filter { (state.typeCounts[it] ?: 0) > 0 }.mapIndexed { index, type ->
        PieSlice(type.title, (state.typeCounts[type] ?: 0).toDouble(), ChartPalette.series[index % ChartPalette.series.size])
    }

fun slicesFor(state: ChartsState): List<PieSlice> =
    if (state.distribution == Distribution.STATUS) statusSlices(state) else typeSlices(state)

private fun statusColor(status: StationStatus): Color = when (status) {
    StationStatus.ONLINE -> StatusColors.normal
    StationStatus.MAINTENANCE -> StatusColors.warning
    StationStatus.OFFLINE -> ChartPalette.grey
    StationStatus.FAULT -> StatusColors.critical
}

fun hourLabels(): List<String> = (0..23).map { String.format(java.util.Locale.ROOT, "%02d", it) }
