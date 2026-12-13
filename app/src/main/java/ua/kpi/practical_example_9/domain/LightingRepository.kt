package ua.kpi.practical_example_9.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode

data class SyncState(
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long? = null,
    val lastError: AppError? = null
) {
    val isShowingCachedData: Boolean
        get() = lastError != null
}

interface LightingRepository {
    val lamps: Flow<List<Lamp>>
    val syncState: StateFlow<SyncState>

    suspend fun refresh(): Outcome<Unit>
    suspend fun add(lamp: Lamp): Outcome<Lamp>
    suspend fun update(lamp: Lamp): Outcome<Lamp>
    suspend fun delete(id: Long): Outcome<Unit>
    suspend fun applyMode(mode: LightingMode): Outcome<Unit>
    suspend fun clearLocal()
}
