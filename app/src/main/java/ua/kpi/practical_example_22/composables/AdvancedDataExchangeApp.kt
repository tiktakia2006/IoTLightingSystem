package ua.kpi.practical_example_22.composables

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.common.AppInfo
import ua.kpi.common.Sharing
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.dataexchange.ExchangeFormat
import ua.kpi.dataexchange.FileAccess
import ua.kpi.dataexchange.FileResult
import ua.kpi.practical_example_22.di.Lab22Graph
import ua.kpi.practical_example_22.viewmodel.DataExchangeViewModel
import ua.kpi.sensors.ui.SensorLifecycleEffect
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

private const val MAX_SHARE_CHARS = 200_000

@Composable
fun AdvancedDataExchangeApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: DataExchangeViewModel = viewModel(
        key = "lab22-advanced",
        factory = ViewModelBuilderFactory { Lab22Graph.exchange(AppInfo.versionName(context)) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SensorLifecycleEffect(onForeground = { viewModel.onForeground() }, onBackground = { viewModel.onBackground() })

    fun writeTo(uri: Uri?, text: String, withBom: Boolean, success: String) {
        if (uri == null) return
        scope.launch {
            val result = withContext(Dispatchers.IO) { FileAccess.writeText(context, uri, text, withBom) }
            viewModel.setFileMessage(
                when (result) {
                    is FileResult.Ok -> success
                    is FileResult.Error -> result.message
                }
            )
        }
    }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { FileAccess.displayName(context, uri) }
                when (val result = withContext(Dispatchers.IO) { FileAccess.readText(context, uri) }) {
                    is FileResult.Ok -> viewModel.loadFile(name, result.value)
                    is FileResult.Error -> viewModel.setFileMessage(result.message)
                }
            }
        }
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        writeTo(uri, state.text, true, "Файл збережено")
    }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        writeTo(uri, state.text, false, "Файл збережено")
    }
    val saveLog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        writeTo(uri, viewModel.logCsv(), true, "Журнал збережено")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Файли",
                subtitle = "Системний вибір файлу: застосунок не просить дозвіл на сховище. CSV зберігається з позначкою UTF-8 для Excel"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (state.text.isEmpty()) {
                                viewModel.setFileMessage("Спочатку створіть експорт")
                            } else if (state.format == ExchangeFormat.CSV) {
                                saveCsv.launch(viewModel.exportFileName())
                            } else {
                                saveJson.launch(viewModel.exportFileName())
                            }
                        },
                        modifier = Modifier.testTag("ex_save")
                    ) { Text("Зберегти у файл") }
                    OutlinedButton(
                        onClick = { openLauncher.launch(arrayOf("text/*", "application/json", "application/octet-stream")) },
                        modifier = Modifier.testTag("ex_open")
                    ) { Text("Відкрити файл") }
                }
                if (state.fileMessage.isNotEmpty()) {
                    Text(state.fileMessage, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("ex_file_message"))
                }
            }
        }
        item {
            SectionCard(
                title = "Дані станцій",
                subtitle = "Експорт, перевірка, імпорт; формат файлу визначається автоматично"
            ) {
                ExchangeEditor(state = state, viewModel = viewModel)
            }
        }
        if (state.columns.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Аналітика колонок",
                    subtitle = "Числові колонки визначено автоматично; значення з комою або крапкою читаються однаково"
                ) {
                    ChoiceChips(
                        options = state.columns,
                        selected = state.selectedColumn ?: state.columns.first(),
                        label = { it },
                        onSelect = { viewModel.selectColumn(it) },
                        tagPrefix = "ex_column_"
                    )
                    val stats = state.stats
                    if (stats != null) StatsCard(stats)
                }
            }
        }
        item {
            SectionCard(
                title = "Журнал телеметрії",
                subtitle = "Записуються вимірювання перших ${DataExchangeViewModel.RECORD_STATIONS} станцій; запис зупиняється, коли екран не видно"
            ) {
                LabeledSwitch(
                    label = "Записувати",
                    checked = state.recording,
                    onCheckedChange = { if (it) viewModel.startRecording() else viewModel.stopRecording() },
                    tag = "ex_record"
                )
                StatRow("Рядків у журналі", state.logSize.toString())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { saveLog.launch(viewModel.logFileName()) },
                        enabled = state.logSize > 0
                    ) { Text("Зберегти") }
                    OutlinedButton(
                        onClick = {
                            val csv = viewModel.logCsv()
                            if (csv.length > MAX_SHARE_CHARS) {
                                viewModel.setFileMessage("Журнал завеликий для пересилання, збережіть його у файл")
                            } else {
                                Sharing.shareText(context, viewModel.logFileName(), csv)
                            }
                        },
                        enabled = state.logSize > 0
                    ) { Text("Поділитися") }
                    OutlinedButton(onClick = { viewModel.clearLog() }, enabled = state.logSize > 0) { Text("Очистити") }
                }
            }
        }
        item {
            SectionCard(
                title = "Круговий обмін",
                subtitle = "Станції експортуються й читаються назад в обох форматах, після чого результат порівнюється з початковими даними"
            ) {
                Button(onClick = { viewModel.verifyRoundTrip() }, modifier = Modifier.testTag("ex_roundtrip")) {
                    Text("Перевірити")
                }
                if (state.verification.isNotEmpty()) {
                    Text(state.verification, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
