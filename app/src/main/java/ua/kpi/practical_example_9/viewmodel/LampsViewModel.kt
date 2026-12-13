package ua.kpi.practical_example_9.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.remote.HubControl
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.LightingRepository
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.SyncState
import ua.kpi.practical_example_9.domain.brief

data class UiEvent(
    val id: Long,
    val text: String? = null,
    val error: AppError? = null,
    val operation: String? = null
) {
    val isError: Boolean
        get() = error != null

    fun defaultText(): String = text ?: "${operation.orEmpty()}: ${error?.brief().orEmpty()}".trim()
}

private class PendingAction(
    val operation: String,
    val successText: String?,
    val action: suspend () -> Outcome<*>
)

class LampsViewModel(
    private val repository: LightingRepository,
    val log: OperationLog = OperationLog(),
    val hub: HubControl? = null,
    autoRefresh: Boolean = true
) : ViewModel() {

    val lamps: StateFlow<List<Lamp>> = repository.lamps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncState: StateFlow<SyncState> = repository.syncState

    val hubAvailable: StateFlow<Boolean> = hub?.available ?: MutableStateFlow(true)

    private val busyCount = MutableStateFlow(0)
    val busy: StateFlow<Boolean> = busyCount
        .map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val eventState = MutableStateFlow<UiEvent?>(null)
    val event: StateFlow<UiEvent?> = eventState.asStateFlow()

    private var failedAction: PendingAction? = null
    private var eventCounter = 0L

    init {
        if (autoRefresh) refresh()
    }

    fun refresh() {
        execute("Оновлення списку") { repository.refresh() }
    }

    fun toggle(lamp: Lamp) {
        execute("Перемикання «${lamp.name}»") { repository.update(lamp.copy(isOn = !lamp.isOn)) }
    }

    fun setBrightness(lamp: Lamp, value: Int) {
        execute("Яскравість «${lamp.name}»") {
            repository.update(lamp.copy(brightnessPercent = value.coerceIn(0, 100)))
        }
    }

    fun add(lamp: Lamp) {
        execute("Додавання «${lamp.name}»", "Світильник «${lamp.name}» додано") { repository.add(lamp) }
    }

    fun delete(lamp: Lamp) {
        execute("Видалення «${lamp.name}»", "Світильник «${lamp.name}» видалено") {
            repository.delete(lamp.id)
        }
    }

    fun applyMode(mode: LightingMode) {
        execute("Режим «${mode.title}»", "Режим «${mode.title}» застосовано") {
            repository.applyMode(mode)
        }
    }

    fun retryLast() {
        val pending = failedAction ?: return
        execute(pending.operation, pending.successText, pending.action)
    }

    fun eventShown(id: Long) {
        eventState.update { if (it?.id == id) null else it }
    }

    fun clearLocalData() {
        viewModelScope.launch { repository.clearLocal() }
    }

    fun setHubAvailable(value: Boolean) {
        hub?.setAvailable(value)
    }

    private fun execute(
        operation: String,
        successText: String? = null,
        action: suspend () -> Outcome<*>
    ) {
        viewModelScope.launch {
            busyCount.update { it + 1 }
            try {
                when (val result = action()) {
                    is Outcome.Success -> {
                        failedAction = null
                        if (successText != null) publish(UiEvent(nextEventId(), text = successText))
                    }
                    is Outcome.Failure -> {
                        failedAction = PendingAction(operation, successText, action)
                        publish(UiEvent(nextEventId(), error = result.error, operation = operation))
                    }
                }
            } finally {
                busyCount.update { it - 1 }
            }
        }
    }

    private fun publish(event: UiEvent) {
        eventState.value = event
    }

    private fun nextEventId(): Long = ++eventCounter
}

class LampsViewModelFactory(private val builder: () -> LampsViewModel) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
}
