package ua.kpi.practical_example_9.data.remote

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.repository.SampleLamps
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.brief

interface HubControl {
    val available: StateFlow<Boolean>
    fun setAvailable(value: Boolean)
}

class SimulatedLampRemoteDataSource(
    initial: List<Lamp> = SampleLamps.all,
    private val latencyMs: Long = 350,
    private val log: OperationLog? = null
) : LampRemoteDataSource, HubControl {

    private val mutex = Mutex()
    private var items: List<Lamp> = initial.mapIndexed { index, lamp -> lamp.copy(id = index + 1L) }
    private var nextId: Long = initial.size + 1L
    private val availableState = MutableStateFlow(true)

    override val available: StateFlow<Boolean> = availableState.asStateFlow()

    override fun setAvailable(value: Boolean) {
        availableState.value = value
    }

    override suspend fun fetchAll(): Outcome<List<Lamp>> = request("GET /lamps") { Outcome.Success(items) }

    override suspend fun create(lamp: Lamp): Outcome<Lamp> = request("POST /lamps") {
        val problem = validate(lamp)
        if (problem != null) {
            Outcome.Failure(AppError.Validation(problem))
        } else {
            val created = lamp.copy(id = nextId++)
            items = items + created
            Outcome.Success(created)
        }
    }

    override suspend fun update(lamp: Lamp): Outcome<Lamp> = request("PUT /lamps/${lamp.id}") {
        if (items.none { it.id == lamp.id }) {
            Outcome.Failure(AppError.NotFound("Світильник"))
        } else {
            items = items.map { if (it.id == lamp.id) lamp else it }
            Outcome.Success(lamp)
        }
    }

    override suspend fun delete(id: Long): Outcome<Unit> = request("DELETE /lamps/$id") {
        if (items.none { it.id == id }) {
            Outcome.Failure(AppError.NotFound("Світильник"))
        } else {
            items = items.filterNot { it.id == id }
            Outcome.Success(Unit)
        }
    }

    override suspend fun applyMode(mode: LightingMode): Outcome<List<Lamp>> =
        request("POST /modes/apply") {
            items = items.map { it.copy(mode = mode, brightnessPercent = mode.brightness, isOn = true) }
            Outcome.Success(items)
        }

    private fun validate(lamp: Lamp): String? = when {
        lamp.name.trim().length < 2 -> "Назва має містити щонайменше 2 символи"
        lamp.nominalPowerW <= 0.0 -> "Потужність має бути більшою за нуль"
        else -> null
    }

    private suspend fun <T> request(name: String, block: () -> Outcome<T>): Outcome<T> {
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
        log?.add("HUB", "$name → $text")
        return result
    }
}
