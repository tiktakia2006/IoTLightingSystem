package ua.kpi.practical_example_24.composables

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.kpi.attachments.FileTypes
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_24.viewmodel.GeneratedReport
import ua.kpi.practical_example_24.viewmodel.ReportState
import ua.kpi.practical_example_24.viewmodel.ReportViewModel
import ua.kpi.reports.PdfPreview
import ua.kpi.reports.ReportKind

private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")

fun formatReportTime(timestampMs: Long): String =
    Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).format(STAMP)

@Composable
fun ReportResultCard(
    report: GeneratedReport,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StatRow("Файл", report.file.name)
        StatRow("Тип", report.kind.title)
        StatRow("Сторінок", report.pageCount.toString())
        StatRow("Розмір", FileTypes.formatSize(report.sizeBytes))
        StatRow("Час формування", "${report.generationMs} мс")
        StatRow("Створено", formatReportTime(report.createdAtMs))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpen, modifier = Modifier.testTag("pdf_open")) { Text("Відкрити") }
            OutlinedButton(onClick = onShare, modifier = Modifier.testTag("pdf_share")) { Text("Поділитися") }
        }
    }
}

@Composable
fun PdfPagePreview(file: File, pageIndex: Int, modifier: Modifier = Modifier, widthPx: Int = 900) {
    val bitmap by produceState<ImageBitmap?>(null, file.absolutePath, file.lastModified(), pageIndex) {
        value = withContext(Dispatchers.IO) { PdfPreview.renderPage(file, pageIndex, widthPx)?.asImageBitmap() }
    }
    val image = bitmap
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(595f / 842f)
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "Сторінка ${pageIndex + 1}",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "Сторінка ${pageIndex + 1}",
                color = Color.Gray,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
fun ReportOptionsPanel(
    state: ReportState,
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChoiceChips(
            options = ReportKind.values().toList(),
            selected = state.options.kind,
            label = { it.title },
            onSelect = { viewModel.setKind(it) },
            tagPrefix = "pdf_kind_"
        )
        LabeledSwitch("Підсумок", state.options.includeSummary, { viewModel.setIncludeSummary(it) }, tag = "pdf_summary")
        LabeledSwitch("Діаграми", state.options.includeChart, { viewModel.setIncludeChart(it) }, tag = "pdf_chart")
        LabeledSwitch("Таблиця", state.options.includeTable, { viewModel.setIncludeTable(it) }, tag = "pdf_table")
        if (state.options.kind == ReportKind.NETWORK) {
            LabeledSwitch(
                "Лише станції з проблемами",
                state.options.onlyProblems,
                { viewModel.setOnlyProblems(it) },
                tag = "pdf_problems"
            )
        }
    }
}
