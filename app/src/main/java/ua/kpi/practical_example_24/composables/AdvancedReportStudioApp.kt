package ua.kpi.practical_example_24.composables

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.attachments.FileTypes
import ua.kpi.common.Sharing
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.dataexchange.FileAccess
import ua.kpi.dataexchange.FileResult
import ua.kpi.practical_example_24.di.Lab24Graph
import ua.kpi.practical_example_24.viewmodel.GeneratedReport
import ua.kpi.practical_example_24.viewmodel.ReportViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun AdvancedReportStudioApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: ReportViewModel = viewModel(
        key = "lab24-advanced",
        factory = ViewModelBuilderFactory { Lab24Graph.reports(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refreshCache() }
    var saving by remember { mutableStateOf<GeneratedReport?>(null) }
    var previewAll by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        val report = saving
        saving = null
        if (uri != null && report != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { FileAccess.copyFile(context, report.file, uri) }
                viewModel.showMessage(
                    when (result) {
                        is FileResult.Ok -> "PDF збережено"
                        is FileResult.Error -> result.message
                    }
                )
            }
        }
    }

    fun openPdf(report: GeneratedReport) {
        if (!Sharing.viewFile(context, report.file, "application/pdf")) {
            viewModel.showMessage("На пристрої немає застосунку для перегляду PDF")
        }
    }

    val report = state.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Студія звітів",
                subtitle = "Назва й автор потрапляють у шапку звіту; кількість файлів станції береться зі сховища вкладень (ПЗ 23)"
            ) {
                OutlinedTextField(
                    value = state.options.title,
                    onValueChange = { viewModel.setTitle(it) },
                    label = { Text("Назва звіту (порожньо: за типом)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_title")
                )
                OutlinedTextField(
                    value = state.options.author,
                    onValueChange = { viewModel.setAuthor(it) },
                    label = { Text("Автор") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_author")
                )
                ReportOptionsPanel(state = state, viewModel = viewModel)
                LabeledSwitch(
                    label = "Колонка «Файли» у таблиці станцій",
                    checked = state.withAttachments,
                    onCheckedChange = { viewModel.setWithAttachments(it) },
                    tag = "pdf_attachments"
                )
                Button(
                    onClick = { viewModel.generate() },
                    enabled = !state.generating,
                    modifier = Modifier.testTag("pdf_generate")
                ) {
                    Text(if (state.generating) "Формування..." else "Створити PDF")
                }
                if (state.message.isNotEmpty()) {
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("pdf_message"))
                }
            }
        }
        if (report != null) {
            item {
                SectionCard(title = "Останній звіт", subtitle = report.title) {
                    ReportResultCard(
                        report = report,
                        onOpen = { openPdf(report) },
                        onShare = { Sharing.shareFile(context, report.file, "application/pdf", report.file.name) }
                    )
                    OutlinedButton(
                        onClick = {
                            saving = report
                            saveLauncher.launch(report.file.name)
                        },
                        modifier = Modifier.testTag("pdf_save")
                    ) { Text("Зберегти як...") }
                }
            }
            val shown = if (previewAll) report.pageCount else minOf(report.pageCount, 2)
            items(shown) { index ->
                PdfPagePreview(file = report.file, pageIndex = index)
            }
            if (report.pageCount > 2) {
                item {
                    TextButton(onClick = { previewAll = !previewAll }) {
                        Text(if (previewAll) "Згорнути перегляд" else "Показати всі сторінки (${report.pageCount})")
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Історія звітів",
                subtitle = "Звіти зберігаються у внутрішньому сховищі застосунку"
            ) {
                StatRow("Збережених файлів", state.savedFiles.toString())
                StatRow("Розмір", FileTypes.formatSize(state.savedBytes))
                if (state.history.isEmpty()) {
                    Text("У цьому сеансі звітів ще не створювали", style = MaterialTheme.typography.bodyMedium)
                }
                state.history.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.kind.title + " · " + item.pageCount + " стор. · " + FileTypes.formatSize(item.sizeBytes),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { openPdf(item) }) { Text("Відкрити") }
                        TextButton(onClick = { viewModel.delete(item) }) { Text("Видалити") }
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.clearCache() },
                    enabled = state.savedFiles > 0,
                    modifier = Modifier.testTag("pdf_clear")
                ) { Text("Видалити всі звіти") }
            }
        }
    }
}
