package ua.kpi.practical_example_9.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.practical_example_7.model.Lamp

interface LampLocalDataSource {
    fun observeAll(): Flow<List<Lamp>>
    suspend fun getById(id: Long): Lamp?
    suspend fun upsert(lamp: Lamp)
    suspend fun replaceAll(lamps: List<Lamp>)
    suspend fun delete(id: Long)
    suspend fun clear()
    suspend fun lastSyncedAt(): Long?
    suspend fun saveLastSyncedAt(time: Long)
}

private val lampOrder = compareBy<Lamp>({ it.zone }, { it.name })

class InMemoryLampLocalDataSource(initial: List<Lamp> = emptyList()) : LampLocalDataSource {
    private val state = MutableStateFlow(initial.sortedWith(lampOrder))
    private var syncedAt: Long? = null

    override fun observeAll(): Flow<List<Lamp>> = state

    override suspend fun getById(id: Long): Lamp? = state.value.firstOrNull { it.id == id }

    override suspend fun upsert(lamp: Lamp) {
        state.update { list -> (list.filterNot { it.id == lamp.id } + lamp).sortedWith(lampOrder) }
    }

    override suspend fun replaceAll(lamps: List<Lamp>) {
        state.value = lamps.sortedWith(lampOrder)
    }

    override suspend fun delete(id: Long) {
        state.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun clear() {
        state.value = emptyList()
    }

    override suspend fun lastSyncedAt(): Long? = syncedAt

    override suspend fun saveLastSyncedAt(time: Long) {
        syncedAt = time
    }
}
