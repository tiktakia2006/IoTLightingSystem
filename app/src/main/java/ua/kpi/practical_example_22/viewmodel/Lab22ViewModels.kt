package ua.kpi.practical_example_22.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.dataexchange.ExchangeFormat
import ua.kpi.dataexchange.ExchangeSamples
import ua.kpi.dataexchange.ExportNames
import ua.kpi.dataexchange.ImportBatch
import ua.kpi.dataexchange.ImportReport
import ua.kpi.dataexchange.LogRow
import ua.kpi.dataexchange.StationCsv
import ua.kpi.dataexchange.StationImporter
import ua.kpi.dataexchange.TelemetryLog
import ua.kpi.dataexchange.csv.ColumnStats
import ua.kpi.dataexchange.csv.CsvAnalytics
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.dataexchange.csv.CsvParseResult
import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.dataexchange.json.JsonParseResult
import ua.kpi.dataexchange.json.StationJson
import ua.kpi.dataexchange.toImported
import ua.kpi.practical_example_13.telemetry.TelemetrySource
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

data class DataExchangeState(
    val format: ExchangeFormat = ExchangeFormat.CSV,
    val delimiter: Char = CsvCodec.COMMA,
    val text: String = "",
    val parseMessage: String = "",
    val batch: ImportBatch? = null,
    val report: ImportReport? = null,
    val columns: List<String> = emptyList(),
    val selectedColumn: String? = null,
    val stats: ColumnStats? = null,
    val verification: String = "",
    val fileMessage: String = "",
    val recording: Boolean = false,
    val logSize: Int = 0
)

