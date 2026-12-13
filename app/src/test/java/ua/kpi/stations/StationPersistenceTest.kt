package ua.kpi.stations

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.practical_example_9.domain.valueOrNull
import ua.kpi.stations.data.FileStationPersistence
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.data.StoredStations
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.NewStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType

class StationPersistenceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun file() = File(folder.root, "stations.tsv")

    private fun repository(persistence: FileStationPersistence) =
        SimulatedStationRepository(latencyMs = 0, persistence = persistence)

    private fun draft(name: String) = NewStation(
        name = name,
        district = "Подільський",
        type = StationType.PARK,
        lampCount = 12,
        ratedPowerKw = 3.5,
        location = GeoPoint(50.46, 30.52)
    )

    @Test
    fun missingFileGivesNothing() {
        assertNull(FileStationPersistence(file()).load())
    }

    @Test
    fun verySmallFloatingPointValuesSurviveARoundTripExactly() {
        val persistence = FileStationPersistence(file())
        val precise = SampleStations.all.first().copy(ratedPowerKw = 0.00000000123)

        assertTrue(persistence.save(StoredStations(listOf(precise), precise.id + 1L)))

        assertEquals(precise.ratedPowerKw, persistence.load()!!.stations.single().ratedPowerKw, 0.0)
    }

    @Test
    fun failedAtomicReplacementDoesNotModifyAnExistingDirectory() {
        val destination = File(folder.root, "stations-target")
        assertTrue(destination.mkdirs())
        val sentinel = File(destination, "keep.txt").apply { writeText("original") }
        val persistence = FileStationPersistence(destination)

        assertFalse(persistence.save(StoredStations(SampleStations.all, 99L)))

        assertTrue(sentinel.isFile)
        assertEquals("original", sentinel.readText())
    }

    @Test
    fun savedStationsAreReadBackUnchanged() {
        val persistence = FileStationPersistence(file())
        assertTrue(persistence.save(StoredStations(SampleStations.all, 99L)))
        val loaded = persistence.load()
        assertNotNull(loaded)
        assertEquals(99L, loaded!!.nextId)
        assertEquals(SampleStations.all.size, loaded.stations.size)
        SampleStations.all.zip(loaded.stations).forEach { (expected, actual) ->
            assertEquals(expected.id, actual.id)
            assertEquals(expected.name, actual.name)
            assertEquals(expected.type, actual.type)
            assertEquals(expected.status, actual.status)
            assertEquals(expected.mode, actual.mode)
            assertEquals(expected.location.latitude, actual.location.latitude, 1e-7)
            assertEquals(expected.location.longitude, actual.location.longitude, 1e-7)
            assertEquals(expected.ratedPowerKw, actual.ratedPowerKw, 1e-7)
        }
    }

    @Test
    fun tabsAndNewlinesInNamesSurvive() {
        val persistence = FileStationPersistence(file())
        val tricky = SampleStations.all.first().copy(name = "A\tB\nC\\D")
        persistence.save(StoredStations(listOf(tricky), 5L))
        assertEquals("A\tB\nC\\D", persistence.load()!!.stations.single().name)
    }

    @Test
    fun corruptedFileIsPreservedBeforeItCanBeReplaced() {
        val original = "not a station file"
        file().writeText(original)

        assertNull(FileStationPersistence(file()).load())

        val backups = folder.root.listFiles { _, name -> name.startsWith(".stations.tsv.corrupt.") }.orEmpty()
        assertEquals(1, backups.size)
        assertEquals(original, backups.single().readText())
        assertFalse(file().exists())
        val persistence = FileStationPersistence(file())
        assertTrue(persistence.save(StoredStations(SampleStations.all, 99L)))
        assertNotNull(persistence.load())
    }

    @Test
    fun fileCorruptedAfterLoadIsPreservedBeforeTheNextSave() {
        val persistence = FileStationPersistence(file())
        assertTrue(persistence.save(StoredStations(SampleStations.all, 99L)))
        assertNotNull(persistence.load())
        val damaged = "stations-v1\t1\nbroken"
        file().writeText(damaged)

        assertTrue(persistence.save(StoredStations(SampleStations.all, 99L)))

        val backups = folder.root.listFiles { _, name -> name.startsWith(".stations.tsv.corrupt.") }.orEmpty()
        assertEquals(1, backups.size)
        assertEquals(damaged, backups.single().readText())
        assertNotNull(persistence.load())
    }

    @Test
    fun directoryAtPersistencePathIsPreservedBeforeRecovery() {
        val directory = file()
        assertTrue(directory.mkdirs())
        File(directory, "keep.txt").writeText("original")
        val persistence = FileStationPersistence(directory)

        assertNull(persistence.load())

        val backups = folder.root.listFiles { _, name -> name.startsWith(".stations.tsv.corrupt.") }.orEmpty()
        assertEquals(1, backups.size)
        assertEquals("original", File(backups.single(), "keep.txt").readText())
        assertTrue(persistence.save(StoredStations(SampleStations.all, 99L)))
        assertTrue(directory.isFile)
    }

    @Test
    fun addedStationsSurviveARestart(): Unit = runBlocking {
        val persistence = FileStationPersistence(file())
        val first = repository(persistence)
        val created = first.add(draft("Нова алея")).valueOrNull()!!

        val second = repository(persistence)
        assertEquals(SampleStations.all.size + 1, second.stations.value.size)
        assertEquals("Нова алея", second.stations.value.first { it.id == created.id }.name)
    }

    @Test
    fun removedIdsAreNeverReused(): Unit = runBlocking {
        val persistence = FileStationPersistence(file())
        val first = repository(persistence)
        val created = first.add(draft("Тимчасова")).valueOrNull()!!
        first.remove(created.id)

        val second = repository(persistence)
        val next = second.add(draft("Наступна")).valueOrNull()!!
        assertTrue(next.id > created.id)
        assertFalse(second.stations.value.any { it.id == created.id })
    }

    @Test
    fun statusChangesAreStored(): Unit = runBlocking {
        val persistence = FileStationPersistence(file())
        val id = SampleStations.all.first().id
        repository(persistence).setStatus(id, StationStatus.MAINTENANCE)

        val reloaded = repository(persistence)
        assertEquals(StationStatus.MAINTENANCE, reloaded.stations.value.first { it.id == id }.status)
    }
    @Test
    fun corruptedStoredCoordinatesAreRejectedOnLoad() {
        val persistence = FileStationPersistence(file())
        val station = SampleStations.all.first()
        assertTrue(persistence.save(StoredStations(listOf(station), station.id + 1L)))

        val lines = file().readLines().toMutableList()
        val fields = lines[1].split('\t').toMutableList()
        fields[7] = "95.0"
        lines[1] = fields.joinToString("\t")
        file().writeText(lines.joinToString("\n"))

        assertNull(persistence.load())
    }

}
