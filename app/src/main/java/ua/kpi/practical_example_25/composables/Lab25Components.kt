package ua.kpi.practical_example_25.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.kpi.common.ui.StatRow
import ua.kpi.diagnostics.CheckOutcome
import ua.kpi.diagnostics.CheckStatus
import ua.kpi.diagnostics.SuiteReport
import ua.kpi.widgets.StatusColors

fun statusColor(status: CheckStatus): Color = when (status) {
    CheckStatus.PASSED -> StatusColors.normal
    CheckStatus.WARNING -> StatusColors.warning
    CheckStatus.FAILED -> StatusColors.critical
}

@Composable
fun SuiteSummary(report: SuiteReport, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatRow("Успішно", report.passed.toString())
        StatRow("Із попередженням", report.warnings.toString())
        StatRow("Помилок", report.failed.toString())
        StatRow("Загальний час", report.totalMs.toString() + " мс")
    }
}

@Composable
fun CheckOutcomeRow(outcome: CheckOutcome, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = outcome.result.status.title + ": " + outcome.title,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor(outcome.result.status),
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .weight(1f)
                    .testTag("qa_row_" + outcome.id)
            )
            Text(outcome.durationMs.toString() + " мс", style = MaterialTheme.typography.bodySmall)
        }
        if (outcome.result.detail.isNotEmpty()) {
            Text(outcome.result.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun CheckResultList(report: SuiteReport, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        report.byGroup().forEach { (group, outcomes) ->
            Text(group.title, style = MaterialTheme.typography.titleSmall)
            outcomes.forEach { CheckOutcomeRow(it) }
        }
    }
}
