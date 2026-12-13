package ua.kpi.practical_example_7.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode

interface LampRepository {
    val lamps: Flow<List<Lamp>>
    suspend fun add(lamp: Lamp)
    suspend fun update(lamp: Lamp)
    suspend fun delete(id: Long)
    suspend fun applyMode(mode: LightingMode)
    suspend fun seedIfEmpty() {}
}

object SampleLamps {
    val all: List<Lamp> = listOf(
        Lamp(name = "Люстра", zone = "Вітальня", nominalPowerW = 60.0, brightnessPercent = 80, hoursPerDay = 6.0, mode = LightingMode.EVENING),
        Lamp(name = "Торшер", zone = "Вітальня", nominalPowerW = 15.0, brightnessPercent = 50, hoursPerDay = 5.0),
        Lamp(name = "Стельові споти", zone = "Кухня", nominalPowerW = 36.0, brightnessPercent = 70, hoursPerDay = 5.0),
        Lamp(name = "Нічник", zone = "Спальня", nominalPowerW = 5.0, brightnessPercent = 15, hoursPerDay = 9.0, mode = LightingMode.NIGHT),
        Lamp(name = "Світильник коридору", zone = "Коридор", nominalPowerW = 18.0, brightnessPercent = 60, hoursPerDay = 4.0, motionSensor = true),
        Lamp(name = "Ліхтар біля входу", zone = "Двір", nominalPowerW = 24.0, brightnessPercent = 100, hoursPerDay = 10.0, motionSensor = true, mode = LightingMode.NIGHT)
    )
}

class InMemoryLampRepository(initial: List<Lamp> = SampleLamps.all) : LampRepository {
    private val state = MutableStateFlow(initial.mapIndexed { index, lamp -> lamp.copy(id = index + 1L) })
    private var nextId = initial.size + 1L

    override val lamps: Flow<List<Lamp>> = state

    override suspend fun add(lamp: Lamp) {
        val id = nextId++
        state.update { it + lamp.copy(id = id) }
    }

    override suspend fun update(lamp: Lamp) {
        state.update { list -> list.map { if (it.id == lamp.id) lamp else it } }
    }

    override suspend fun delete(id: Long) {
        state.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun applyMode(mode: LightingMode) {
        state.update { list ->
            list.map { it.copy(mode = mode, brightnessPercent = mode.brightness, isOn = true) }
        }
    }
}
