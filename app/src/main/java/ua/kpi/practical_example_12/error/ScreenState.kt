package ua.kpi.practical_example_12.error

import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.SyncState

sealed interface ScreenState {
    data object Loading : ScreenState
    data object Empty : ScreenState
    data class Content(val staleBecause: AppError?) : ScreenState
    data class Failed(val error: AppError) : ScreenState
}

fun screenStateOf(lamps: List<Lamp>, sync: SyncState): ScreenState {
    val error = sync.lastError
    return when {
        lamps.isNotEmpty() -> ScreenState.Content(error)
        sync.isSyncing -> ScreenState.Loading
        error != null -> ScreenState.Failed(error)
        sync.lastSyncedAt == null -> ScreenState.Loading
        else -> ScreenState.Empty
    }
}

fun effectiveOnline(deviceOnline: Boolean, simulatedMode: NetworkMode?): Boolean =
    deviceOnline && simulatedMode != NetworkMode.OFFLINE
