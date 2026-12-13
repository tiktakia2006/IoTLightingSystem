package ua.kpi.practical_example_7

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_7.model.EnergySettings
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LampEnergy
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_7.model.LightingUiState
import ua.kpi.practical_example_7.repository.InMemoryLampRepository
import ua.kpi.practical_example_7.util.fmt

class LightingModelTest {

    private fun lamp(power: Double, brightness: Int, on: Boolean = true) =
        Lamp(name = "Тест", zone = "Кімната", nominalPowerW = power, brightnessPercent = brightness, isOn = on)

    @Test
    fun lampPower_followsBrightnessAndSwitch() {
        assertEquals(30.0, lamp(60.0, 50).currentPowerW, 0.001)
        assertEquals(60.0, lamp(60.0, 250).currentPowerW, 0.001)
        assertEquals(0.0, lamp(60.0, 50, on = false).currentPowerW, 0.001)
    }

    @Test
    fun modes_haveTheBrightnessFromTheReport() {
        assertEquals(30, LightingMode.DAY.brightness)
        assertEquals(80, LightingMode.EVENING.brightness)
        assertEquals(15, LightingMode.NIGHT.brightness)
    }

    @Test
    fun uiState_summarisesLampsAndEnergy() {
        val on = lamp(60.0, 50)
        val off = lamp(10.0, 100, on = false)
        val state = LightingUiState(
            lamps = listOf(on, off),
            settings = EnergySettings(),
            items = listOf(LampEnergy(on, 0.2, 0.05, 1.0), LampEnergy(off, 0.0, 0.0, 0.5))
        )
        assertEquals(1, state.activeCount)
        assertEquals(30.0, state.powerW, 0.001)
        assertEquals(0.2, state.energyKwh, 0.0001)
        assertEquals(0.05, state.savingsKwh, 0.0001)
        assertEquals(1.5, state.cost, 0.0001)
    }

    @Test
    fun repository_startsWithSixSampleLampsWithIds(): Unit = runBlocking<Unit> {
        val list = InMemoryLampRepository().lamps.first()
        assertEquals(6, list.size)
        assertEquals((1L..6L).toList(), list.map { it.id })
    }

    @Test
    fun repository_addUpdateDelete(): Unit = runBlocking<Unit> {
        val repo = InMemoryLampRepository()
        repo.add(lamp(20.0, 40))
        var list = repo.lamps.first()
        assertEquals(7, list.size)
        assertEquals(7L, list.last().id)

        repo.update(list.last().copy(isOn = false))
        assertFalse(repo.lamps.first().last().isOn)

        repo.delete(7L)
        list = repo.lamps.first()
        assertEquals(6, list.size)
        assertTrue(list.none { it.id == 7L })
    }

    @Test
    fun repository_applyModeSetsBrightnessAndTurnsEverythingOn(): Unit = runBlocking<Unit> {
        val repo = InMemoryLampRepository(listOf(lamp(60.0, 90, on = false), lamp(10.0, 10)))
        repo.applyMode(LightingMode.NIGHT)
        val list = repo.lamps.first()
        assertTrue(list.all { it.isOn })
        assertTrue(list.all { it.brightnessPercent == 15 })
        assertTrue(list.all { it.mode == LightingMode.NIGHT })
    }

    @Test
    fun fmt_roundsHalfUpWithGivenDigits() {
        assertEquals("12,3", 12.345.fmt(1))
        assertEquals("0,070", 0.07.fmt(3))
        assertEquals("116,3", 116.25.fmt(1))
        assertEquals("2,47", 2.4690096.fmt(2))
    }
}