class DataExchangeViewModel(
    private val repository: StationRepository,
    private val telemetry: TelemetrySource,
    private val appVersion: String,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val parser: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val local = MutableStateFlow(DataExchangeState())
    val state: StateFlow<DataExchangeState> = local.asStateFlow()
    val stations: StateFlow<List<LightingStation>> = repository.stations

    private val log = TelemetryLog()
    private var lastTable: CsvTable? = null
    private var validation: Job? = null
    private var recordJob: Job? = null
    private var resumeRecording = false

    fun setFormat(format: ExchangeFormat) {
        validation?.cancel()
        lastTable = null
        local.update {
            it.copy(
                format = format,
                batch = null,
                report = null,
                parseMessage = "",
                columns = emptyList(),
                selectedColumn = null,
                stats = null
            )
        }
    }

    fun setDelimiter(delimiter: Char) {
        local.update { it.copy(delimiter = delimiter) }
    }

    fun setText(text: String) {
        validation?.cancel()
        local.update { it.copy(text = text, batch = null, report = null, parseMessage = "") }
    }

    fun loadSample() {
        val current = local.value
        val sample = when (current.format) {
            ExchangeFormat.CSV -> ExchangeSamples.csv(current.delimiter)
            ExchangeFormat.JSON -> ExchangeSamples.json
        }
        setText(sample)
        validate()
    }

    fun setFileMessage(message: String) {
        local.update { it.copy(fileMessage = message) }
    }

    fun loadFile(name: String?, text: String) {
        val trimmed = text.trimStart()
        val isJson = (name != null && name.endsWith(".json", ignoreCase = true)) ||
            trimmed.startsWith("{") || trimmed.startsWith("[")
        val format = if (isJson) ExchangeFormat.JSON else ExchangeFormat.CSV
        val delimiter = if (isJson) local.value.delimiter else CsvCodec.detectDelimiter(text)
        lastTable = null
        local.update {
            it.copy(
                format = format,
                delimiter = delimiter,
                text = text,
                batch = null,
                report = null,
                columns = emptyList(),
                selectedColumn = null,
                stats = null,
                fileMessage = "Відкрито: ${name ?: "файл"}"
            )
        }
        validate()
    }

    fun export() {
        val current = local.value
        val list = repository.stations.value
        val text = when (current.format) {
            ExchangeFormat.CSV -> CsvCodec.write(StationCsv.toTable(list), current.delimiter)
            ExchangeFormat.JSON -> StationJson.write(list, Instant.ofEpochMilli(clock()).toString(), appVersion)
        }
        local.update { it.copy(text = text, report = null) }
        validate()
    }

    fun validate() {
        val current = local.value
        validation?.cancel()
        validation = viewModelScope.launch {
            val parsed = withContext(parser) { parse(current.format, current.text, current.delimiter) }
            applyParsed(parsed)
        }
    }

    private sealed interface Parsed {
        class Csv(val table: CsvTable, val batch: ImportBatch, val columns: List<String>) : Parsed
        class Json(val batch: ImportBatch) : Parsed
        class Failed(val message: String) : Parsed
    }

    private fun parse(format: ExchangeFormat, text: String, delimiter: Char): Parsed = when (format) {
        ExchangeFormat.CSV -> when (val parsed = CsvCodec.parse(text, delimiter)) {
            is CsvParseResult.Success -> Parsed.Csv(
                parsed.table,
                StationCsv.fromTable(parsed.table),
                CsvAnalytics.numericColumns(parsed.table)
            )
            is CsvParseResult.Failure -> Parsed.Failed("Рядок ${parsed.error.line}: ${parsed.error.message}")
        }
        ExchangeFormat.JSON -> when (val parsed = StationJson.parse(text)) {
            is JsonParseResult.Success -> Parsed.Json(parsed.batch)
            is JsonParseResult.Failure -> Parsed.Failed(parsed.message)
        }
    }

    private fun applyParsed(parsed: Parsed) {
        when (parsed) {
            is Parsed.Csv -> {
                lastTable = parsed.table
                publish(parsed.batch, parsed.columns)
            }
            is Parsed.Json -> {
                lastTable = null
                publish(parsed.batch, emptyList())
            }
            is Parsed.Failed -> {
                lastTable = null
                fail(parsed.message)
            }
        }
    }

    private fun fail(message: String) {
        local.update {
            it.copy(batch = null, columns = emptyList(), selectedColumn = null, stats = null, parseMessage = message)
        }
    }

    private fun publish(batch: ImportBatch, columns: List<String>) {
        val first = columns.firstOrNull()
        val table = lastTable
        local.update {
            it.copy(
                batch = batch,
                parseMessage = "Розпізнано станцій: ${batch.stations.size}, з помилками: ${batch.issues.size}",
                columns = columns,
                selectedColumn = first,
                stats = if (first != null && table != null) CsvAnalytics.stats(table, first) else null
            )
        }
    }

    fun selectColumn(name: String) {
        val table = lastTable ?: return
        local.update { it.copy(selectedColumn = name, stats = CsvAnalytics.stats(table, name)) }
    }

    fun importBatch() {
        val batch = local.value.batch ?: return
        viewModelScope.launch {
            val report = StationImporter.import(repository, batch)
            local.update { it.copy(report = report) }
        }
    }

    fun verifyRoundTrip() {
        val list = repository.stations.value
        val expected = list.map { it.toImported() }
        val delimiter = local.value.delimiter
        val csvText = CsvCodec.write(StationCsv.toTable(list), delimiter)
        val csvBatch = when (val parsed = CsvCodec.parse(csvText, delimiter)) {
            is CsvParseResult.Success -> StationCsv.fromTable(parsed.table)
            is CsvParseResult.Failure -> null
        }
        val csvOk = csvBatch != null && csvBatch.issues.isEmpty() && csvBatch.stations == expected
        val jsonText = StationJson.write(list, Instant.ofEpochMilli(clock()).toString(), appVersion)
        val jsonBatch = (StationJson.parse(jsonText) as? JsonParseResult.Success)?.batch
        val jsonOk = jsonBatch != null && jsonBatch.issues.isEmpty() && jsonBatch.stations == expected
        val message = "Станцій: ${list.size}. CSV: ${if (csvOk) "збігається" else "розбіжності"}. JSON: ${if (jsonOk) "збігається" else "розбіжності"}"
        local.update { it.copy(verification = message) }
    }

    fun startRecording() {
        if (recordJob?.isActive == true) return
        val active = repository.stations.value.filter { it.status == StationStatus.ONLINE }.take(RECORD_STATIONS)
        if (active.isEmpty()) return
        val byId = active.associateBy { it.id }
        local.update { it.copy(recording = true) }
        recordJob = active.map { station -> telemetry.stream(station) }
            .merge()
            .onEach { sample ->
                log.add(
                    LogRow(
                        timestampMs = sample.timestamp,
                        stationCode = byId[sample.stationId]?.code ?: "?",
                        powerKw = sample.powerKw,
                        voltageV = sample.voltageV,
                        temperatureC = sample.temperatureC
                    )
                )
                local.update { it.copy(logSize = log.size) }
            }
            .catch { _ -> local.update { it.copy(recording = false) } }
            .launchIn(viewModelScope)
    }

    fun stopRecording() {
        resumeRecording = false
        pauseRecording()
    }

    fun onBackground() {
        if (recordJob?.isActive != true) return
        pauseRecording()
        resumeRecording = true
    }

    fun onForeground() {
        if (!resumeRecording) return
        resumeRecording = false
        startRecording()
    }

    private fun pauseRecording() {
        recordJob?.cancel()
        recordJob = null
        local.update { it.copy(recording = false) }
    }

    fun clearLog() {
        log.clear()
        local.update { it.copy(logSize = 0) }
    }

    fun logCsv(): String = CsvCodec.write(log.toTable(), local.value.delimiter)

    fun logFileName(): String = ExportNames.fileName("telemetry", ExchangeFormat.CSV, clock(), zone)

    fun exportFileName(): String = ExportNames.fileName("stations", local.value.format, clock(), zone)

    companion object {
        const val RECORD_STATIONS = 6
    }
}
