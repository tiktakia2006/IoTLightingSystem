package ua.kpi.stations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Test
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.AppError
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.valueOrNull
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.data.StationPersistence
import ua.kpi.stations.data.StoredStations
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.NewStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

class StationRepositoryTest {

    private fun repository(log: OperationLog? = null) = SimulatedStationRepository(latencyMs = 0, log = log)

    private fun draft(name: String = "Нова станція", lamps: Int = 10, power: Double = 2.5) = NewStation(
        name = name,
        district = "Подільський",
        type = StationType.STREET,
        lampCount = lamps,
        ratedPowerKw = power,
        location = GeoPoint(50.46, 30.52)
    )

    @Test
    fun addCreatesStationWithNextIdAndCode(): Unit = runBlocking {
        val repository = repository()
        val created = repository.add(draft("  Нова  ")).valueOrNull()
        assertNotNull(created)
        assertEquals(28L, created!!.id)
        assertEquals("ШК-28", created.code)
        assertEquals("Нова", created.name)
        assertEquals(StationStatus.ONLINE, created.status)
        assertEquals(LightingMode.EVENING.brightness, created.loadPercent)
        assertEquals(28, repository.stations.value.size)
    }

    @Test
    fun addRejectsInvalidDrafts(): Unit = runBlocking {
        val repository = repository()
        val shortName = repository.add(draft(name = "A"))
        val noLamps = repository.add(draft(lamps = 0))
        val noPower = repository.add(draft(power = 0.0))
        for (result in listOf(shortName, noLamps, noPower)) {
            assertTrue(result is Outcome.Failure)
            assertTrue((result as Outcome.Failure).error is AppError.Validation)
        }
        assertEquals(27, repository.stations.value.size)
    }

    @Test
    fun removeDeletesExistingAndReportsMissing(): Unit = runBlocking {
        val repository = repository()
        assertTrue(repository.remove(1L) is Outcome.Success)
        assertEquals(26, repository.stations.value.size)
        val missing = repository.remove(1L)
        assertTrue(missing is Outcome.Failure)
        assertTrue((missing as Outcome.Failure).error is AppError.NotFound)
    }

    @Test
    fun setStatusUpdatesOnlyTheTargetStation(): Unit = runBlocking {
        val repository = repository()
        val updated = repository.setStatus(1L, StationStatus.MAINTENANCE).valueOrNull()
        assertEquals(StationStatus.MAINTENANCE, updated?.status)
        assertEquals(StationStatus.MAINTENANCE, repository.stations.value.first { it.id == 1L }.status)
        assertEquals(StationStatus.ONLINE, repository.stations.value.first { it.id == 2L }.status)
    }

    @Test
    fun setModeAdjustsBrightnessAndPower(): Unit = runBlocking {
        val repository = repository()
        val updated = repository.setMode(1L, LightingMode.NIGHT).valueOrNull()
        assertEquals(LightingMode.NIGHT, updated?.mode)
        assertEquals(15, updated?.loadPercent)
        assertEquals(1.92, updated!!.currentPowerKw, 1e-9)
    }

    @Test
    fun operationsOnUnknownStationFail(): Unit = runBlocking {
        val repository = repository()
        assertTrue((repository.setMode(999L, LightingMode.DAY) as Outcome.Failure).error is AppError.NotFound)
        assertTrue((repository.setStatus(999L, StationStatus.ONLINE) as Outcome.Failure).error is AppError.NotFound)
    }

    @Test
    fun unavailableHubFailsEveryRequest(): Unit = runBlocking {
        val repository = repository()
        repository.setAvailable(false)
        val result = repository.refresh()
        assertEquals(AppError.NoConnection, (result as Outcome.Failure).error)
        assertEquals(AppError.NoConnection, (repository.add(draft()) as Outcome.Failure).error)
        assertEquals(27, repository.stations.value.size)
        repository.setAvailable(true)
        assertTrue(repository.refresh() is Outcome.Success)
    }

