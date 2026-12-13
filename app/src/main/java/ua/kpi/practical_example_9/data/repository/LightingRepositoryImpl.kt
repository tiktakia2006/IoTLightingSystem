package ua.kpi.practical_example_9.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.local.LampLocalDataSource
import ua.kpi.practical_example_9.data.remote.LampRemoteDataSource
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.LightingRepository
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.SyncState
import ua.kpi.practical_example_9.domain.brief

class LightingRepositoryImpl(
    private val local: LampLocalDataSource,
    private val remote: LampRemoteDataSource,
    private val log: OperationLog? = null,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : LightingRepository {

    private val state = MutableStateFlow(SyncState())

    override val lamps: Flow<List<Lamp>> = local.observeAll()
    override val syncState: StateFlow<SyncState> = state.asStateFlow()

    override suspend fun refresh(): Outcome<Unit> {
        val previous = state.value.lastSyncedAt ?: local.lastSyncedAt()
        state.update { it.copy(isSyncing = true, lastSyncedAt = previous) }
        return when (val result = remote.fetchAll()) {
            is Outcome.Success -> {
                val now = clock()
                local.replaceAll(result.value)
                local.saveLastSyncedAt(now)
                log?.add("REPO", "кеш оновлено: ${result.value.size} шт.")
                state.value = SyncState(isSyncing = false, lastSyncedAt = now, lastError = null)
                Outcome.Success(Unit)
            }
            is Outcome.Failure -> {
                log?.add("REPO", "лишаємо кеш: ${result.error.brief()}")
                state.update { it.copy(isSyncing = false, lastError = result.error) }
                result
            }
        }
    }

    override suspend fun add(lamp: Lamp): Outcome<Lamp> =
        when (val result = remote.create(lamp)) {
            is Outcome.Success -> {
                local.upsert(result.value)
                log?.add("REPO", "додано в кеш: ${result.value.name} (#${result.value.id})")
                result
            }
            is Outcome.Failure -> result
        }

    override suspend fun update(lamp: Lamp): Outcome<Lamp> {
        val previous = local.getById(lamp.id)
        local.upsert(lamp)
        return when (val result = remote.update(lamp)) {
            is Outcome.Success -> {
                local.upsert(result.value)
                result
            }
            is Outcome.Failure -> {
                if (result.error is AppError.NotFound) {
                    local.delete(lamp.id)
                } else if (previous != null) {
                    local.upsert(previous)
                }
                log?.add("REPO", "відкат змін «${lamp.name}»: ${result.error.brief()}")
                result
            }
        }
    }

    override suspend fun delete(id: Long): Outcome<Unit> =
        when (val result = remote.delete(id)) {
            is Outcome.Success -> {
                local.delete(id)
                result
            }
            is Outcome.Failure -> {
                if (result.error is AppError.NotFound) {
                    local.delete(id)
                    Outcome.Success(Unit)
                } else {
                    result
                }
            }
        }

    override suspend fun applyMode(mode: LightingMode): Outcome<Unit> =
        when (val result = remote.applyMode(mode)) {
            is Outcome.Success -> {
                local.replaceAll(result.value)
                log?.add("REPO", "режим ${mode.title}: кеш оновлено")
                Outcome.Success(Unit)
            }
            is Outcome.Failure -> result
        }

    override suspend fun clearLocal() {
        local.clear()
        state.value = SyncState()
        log?.add("REPO", "локальний кеш очищено")
    }
}
