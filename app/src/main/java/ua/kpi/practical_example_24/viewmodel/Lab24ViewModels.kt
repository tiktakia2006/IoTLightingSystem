package ua.kpi.practical_example_24.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.reports.ReportBuilders
import ua.kpi.reports.ReportDocument
import ua.kpi.reports.ReportFiles
import ua.kpi.reports.ReportKind
import ua.kpi.reports.ReportOptions
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation

fun interface PdfGenerator {
    fun generate(document: ReportDocument, target: File): Int
}

data class GeneratedReport(
    val file: File,
    val kind: ReportKind,
    val title: String,
    val pageCount: Int,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val generationMs: Long
)

data class ReportState(
    val options: ReportOptions = ReportOptions(),
    val withAttachments: Boolean = false,
    val generating: Boolean = false,
    val current: GeneratedReport? = null,
    val history: List<GeneratedReport> = emptyList(),
    val savedFiles: Int = 0,
    val savedBytes: Long = 0L,
    val message: String = ""
)

class ReportViewModel(
    private val repository: StationRepository,
    private val attachmentCounts: () -> Map<Long, Int>,
    private val directory: () -> File,
    private val generator: PdfGenerator,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zone: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private sealed interface Created {
        data class Ok(val report: GeneratedReport) : Created
        data class Failed(val message: String) : Created
    }

    private val local = MutableStateFlow(ReportState())
    val state: StateFlow<ReportState> = local.asStateFlow()
    val stations: StateFlow<List<LightingStation>> = repository.stations

    fun setKind(kind: ReportKind) = updateOptions { it.copy(kind = kind) }

    fun setIncludeSummary(value: Boolean) = updateOptions { it.copy(includeSummary = value) }

    fun setIncludeChart(value: Boolean) = updateOptions { it.copy(includeChart = value) }

    fun setIncludeTable(value: Boolean) = updateOptions { it.copy(includeTable = value) }

    fun setOnlyProblems(value: Boolean) = updateOptions { it.copy(onlyProblems = value) }

    fun setTitle(value: String) = updateOptions { it.copy(title = value) }

    fun setAuthor(value: String) = updateOptions { it.copy(author = value) }

    fun setWithAttachments(value: Boolean) {
        local.update { it.copy(withAttachments = value) }
    }

    fun showMessage(message: String) {
        local.update { it.copy(message = message) }
    }

    private fun updateOptions(change: (ReportOptions) -> ReportOptions) {
        local.update { it.copy(options = change(it.options)) }
    }

    fun generate() {
        if (local.value.generating) return
        val snapshot = local.value
        local.update { it.copy(generating = true, message = "") }
        viewModelScope.launch {
            val created = try {
                withContext(io) { create(snapshot) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Created.Failed(error.message ?: "Не вдалося створити PDF-звіт")
            }
            when (created) {
                is Created.Ok -> local.update {
                    it.copy(
                        generating = false,
                        current = created.report,
                        history = (listOf(created.report) + it.history.filter { old -> old.file != created.report.file })
                            .take(MAX_HISTORY),
                        message = "Створено: ${created.report.file.name}"
                    )
                }
                is Created.Failed -> local.update { it.copy(generating = false, message = created.message) }
            }
            refreshCacheFromDisk()
        }
    }

    private fun create(snapshot: ReportState): Created {
        var file: File? = null
        return try {
            val started = clock()
            val folder = directory()
            if (!folder.exists() && !folder.mkdirs()) {
                return Created.Failed("Не вдалося створити папку звітів")
            }
            if (!folder.isDirectory) return Created.Failed("Шлях звітів не є папкою")
            val target = ReportFiles.uniqueFile(folder, ReportFiles.fileName(snapshot.options.kind, started, zone))
            file = target
            val document = ReportBuilders.build(
                stations = repository.stations.value,
                options = snapshot.options,
                generatedAt = formatDate(started),
                attachmentCounts = if (snapshot.withAttachments) attachmentCounts() else emptyMap()
            )
            val pages = generator.generate(document, target)
            if (!target.isFile || target.length() <= 0L || pages <= 0) {
                throw IOException("Звіт не містить коректного PDF")
            }
            val finished = clock()
            Created.Ok(
                GeneratedReport(
                    file = target,
                    kind = snapshot.options.kind,
                    title = document.title,
                    pageCount = pages,
                    sizeBytes = target.length(),
                    createdAtMs = started,
                    generationMs = (finished - started).coerceAtLeast(0L)
                )
            )
        } catch (cancelled: CancellationException) {
            file?.delete()
            throw cancelled
        } catch (error: Exception) {
            file?.delete()
            val message = if (error is IOException) {
                "Не вдалося записати PDF"
            } else {
                error.message?.takeIf { it.isNotBlank() } ?: "Не вдалося створити PDF"
            }
            Created.Failed(message)
        }
    }

    fun delete(report: GeneratedReport) {
        viewModelScope.launch {
            val deleted = withContext(io) {
                runCatching { !report.file.exists() || report.file.delete() }.getOrDefault(false)
            }
            if (!deleted) {
                local.update { it.copy(message = "Не вдалося видалити звіт") }
                return@launch
            }
            local.update {
                it.copy(
                    current = if (it.current?.file == report.file) null else it.current,
                    history = it.history.filter { item -> item.file != report.file },
                    message = "Звіт видалено"
                )
            }
            refreshCacheFromDisk()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val result = try {
                withContext(io) {
                    val folder = directory()
                    val files = ReportFiles.list(folder)
                    val removed = files.count { file -> !file.exists() || file.delete() }
                    removed to ReportFiles.list(folder)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                local.update {
                    it.copy(message = error.message ?: "Не вдалося очистити каталог звітів")
                }
                return@launch
            }
            val remaining = result.second.mapTo(HashSet()) { it.absoluteFile }
            local.update { current ->
                current.copy(
                    current = current.current?.takeIf { it.file.absoluteFile in remaining },
                    history = current.history.filter { it.file.absoluteFile in remaining },
                    message = if (result.second.isEmpty()) {
                        "Видалено файлів: ${result.first}"
                    } else {
                        "Видалено ${result.first}; не вдалося видалити: ${result.second.size}"
                    }
                )
            }
            refreshCacheFromDisk()
        }
    }

    fun refreshCache() {
        viewModelScope.launch { refreshCacheFromDisk() }
    }

    private suspend fun refreshCacheFromDisk() {
        val stats = try {
            withContext(io) {
                val folder = directory()
                ReportFiles.list(folder).size to ReportFiles.totalBytes(folder)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            local.update {
                it.copy(message = error.message ?: "Не вдалося оновити список збережених звітів")
            }
            return
        }
        local.update { it.copy(savedFiles = stats.first, savedBytes = stats.second) }
    }

    private fun formatDate(timestampMs: Long): String =
        DATE_FORMAT.withZone(zone).format(Instant.ofEpochMilli(timestampMs))

    companion object {
        const val MAX_HISTORY = 10
        private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    }
}
