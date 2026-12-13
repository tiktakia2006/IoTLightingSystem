package ua.kpi.practical_example_27.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.kpi.common.Sharing
import ua.kpi.common.ui.MonoBlock
import ua.kpi.release.Readiness
import ua.kpi.release.ReleaseGuide
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun MediumReleaseScreen() {
    val context = LocalContext.current
    val viewModel = rememberReleaseViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MessageCard(
                text = "Готовність: " + state.readiness.title,
                isError = state.readiness == Readiness.BLOCKED,
                modifier = Modifier.testTag("release_readiness")
            )
        }
        item {
            SectionCard(
                title = "Перевірки перед публікацією",
                subtitle = "Оцінюється встановлена збірка та стан пристрою"
            ) {
                state.checks.forEach { ReleaseCheckRow(it) }
            }
        }
        item {
            SectionCard(title = "Дії") {
                Button(
                    onClick = { viewModel.runSelfCheck() },
                    enabled = !state.running,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_run_selfcheck")
                ) {
                    Text(if (state.running) "Перевірка виконується" else "Запустити самоперевірку")
                }
                if (state.running) {
                    CircularProgressIndicator()
                }
                OutlinedButton(
                    onClick = { viewModel.refresh() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Оновити перевірки")
                }
                OutlinedButton(
                    onClick = {
                        Sharing.shareText(context, "Звіт готовності до релізу", viewModel.reportText())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_share")
                ) {
                    Text("Поділитися звітом")
                }
            }
        }
        item {
            SectionCard(
                title = "Команди збірки",
                subtitle = "У Windows замість ./gradlew використовуйте gradlew.bat"
            ) {
                MonoBlock(ReleaseGuide.asText(), maxHeight = 320.dp)
            }
        }
    }
}