    @Test
    fun refreshJittersOnlineLoadAndAgesSilentStations(): Unit = runBlocking {
        val repository = repository()
        repository.refresh()
        val stations = repository.stations.value
        assertTrue(stations.filter { it.status == StationStatus.ONLINE }.all { it.loadPercent in 5..100 && it.lastSeenMinutesAgo == 0 })
        assertEquals(191, stations.first { it.id == 15L }.lastSeenMinutesAgo)
    }

    @Test
    fun refreshIsDeterministicForTheSameSeed(): Unit = runBlocking {
        val first = repository()
        val second = repository()
        first.refresh()
        second.refresh()
        assertEquals(first.stations.value, second.stations.value)
    }

    @Test
    fun failedPersistenceDoesNotPublishAddedStationOrConsumeId(): Unit = runBlocking {
        var allowSave = false
        val persistence = object : StationPersistence {
            var stored: StoredStations? = null
            override fun load(): StoredStations? = stored
            override fun save(data: StoredStations): Boolean {
                if (!allowSave) return false
                stored = data
                return true
            }
        }
        val repository = SimulatedStationRepository(latencyMs = 0, persistence = persistence)
        val original = repository.stations.value

        val failed = repository.add(draft("Не збережеться"))
        assertTrue(failed is Outcome.Failure)
        assertEquals(original, repository.stations.value)

        allowSave = true
        val created = repository.add(draft("Збережеться")).valueOrNull()
        assertNotNull(created)
        assertEquals(28L, created!!.id)
        assertEquals(28, repository.stations.value.size)
        assertEquals(29L, persistence.stored?.nextId)
    }

    @Test
    fun persistenceCommitKeepsMemoryConsistentWhenCallerIsCancelled(): Unit = runBlocking {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val persistence = object : StationPersistence {
            var stored: StoredStations? = null
            override fun load(): StoredStations? = stored
            override fun save(data: StoredStations): Boolean {
                started.countDown()
                if (!release.await(5, TimeUnit.SECONDS)) return false
                stored = data
                return true
            }
        }
        val repository = SimulatedStationRepository(seed = emptyList(), latencyMs = 0, persistence = persistence)
        val operation = launch(Dispatchers.Default) { repository.add(draft()) }

        assertTrue(started.await(5, TimeUnit.SECONDS))
        operation.cancel()
        release.countDown()
        operation.cancelAndJoin()

        assertEquals(1, repository.stations.value.size)
        assertEquals(repository.stations.value, persistence.stored?.stations)
        assertEquals(2L, persistence.stored?.nextId)
    }

    @Test
    fun failedPersistenceRollsBackRemoveAndModeChanges(): Unit = runBlocking {
        val persistence = object : StationPersistence {
            override fun load(): StoredStations? = null
            override fun save(data: StoredStations): Boolean = false
        }
        val repository = SimulatedStationRepository(latencyMs = 0, persistence = persistence)
        val original = repository.stations.value

        assertTrue(repository.remove(1L) is Outcome.Failure)
        assertTrue(repository.setMode(1L, LightingMode.NIGHT) is Outcome.Failure)
        assertEquals(original, repository.stations.value)
    }

    @Test
    fun everyRequestIsLogged(): Unit = runBlocking {
        val log = OperationLog()
        val repository = repository(log)
        repository.refresh()
        repository.remove(1L)
        assertEquals(2, log.entries.value.size)
        assertTrue(log.entries.value.first().text.startsWith("DELETE /stations/1"))
    }
    @Test
    fun addAcceptsCoordinatesAtTheGeographicBoundaries(): Unit = runBlocking {
        val repository = repository()
        val result = repository.add(draft().copy(location = GeoPoint(90.0, -180.0)))

        assertTrue(result is Outcome.Success)
        assertEquals(90.0, repository.stations.value.last().location.latitude, 0.0)
        assertEquals(-180.0, repository.stations.value.last().location.longitude, 0.0)
    }

}
