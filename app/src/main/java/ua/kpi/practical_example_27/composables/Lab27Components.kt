package ua.kpi.practical_example_27.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_25.composables.statusColor
import ua.kpi.practical_example_27.di.Lab27Graph
import ua.kpi.practical_example_27.viewmodel.ReleaseViewModel
import ua.kpi.release.ReleaseCheck
import ua.kpi.stations.di.ViewModelBuilderFactory

@Composable
fun rememberReleaseViewModel(): ReleaseViewModel {
    val context = LocalContext.current
    return viewModel(
        key = "lab27-release",
        factory = ViewModelBuilderFactory { Lab27Graph.release(context.applicationContext) }
    )
}

@Composable
fun ReleaseCheckRow(check: ReleaseCheck, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("release_row_" + check.id),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = check.result.status.title + ": " + check.title,
            style = MaterialTheme.typography.bodyMedium,
            color = statusColor(check.result.status),
            fontWeight = FontWeight.Medium
        )
        if (check.result.detail.isNotEmpty()) {
            Text(check.result.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}
