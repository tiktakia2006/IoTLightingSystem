package ua.kpi.practical_example_23.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.attachments.AddResult
import ua.kpi.attachments.Attachment
import ua.kpi.attachments.AttachmentCsv
import ua.kpi.attachments.AttachmentKind
import ua.kpi.attachments.AttachmentStore
import ua.kpi.attachments.FileTypes
import ua.kpi.attachments.ImageProcessor
import ua.kpi.attachments.NoImageProcessing
import ua.kpi.attachments.StoreLimits
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.stations.data.StationRepository
import ua.kpi.stations.model.LightingStation

enum class AttachmentFilter(val title: String) {
    ALL("Усі"),
    PHOTOS("Фото"),
    DOCUMENTS("Документи")
}

data class AttachmentsState(
    val stations: List<LightingStation> = emptyList(),
    val selectedStationId: Long? = null,
    val filter: AttachmentFilter = AttachmentFilter.ALL,
    val items: List<Attachment> = emptyList(),
    val totalCount: Int = 0,
    val totalBytes: Long = 0L,
    val perStation: Map<Long, Int> = emptyMap(),
    val limits: StoreLimits = StoreLimits.DEFAULT,
    val message: String = ""
) {
    val selectedStation: LightingStation?
        get() = stations.firstOrNull { it.id == selectedStationId }

    val photos: List<Attachment>
        get() = items.filter { it.kind == AttachmentKind.PHOTO }

    val usedFraction: Float
        get() = if (limits.maxTotalBytes <= 0L) 0f else (totalBytes.toDouble() / limits.maxTotalBytes).toFloat().coerceIn(0f, 1f)
}

class AttachmentsViewModel(
    private val repository: StationRepository,
    private val store: AttachmentStore,
    private val imageProcessor: ImageProcessor = NoImageProcessing,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zone: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private data class Local(
        val selected: Long? = null,
        val filter: AttachmentFilter = AttachmentFilter.ALL,
        val revision: Int = 0,
        val message: String = ""
    )

    private val local = MutableStateFlow(Local())

    val state: StateFlow<AttachmentsState> = combine(repository.stations, local) { stations, current ->
        val selectedId = current.selected?.takeIf { id -> stations.any { it.id == id } } ?: stations.firstOrNull()?.id
        val all = store.list(null)
        val forStation = if (selectedId == null) emptyList() else all.filter { it.stationId == selectedId }
        val visible = when (current.filter) {
            AttachmentFilter.ALL -> forStation
            AttachmentFilter.PHOTOS -> forStation.filter { it.kind == AttachmentKind.PHOTO }
            AttachmentFilter.DOCUMENTS -> forStation.filter { it.kind != AttachmentKind.PHOTO }
        }
        AttachmentsState(
            stations = stations,
            selectedStationId = selectedId,
            filter = current.filter,
            items = visible,
            totalCount = all.size,
            totalBytes = store.totalBytes(),
            perStation = all.groupingBy { it.stationId }.eachCount(),
            limits = store.limits,
            message = current.message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AttachmentsState())

    init {
        viewModelScope.launch { withContext(io) { purgeOrphans() } }
    }

    fun purgeOrphans(): Int {
        val known = repository.stations.value.map { it.id }.toSet()
        val removed = store.list(null).filter { it.stationId !in known }.count { store.delete(it.id) }
        if (removed > 0) {
            local.update {
                it.copy(
                    revision = it.revision + 1,
                    message = "Видалено вкладення станцій, яких більше немає: $removed"
                )
            }
        }
        return removed
    }

    fun select(stationId: Long) {
        local.update { it.copy(selected = stationId) }
    }

    fun setFilter(filter: AttachmentFilter) {
        local.update { it.copy(filter = filter) }
    }

    fun refresh() {
        local.update { it.copy(revision = it.revision + 1) }
    }

    fun clearMessage() {
        local.update { it.copy(message = "") }
    }

    val maxFileBytes: Long
        get() = store.limits.maxFileBytes

    fun showMessage(message: String) {
        local.update { it.copy(message = message) }
    }

    fun photoName(): String = FileTypes.timestampedName("Фото", "jpg", clock(), zone)

    fun fileOf(attachment: Attachment) = store.fileOf(attachment)

    suspend fun addFile(name: String, mimeType: String, bytes: ByteArray): AddResult {
        val stationId = currentStationId()
        if (stationId == null) {
            val rejected = AddResult.Rejected("Оберіть станцію")
            report(rejected)
            return rejected
        }
        val result = withContext(io) { storeFile(stationId, name, mimeType, bytes) }
        report(result)
        return result
    }

    fun delete(id: String) {
        viewModelScope.launch {
            val existed = store.list(null).any { it.id == id }
            val removed = withContext(io) { store.delete(id) }
            local.update {
                it.copy(
                    revision = it.revision + 1,
                    message = when {
                        removed -> "Вкладення видалено"
                        existed -> "Не вдалося видалити вкладення"
                        else -> "Вкладення не знайдено"
                    }
                )
            }
        }
    }

    fun csv(delimiter: Char = CsvCodec.COMMA): String =
        CsvCodec.write(AttachmentCsv.toTable(store.list(null), repository.stations.value), delimiter)

    private fun currentStationId(): Long? {
        val stations = repository.stations.value
        return local.value.selected?.takeIf { id -> stations.any { it.id == id } } ?: stations.firstOrNull()?.id
    }

    private fun storeFile(stationId: Long, name: String, mimeType: String, bytes: ByteArray): AddResult {
        if (mimeType.lowercase().startsWith("image/")) {
            val processed = imageProcessor.process(bytes)
                ?: return AddResult.Rejected("Не вдалося обробити зображення")
            return store.add(stationId, FileTypes.withExtension(name, processed.extension), processed.mimeType, processed.bytes)
        }
        return store.add(stationId, name, mimeType, bytes)
    }

    private fun report(result: AddResult) {
        val message = when (result) {
            is AddResult.Added -> "Додано: ${result.attachment.displayName}"
            is AddResult.Rejected -> result.reason
        }
        local.update { it.copy(revision = it.revision + 1, message = message) }
    }
}
