package ua.kpi.notifications

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationStatus

@OptIn(ExperimentalCoroutinesApi::class)
class StationStatusWatcherTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)

    private fun TestScope.watcher(sink: MutableList<StatusChange>) = StationStatusWatcher(
        scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob()),
        repository = repository,
        onChange = { sink += it }
    )

    @Test
    fun differenceListsOnlyStationsWithANewStatus() {
        val online = SampleStations.all.first { it.status == StationStatus.ONLINE }
        val before = SampleStations.all
        val after = before.map { if (it.id == online.id) it.copy(status = StationStatus.FAULT) else it }
        val changes = StatusChanges.between(before, after)
        assertEquals(1, changes.size)
        assertEquals(online.id, changes.single().station.id)
        assertEquals(StationStatus.ONLINE, changes.single().from)
        assertEquals(StationStatus.FAULT, changes.single().to)
    }

    @Test
    fun addedStationsAreNotReportedAsChanges() {
        val before = SampleStations.all.take(3)
        val after = SampleStations.all.take(4)
        assertTrue(StatusChanges.between(before, after).isEmpty())
    }

    @Test
    fun watcherReportsOnlyChangesMadeAfterItStarts() = runTest {
        val changes = mutableListOf<StatusChange>()
        val watcher = watcher(changes)
        val target = SampleStations.all.first { it.status == StationStatus.ONLINE }

        repository.setStatus(target.id, StationStatus.OFFLINE)
        watcher.start()
        assertTrue(watcher.isRunning)
        assertTrue(changes.isEmpty())

        repository.setStatus(target.id, StationStatus.FAULT)
        assertEquals(1, changes.size)
        assertEquals(StationStatus.OFFLINE, changes.single().from)
        assertEquals(StationStatus.FAULT, changes.single().to)

        watcher.stop()
        assertFalse(watcher.isRunning)
        repository.setStatus(target.id, StationStatus.ONLINE)
        assertEquals(1, changes.size)
    }

    @Test
    fun startingTwiceKeepsASingleCollector() = runTest {
        val changes = mutableListOf<StatusChange>()
        val watcher = watcher(changes)
        val target = SampleStations.all.first { it.status == StationStatus.ONLINE }

        watcher.start()
        watcher.start()
        repository.setStatus(target.id, StationStatus.MAINTENANCE)
        assertEquals(1, changes.size)
        watcher.stop()
    }
}
