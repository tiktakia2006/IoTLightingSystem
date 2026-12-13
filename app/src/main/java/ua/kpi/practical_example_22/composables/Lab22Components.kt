package ua.kpi.practical_example_22.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.animation.formatKpi
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.StatRow
import ua.kpi.dataexchange.ExchangeFormat
import ua.kpi.dataexchange.ImportBatch
import ua.kpi.dataexchange.ImportReport
import ua.kpi.dataexchange.csv.ColumnStats
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.practical_example_22.viewmodel.DataExchangeState
import ua.kpi.practical_example_22.viewmodel.DataExchangeViewModel

private const val MAX_PREVIEW = 6

fun delimiterTitle(delimiter: Char): String = when (delimiter) {
    CsvCodec.SEMICOLON -> "Крапка з комою"
    CsvCodec.TAB -> "Табуляція"
    else -> "Кома"
}

@Composable
fun StationBatchPreview(batch: ImportBatch, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        batch.stations.take(MAX_PREVIEW).forEach { station ->
            Text(
                text = "${station.name} · ${station.district} · ${station.type.title}",
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (batch.stations.size > MAX_PREVIEW) {
            Text(
                text = "та ще станцій: ${batch.stations.size - MAX_PREVIEW}",
                style = MaterialTheme.typography.bodySmall
            )
        }
        batch.issues.take(MAX_PREVIEW).forEach { issue ->
            val prefix = if (issue.row == 0) "" else "Запис ${issue.row}: "
            Text(
                text = prefix + issue.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (batch.issues.size > MAX_PREVIEW) {
            Text(
                text = "та ще помилок: ${batch.issues.size - MAX_PREVIEW}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
fun ImportReportCard(report: ImportReport, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatRow("Додано станцій", report.added.toString())
        StatRow("Пропущено дублікатів", report.skippedDuplicates.toString())
        StatRow("Відхилено записів", report.rejected.toString())
        report.failures.take(MAX_PREVIEW).forEach { failure ->
            Text(failure, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun StatsCard(stats: ColumnStats, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatRow("Значень", stats.count.toString())
        if (stats.skipped > 0) StatRow("Пропущено (не числа)", stats.skipped.toString())
        StatRow("Мінімум", formatKpi(stats.min, 2))
        StatRow("Максимум", formatKpi(stats.max, 2))
        StatRow("Середнє", formatKpi(stats.mean, 2))
        StatRow("Медіана", formatKpi(stats.median, 2))
        StatRow("Стандартне відхилення", formatKpi(stats.stdDev, 2))
    }
}

@Composable
fun ExchangeEditor(
    state: DataExchangeState,
    viewModel: DataExchangeViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceChips(
            options = ExchangeFormat.values().toList(),
            selected = state.format,
            label = { it.title },
            onSelect = { viewModel.setFormat(it) },
            tagPrefix = "ex_format_"
        )
        if (state.format == ExchangeFormat.CSV) {
            ChoiceChips(
                options = listOf(CsvCodec.COMMA, CsvCodec.SEMICOLON),
                selected = state.delimiter,
                label = { delimiterTitle(it) },
                onSelect = { viewModel.setDelimiter(it) },
                tagPrefix = "ex_delimiter_"
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = { viewModel.export() }, modifier = Modifier.testTag("ex_export")) { Text("Експорт") }
            OutlinedButton(onClick = { viewModel.loadSample() }, modifier = Modifier.testTag("ex_sample")) { Text("Приклад") }
            OutlinedButton(onClick = { viewModel.validate() }, modifier = Modifier.testTag("ex_validate")) { Text("Перевірити") }
            Button(
                onClick = { viewModel.importBatch() },
                enabled = state.batch != null && state.batch.stations.isNotEmpty(),
                modifier = Modifier.testTag("ex_import")
            ) { Text("Імпортувати") }
        }
        OutlinedTextField(
            value = state.text,
            onValueChange = { viewModel.setText(it) },
            label = { Text("Вміст (можна редагувати)") },
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
            minLines = 6,
            maxLines = 12,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ex_text")
        )
        if (state.parseMessage.isNotEmpty()) {
            Text(
                text = state.parseMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.batch == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("ex_message")
            )
        }
        state.batch?.let { StationBatchPreview(it) }
        state.report?.let { ImportReportCard(it) }
    }
}
