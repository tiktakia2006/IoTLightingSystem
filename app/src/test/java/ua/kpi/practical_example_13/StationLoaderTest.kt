package ua.kpi.practical_example_13

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.practical_example_13.loading.LoadReport
import ua.kpi.practical_example_13.loading.LoadStrategy
import ua.kpi.practical_example_13.loading.StationLoader
import ua.kpi.practical_example_13.loading.StationReadingApi
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.StationStatus

class StationLoaderTest {

    private val stations = SampleStations.all.filter { it.status == StationStatus.ONLINE }.take(6)

    private suspend fun TestScope.load(strategy: LoadStrategy, failing: Set<Long> = emptySet()): LoadReport {
        val api = StationReadingApi(latencyMs = 300, failing = failing, clock = { testScheduler.currentTime })
        val loader = StationLoader(read = { api.read(it) }, now = { testScheduler.currentTime })
        return loader.load(stations, strategy)
    }

    @Test
    fun sequentialLoadingAddsUpAllLatencies() = runTest {
        val report = load(LoadStrategy.SEQUENTIAL)
        assertEquals(6, report.loaded)
        assertEquals(1_800L, report.elapsedMs)
    }

    @Test
    fun parallelLoadingTakesAsLongAsTheSlowestRequest() = runTest {
        val report = load(LoadStrategy.PARALLEL)
        assertEquals(6, report.loaded)
        assertEquals(300L, report.elapsedMs)
    }

    @Test
    fun limitedParallelismWorksInWaves() = runTest {
        val report = load(LoadStrategy.LIMITED)
        assertEquals(6, report.loaded)
        assertEquals(600L, report.elapsedMs)
    }

    @Test
    fun failFastCancelsSiblingsOnFirstError() = runTest {
        val report = load(LoadStrategy.FAIL_FAST, failing = setOf(stations.first().id))
        assertEquals(0, report.loaded)
        assertEquals(1, report.failed)
        assertEquals(5, report.cancelled)
        assertEquals(300L, report.elapsedMs)
    }

    @Test
    fun supervisedScopeKeepsHealthyRequests() = runTest {
        val report = load(LoadStrategy.SUPERVISED, failing = setOf(stations[1].id))
        assertEquals(5, report.loaded)
        assertEquals(1, report.failed)
        assertEquals(0, report.cancelled)
        assertEquals(300L, report.elapsedMs)
    }

    @Test
    fun sequentialLoadingContinuesAfterAFailure() = runTest {
        val report = load(LoadStrategy.SEQUENTIAL, failing = setOf(stations[2].id))
        assertEquals(5, report.loaded)
        assertEquals(1, report.failed)
        assertEquals(1_800L, report.elapsedMs)
    }

    @Test
    fun parallelLoadingReportsFailuresWithoutCancellingOthers() = runTest {
        val report = load(LoadStrategy.PARALLEL, failing = setOf(stations[3].id))
        assertEquals(5, report.loaded)
        assertEquals(1, report.failed)
        assertEquals(300L, report.elapsedMs)
    }
}
