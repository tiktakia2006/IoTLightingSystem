package ua.kpi.practical_example_24.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.common.Sharing
import ua.kpi.practical_example_24.di.Lab24Graph
import ua.kpi.practical_example_24.viewmodel.ReportViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun MediumReportScreen() {
    val context = LocalContext.current
    val viewModel: ReportViewModel = viewModel(
        key = "lab24-medium",
        factory = ViewModelBuilderFactory { Lab24Graph.reports(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refreshCache() }
    val report = state.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Параметри звіту",
                subtitle = "Оберіть тип звіту й розділи. Довгі таблиці автоматично переносяться на нові сторінки з повторенням заголовка"
            ) {
                ReportOptionsPanel(state = state, viewModel = viewModel)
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
                SectionCard(title = "Результат", subtitle = "Сторінок: ${report.pageCount}") {
                    ReportResultCard(
                        report = report,
                        onOpen = {
                            if (!Sharing.viewFile(context, report.file, "application/pdf")) {
                                viewModel.showMessage("На пристрої немає застосунку для перегляду PDF")
                            }
                        },
                        onShare = { Sharing.shareFile(context, report.file, "application/pdf", report.file.name) }
                    )
                }
            }
            items(report.pageCount) { index ->
                PdfPagePreview(file = report.file, pageIndex = index)
            }
        }
    }
}
