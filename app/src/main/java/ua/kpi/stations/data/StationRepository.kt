package ua.kpi.stations.data

import kotlin.random.Random
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.remote.HubControl
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.NewStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.stationCode

interface StationRepository {
    val stations: StateFlow<List<LightingStation>>

    suspend fun refresh(): Outcome<Unit>
    suspend fun add(draft: NewStation): Outcome<LightingStation>
    suspend fun remove(id: Long): Outcome<Unit>
    suspend fun setStatus(id: Long, status: StationStatus): Outcome<LightingStation>
    suspend fun setMode(id: Long, mode: LightingMode): Outcome<LightingStation>
}

class SimulatedStationRepository(
    seed: List<LightingStation> = SampleStations.all,
    private val latencyMs: Long = 250,
    private val log: OperationLog? = null,
    private val random: Random = Random(13),
    private val persistence: StationPersistence? = null
) : StationRepository, HubControl {

    private val mutex = Mutex()
    private val restored: StoredStations? = persistence?.load()
    private val state = MutableStateFlow(restored?.stations ?: seed)
    private val availableState = MutableStateFlow(true)
    private val minimumNextId: Long = (state.value.maxOfOrNull { it.id } ?: 0L)
        .let { maximumId -> if (maximumId == Long.MAX_VALUE) Long.MAX_VALUE else maximumId + 1L }
    private var nextId: Long = maxOf(restored?.nextId ?: 1L, minimumNextId)

    override val stations: StateFlow<List<LightingStation>> = state.asStateFlow()
    override val available: StateFlow<Boolean> = availableState.asStateFlow()

    override fun setAvailable(value: Boolean) {
        availableState.value = value
    }

    override suspend fun refresh(): Outcome<Unit> = request("GET /stations") {

        state.value = state.value.map { station ->
            if (station.status == StationStatus.ONLINE) {
                station.copy(
                    loadPercent = (station.loadPercent + random.nextInt(-6, 7)).coerceIn(5, 100),
                    lastSeenMinutesAgo = 0
                )
            } else {
                station.copy(lastSeenMinutesAgo = station.lastSeenMinutesAgo + 1)
            }
        }
        Outcome.Success(Unit)
    }

    override suspend fun add(draft: NewStation): Outcome<LightingStation> = request("POST /stations") {
        val problem = validate(draft)
        if (problem != null) {
            Outcome.Failure(AppError.Validation(problem))
        } else if (nextId == Long.MAX_VALUE) {
            Outcome.Failure(AppError.Unknown("Вичерпано доступні ідентифікатори станцій"))
        } else {
            val id = nextId
            val created = LightingStation(
                id = id,
                code = stationCode(id),
                name = draft.name.trim(),
                district = draft.district.trim(),
                address = "${draft.district.trim()} район",
                type = draft.type,
                status = StationStatus.ONLINE,
                location = draft.location,
                lampCount = draft.lampCount,
                ratedPowerKw = draft.ratedPowerKw,
                loadPercent = LightingMode.EVENING.brightness,
                mode = LightingMode.EVENING,
                lastSeenMinutesAgo = 0
            )
            val updated = state.value + created
            val candidateNextId = id + 1L
            if (commit(updated, candidateNextId)) {
                Outcome.Success(created)
            } else {
                storageFailure()
            }
        }
    }

    override suspend fun remove(id: Long): Outcome<Unit> = request("DELETE /stations/$id") {
        if (state.value.none { it.id == id }) {
            Outcome.Failure(AppError.NotFound("Станцію"))
        } else {
            val updated = state.value.filterNot { it.id == id }
            if (commit(updated, nextId)) {
                Outcome.Success(Unit)
            } else {
                storageFailure()
            }
        }
    }

    override suspend fun setStatus(id: Long, status: StationStatus): Outcome<LightingStation> =
        modify("PATCH /stations/$id/status", id) { station ->
            station.copy(
                status = status,
                lastSeenMinutesAgo = if (status == StationStatus.ONLINE) 0 else station.lastSeenMinutesAgo
            )
        }

    override suspend fun setMode(id: Long, mode: LightingMode): Outcome<LightingStation> =
        modify("PATCH /stations/$id/mode", id) { station ->
            station.copy(mode = mode, loadPercent = mode.brightness)
        }

    private suspend fun modify(
        name: String,
        id: Long,
        change: (LightingStation) -> LightingStation
    ): Outcome<LightingStation> = request(name) {
        val current = state.value.firstOrNull { it.id == id }
        if (current == null) {
            Outcome.Failure(AppError.NotFound("Станцію"))
        } else {
            val updatedStation = change(current)
            val updated = state.value.map { if (it.id == id) updatedStation else it }
            if (commit(updated, nextId)) {
                Outcome.Success(updatedStation)
            } else {
                storageFailure()
            }
        }
    }

    private fun validate(draft: NewStation): String? = when {
        draft.name.trim().length < 2 -> "Назва має містити щонайменше 2 символи"
        draft.district.isBlank() -> "Вкажіть район станції"
        draft.lampCount <= 0 -> "Кількість світильників має бути більшою за нуль"
        !draft.location.latitude.isFinite() || draft.location.latitude !in -90.0..90.0 ->
            "Широта має бути в діапазоні від -90 до 90"
        !draft.location.longitude.isFinite() || draft.location.longitude !in -180.0..180.0 ->
            "Довгота має бути в діапазоні від -180 до 180"
        !draft.ratedPowerKw.isFinite() || draft.ratedPowerKw <= 0.0 ->
            "Потужність має бути коректним числом, більшим за нуль"
        else -> null
    }

    private suspend fun commit(stations: List<LightingStation>, candidateNextId: Long): Boolean =
        withContext(NonCancellable) {
            val target = persistence
            val saved = if (target == null) {
                true
            } else {
                try {
                    withContext(Dispatchers.IO) {
                        target.save(StoredStations(stations.toList(), candidateNextId))
                    }
                } catch (_: Exception) {
                    false
                }
            }
            if (saved) {
                state.value = stations
                nextId = candidateNextId
            } else {
                log?.add("STATIONS", "Не вдалося зберегти список станцій")
            }
            saved
        }

    private fun storageFailure(): Outcome.Failure =
        Outcome.Failure(AppError.Unknown("Не вдалося зберегти зміни станцій. Перевірте вільне місце та доступ до сховища."))

    private suspend fun <T> request(name: String, block: suspend () -> Outcome<T>): Outcome<T> {
        if (latencyMs > 0) delay(latencyMs)
        val result: Outcome<T> = if (!availableState.value) {
            Outcome.Failure(AppError.NoConnection)
        } else {
            mutex.withLock { block() }
        }
        val text = when (result) {
            is Outcome.Success -> "ok"
            is Outcome.Failure -> result.error.brief()
        }
        log?.add("STATIONS", "$name → $text")
        return result
    }
}
