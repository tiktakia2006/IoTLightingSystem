package ua.kpi.practical_example_25.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.common.Sharing
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.MonoBlock
import ua.kpi.diagnostics.CheckStatus
import ua.kpi.practical_example_25.di.Lab25Graph
import ua.kpi.practical_example_25.viewmodel.QualitySuite
import ua.kpi.practical_example_25.viewmodel.QualityViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

private const val PYRAMID = """Unit-тести (JVM, без пристрою):
  app/src/test, команда ./gradlew testDebugUnitTest
UI-тести Compose (на пристрої або емуляторі):
  app/src/androidTest, команда ./gradlew connectedDebugAndroidTest
Самоперевірка в цьому розділі:
  швидка діагностика на реальному пристрої перед релізом"""

@Composable
fun AdvancedQualityApp() {
    val context = LocalContext.current
    val viewModel: QualityViewModel = viewModel(
        key = "lab25-advanced",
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
                title = "Керування перевірками",
                subtitle = "Оберіть набір і запустіть: результати, час виконання й історія запусків зберігаються до закриття екрана"
            ) {
                ChoiceChips(
                    options = QualitySuite.values().toList(),
                    selected = state.suite,
                    label = { it.title },
                    onSelect = { viewModel.select(it) },
                    tagPrefix = "qa_suite_"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.run() },
                        enabled = !state.running,
                        modifier = Modifier.testTag("qa_run_adv")
                    ) { Text(if (state.running) "Виконується..." else "Запустити") }
                    OutlinedButton(
                        onClick = { Sharing.shareText(context, "self-check.csv", viewModel.csv()) },
                        enabled = report != null
                    ) { Text("Поділитися CSV") }
                }
            }
        }
        if (report != null) {
            item {
                SectionCard(title = "Підсумок", subtitle = if (report.isHealthy) "Критичних помилок немає" else "Є помилки") {
                    SuiteSummary(report)
                }
            }
            item {
                SectionCard(title = "Час виконання", subtitle = "Довжина смуги пропорційна часу перевірки") {
                    val longest = report.outcomes.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
                    report.outcomes.forEach { outcome ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(outcome.id, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(120.dp), maxLines = 1)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((outcome.durationMs.toFloat() / longest).coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .background(
                                            if (outcome.result.status == CheckStatus.FAILED) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Результати") {
                    CheckResultList(report)
                }
            }
        }
        item {
            SectionCard(title = "Історія запусків", subtitle = "Останні запуски: ${state.history.size}") {
                state.history.forEach { run ->
                    Text(
                        text = run.suite.title + ": успішно " + run.passed + ", увага " + run.warnings + ", помилок " + run.failed + ", " + run.totalMs + " мс",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (state.history.isNotEmpty()) {
                    OutlinedButton(onClick = { viewModel.clearHistory() }) { Text("Очистити історію") }
                }
            }
        }
        item {
            SectionCard(title = "Рівні тестування", subtitle = "Де лежать тести проєкту і як їх запускати") {
                MonoBlock(text = PYRAMID, maxHeight = 180.dp)
            }
        }
    }
}
