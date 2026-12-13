package ua.kpi.practical_example_22.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.common.AppInfo
import ua.kpi.common.Sharing
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.MonoBlock
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.practical_example_22.di.Lab22Graph
import ua.kpi.practical_example_22.viewmodel.DataExchangeViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicCsvScreen() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val viewModel: DataExchangeViewModel = viewModel(
        key = "lab22-basic",
        factory = ViewModelBuilderFactory { Lab22Graph.exchange(AppInfo.versionName(context)) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stations by viewModel.stations.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Експорт станцій у CSV",
                subtitle = "Станцій у системі: ${stations.size}. Файл відкривається в Excel і LibreOffice"
            ) {
                ChoiceChips(
                    options = listOf(CsvCodec.COMMA, CsvCodec.SEMICOLON),
                    selected = state.delimiter,
                    label = { delimiterTitle(it) },
                    onSelect = { viewModel.setDelimiter(it) },
                    tagPrefix = "csv_delimiter_"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.export() }, modifier = Modifier.testTag("csv_export")) {
                        Text("Створити CSV")
                    }
                    OutlinedButton(onClick = { viewModel.verifyRoundTrip() }, modifier = Modifier.testTag("csv_verify")) {
                        Text("Круговий обмін")
                    }
                }
                if (state.verification.isNotEmpty()) {
                    Text(
                        text = state.verification,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("csv_verification")
                    )
                }
            }
        }
        if (state.text.isNotEmpty()) {
            item {
                SectionCard(title = "Вміст файлу", subtitle = state.parseMessage) {
                    MonoBlock(text = state.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { Sharing.shareText(context, viewModel.exportFileName(), state.text) }) {
                            Text("Поділитися")
                        }
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(state.text)) }) {
                            Text("Копіювати")
                        }
                    }
                }
            }
        }
        val batch = state.batch
        if (batch != null) {
            item {
                SectionCard(
                    title = "Розпізнані станції",
                    subtitle = "CSV прочитано назад і перетворено на внутрішні моделі"
                ) {
                    StationBatchPreview(batch)
                }
            }
        }
    }
}
