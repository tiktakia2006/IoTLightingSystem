package ua.kpi.practical_example_9

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.data.local.InMemoryLampLocalDataSource
import ua.kpi.practical_example_9.data.remote.SimulatedLampRemoteDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.errorOrNull

class LightingRepositoryTest {

    private class Fixture(initialRemote: List<Lamp>? = null) {
        val log = OperationLog()
        val local = InMemoryLampLocalDataSource()
        val remote = if (initialRemote == null) {
            SimulatedLampRemoteDataSource(latencyMs = 0, log = log)
        } else {
            SimulatedLampRemoteDataSource(initialRemote, latencyMs = 0, log = log)
        }
        var now = 1_000L
        val repository = LightingRepositoryImpl(local, remote, log) { now }
    }

    private fun lamp(name: String = "Тест", power: Double = 10.0) =
        Lamp(name = name, zone = "Кухня", nominalPowerW = power, brightnessPercent = 50)

    @Test
    fun refresh_fillsCacheAndRemembersSyncTime(): Unit = runBlocking<Unit> {
        val f = Fixture()
        assertTrue(f.repository.lamps.first().isEmpty())

        val result = f.repository.refresh()

        assertEquals(Outcome.Success(Unit), result)
        assertEquals(6, f.repository.lamps.first().size)
        val state = f.repository.syncState.value
        assertEquals(1_000L, state.lastSyncedAt)
        assertFalse(state.isSyncing)
        assertNull(state.lastError)
        assertEquals(1_000L, f.local.lastSyncedAt())
    }

    @Test
    fun refresh_whenHubIsDown_keepsCachedDataAndReportsError(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        f.remote.setAvailable(false)
        f.now = 5_000L

        val result = f.repository.refresh()

        assertEquals(AppError.NoConnection, result.errorOrNull())
        assertEquals(6, f.repository.lamps.first().size)
        val state = f.repository.syncState.value
        assertEquals(1_000L, state.lastSyncedAt)
        assertEquals(AppError.NoConnection, state.lastError)
        assertTrue(state.isShowingCachedData)
    }

    @Test
    fun refresh_afterRecovery_clearsTheError(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.remote.setAvailable(false)
        f.repository.refresh()
        f.remote.setAvailable(true)

        f.repository.refresh()

        assertNull(f.repository.syncState.value.lastError)
        assertEquals(6, f.repository.lamps.first().size)
    }

    @Test
    fun add_storesRemoteCopyWithServerId(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()

        val result = f.repository.add(lamp("Бра"))

        val created = (result as Outcome.Success).value
        assertEquals(7L, created.id)
        assertNotNull(f.repository.lamps.first().firstOrNull { it.id == 7L })
    }

    @Test
    fun add_withInvalidData_returnsValidationAndDoesNotTouchCache(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()

        val result = f.repository.add(lamp(name = "A"))

        assertTrue(result.errorOrNull() is AppError.Validation)
        assertEquals(6, f.repository.lamps.first().size)
    }

    @Test
    fun add_whenHubIsDown_failsWithoutLocalChanges(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        f.remote.setAvailable(false)

        val result = f.repository.add(lamp())

        assertEquals(AppError.NoConnection, result.errorOrNull())
        assertEquals(6, f.repository.lamps.first().size)
    }

    @Test
    fun update_isAppliedAndConfirmedByHub(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        val target = f.repository.lamps.first().first()

        f.repository.update(target.copy(isOn = !target.isOn, brightnessPercent = 33))

        val stored = f.local.getById(target.id)!!
        assertEquals(!target.isOn, stored.isOn)
        assertEquals(33, stored.brightnessPercent)
    }

    @Test
    fun update_whenHubIsDown_rollsBackToPreviousValue(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        val target = f.repository.lamps.first().first()
        f.remote.setAvailable(false)

        val result = f.repository.update(target.copy(brightnessPercent = 5))

        assertEquals(AppError.NoConnection, result.errorOrNull())
        assertEquals(target, f.local.getById(target.id))
    }

    @Test
    fun update_ofLampMissingOnHub_removesItFromCache(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        val ghost = f.repository.lamps.first().first().copy(id = 99)
        f.local.upsert(ghost)

        val result = f.repository.update(ghost.copy(isOn = false))

        assertTrue(result.errorOrNull() is AppError.NotFound)
        assertNull(f.local.getById(99))
    }

    @Test
    fun delete_removesFromHubAndCache(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()

        val result = f.repository.delete(1)

        assertEquals(Outcome.Success(Unit), result)
        assertNull(f.local.getById(1))
        val again = f.repository.delete(1)
        assertEquals(Outcome.Success(Unit), again)
    }

    @Test
    fun delete_whenHubIsDown_keepsTheLamp(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        f.remote.setAvailable(false)

        val result = f.repository.delete(1)

        assertEquals(AppError.NoConnection, result.errorOrNull())
        assertNotNull(f.local.getById(1))
    }

    @Test
    fun applyMode_updatesEveryLamp(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()

        f.repository.applyMode(LightingMode.NIGHT)

        val list = f.repository.lamps.first()
        assertTrue(list.all { it.mode == LightingMode.NIGHT && it.brightnessPercent == 15 && it.isOn })
    }

    @Test
    fun inMemoryLocalSource_keepsZoneAndNameOrder(): Unit = runBlocking<Unit> {
        val local = InMemoryLampLocalDataSource()
        local.replaceAll(
            listOf(
                Lamp(id = 1, name = "Б", zone = "Кухня", nominalPowerW = 1.0, brightnessPercent = 1),
                Lamp(id = 2, name = "А", zone = "Кухня", nominalPowerW = 1.0, brightnessPercent = 1),
                Lamp(id = 3, name = "В", zone = "Двір", nominalPowerW = 1.0, brightnessPercent = 1)
            )
        )
        assertEquals(listOf(3L, 2L, 1L), local.observeAll().first().map { it.id })
    }

    @Test
    fun clearLocal_emptiesCacheAndResetsSyncState(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()

        f.repository.clearLocal()

        assertTrue(f.repository.lamps.first().isEmpty())
        assertNull(f.repository.syncState.value.lastSyncedAt)
        assertNull(f.repository.syncState.value.lastError)
    }

    @Test
    fun log_recordsRepositoryAndHubSteps(): Unit = runBlocking<Unit> {
        val f = Fixture()
        f.repository.refresh()
        val tags = f.log.entries.value.map { it.tag }.toSet()
        assertTrue("HUB" in tags)
        assertTrue("REPO" in tags)
    }
}
