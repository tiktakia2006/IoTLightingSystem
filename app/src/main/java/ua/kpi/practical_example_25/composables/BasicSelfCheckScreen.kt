package ua.kpi.practical_example_25.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_25.di.Lab25Graph
import ua.kpi.practical_example_25.viewmodel.QualitySuite
import ua.kpi.practical_example_25.viewmodel.QualityViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicSelfCheckScreen() {
    val context = LocalContext.current
    val viewModel: QualityViewModel = viewModel(
        key = "lab25-basic",
        factory = ViewModelBuilderFactory { Lab25Graph.quality(context.applicationContext) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val report = state.report

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Самоперевірка логіки",
                subtitle = "Застосунок перевіряє власні алгоритми: CSV, JSON, відмінювання, шкали графіків, розкладку PDF. Це аналог unit-тестів, що виконується на пристрої"
            ) {
                Button(
                    onClick = { viewModel.run(QualitySuite.LOGIC) },
                    enabled = !state.running,
                    modifier = Modifier.testTag("qa_run")
                ) {
                    Text(if (state.running) "Виконується..." else "Запустити перевірки")
                }
            }
        }
        if (report != null) {
            item {
                SectionCard(title = "Підсумок", subtitle = if (report.isHealthy) "Усе гаразд" else "Є помилки") {
                    SuiteSummary(report)
                }
            }
            item {
                SectionCard(title = "Результати") {
                    CheckResultList(report)
                }
            }
        }
    }
}
