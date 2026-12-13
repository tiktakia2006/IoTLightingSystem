package ua.kpi.practical_example_15

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.practical_example_15.search.InMemorySearchHistoryStore
import ua.kpi.practical_example_15.viewmodel.StationCatalogViewModel
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.query.QueryPresets
import ua.kpi.stations.query.SortDirection
import ua.kpi.stations.query.SortKey

@OptIn(ExperimentalCoroutinesApi::class)
class StationCatalogViewModelTest {

    private val repository = SimulatedStationRepository(latencyMs = 0)
    private val history = InMemorySearchHistoryStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.catalog(): StationCatalogViewModel {
        val viewModel = StationCatalogViewModel(
            repository = repository,
            history = history,
            debounceMs = 300,
            computeDispatcher = UnconfinedTestDispatcher(testScheduler)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
        runCurrent()
        return viewModel
    }

    private fun StationCatalogViewModel.ids() = state.value.results.map { it.id }

    @Test
    fun startsWithEveryStation() = runTest {
        val viewModel = catalog()
        assertEquals(27, viewModel.state.value.results.size)
        assertEquals(27, viewModel.state.value.total)
        assertFalse(viewModel.state.value.searching)
    }

    @Test
    fun textSearchIsAppliedOnlyAfterTheDebouncePause() = runTest {
        val viewModel = catalog()

        viewModel.setText("хрещатик")
        runCurrent()
        assertEquals("хрещатик", viewModel.state.value.query.text)
        assertTrue(viewModel.state.value.searching)
        assertEquals(27, viewModel.state.value.results.size)

        advanceTimeBy(299)
        runCurrent()
        assertEquals(27, viewModel.state.value.results.size)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(2L), viewModel.ids())
        assertFalse(viewModel.state.value.searching)
        assertEquals(listOf("хрещатик"), viewModel.state.value.tokens)
    }

    @Test
    fun typingFastRestartsTheDebounceTimer() = runTest {
        val viewModel = catalog()
        viewModel.setText("х")
        runCurrent()
        advanceTimeBy(200)
        viewModel.setText("хр")
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        assertEquals(27, viewModel.state.value.results.size)
        advanceTimeBy(101)
        runCurrent()
        assertTrue(viewModel.state.value.results.size < 27)
    }

    @Test
    fun clearingTheTextAppliesImmediately() = runTest {
        val viewModel = catalog()
        viewModel.setText("хрещатик")
        advanceTimeBy(301)
        runCurrent()
        assertEquals(1, viewModel.state.value.results.size)

        viewModel.clearText()
        runCurrent()
        assertEquals(27, viewModel.state.value.results.size)
        assertFalse(viewModel.state.value.searching)
    }

    @Test
    fun filtersApplyWithoutWaiting() = runTest {
        val viewModel = catalog()
        viewModel.toggleStatus(StationStatus.FAULT)
        runCurrent()
        assertEquals(setOf(12L, 27L), viewModel.ids().toSet())

        viewModel.toggleStatus(StationStatus.FAULT)
        runCurrent()
        assertEquals(27, viewModel.state.value.results.size)
    }

    @Test
    fun sortingSameKeyTwiceReversesDirection() = runTest {
        val viewModel = catalog()
        viewModel.setSortKey(SortKey.POWER)
        runCurrent()
        assertEquals(SortDirection.ASCENDING, viewModel.state.value.query.direction)
        assertEquals(18L, viewModel.ids().first())

        viewModel.setSortKey(SortKey.POWER)
        runCurrent()
        assertEquals(SortDirection.DESCENDING, viewModel.state.value.query.direction)
        assertEquals(1L, viewModel.ids().first())
    }

    @Test
    fun presetReplacesFiltersAndKeepsText() = runTest {
        val viewModel = catalog()
        viewModel.applyPreset(QueryPresets.all.first { it.title == "Проблемні" })
        runCurrent()
        assertEquals(setOf(12L, 15L, 23L, 27L), viewModel.ids().toSet())
        assertEquals(SortKey.STATUS, viewModel.state.value.query.sortKey)
        assertEquals(4, viewModel.state.value.summary.total)
    }

    @Test
    fun resetRestoresDefaultQuery() = runTest {
        val viewModel = catalog()
        viewModel.setOnlyProblems(true)
        viewModel.setPowerRange(2.0..5.0)
        runCurrent()
        assertEquals(2, viewModel.state.value.query.activeFilterCount)

        viewModel.reset()
        runCurrent()
        assertEquals(0, viewModel.state.value.query.activeFilterCount)
        assertEquals(27, viewModel.state.value.results.size)
    }

    @Test
    fun originDrivesDistanceSorting() = runTest {
        val viewModel = catalog()
        val vokzal = repository.stations.value.first { it.id == 22L }.location
        viewModel.setOrigin(vokzal)
        viewModel.setSortKey(SortKey.DISTANCE)
        runCurrent()
        assertEquals(22L, viewModel.ids().first())
        assertEquals(0.0, viewModel.state.value.distances.getValue(22L), 1e-6)
    }

    @Test
    fun distanceLimitUsesOrigin() = runTest {
        val viewModel = catalog()
        viewModel.setMaxDistance(500.0)
        runCurrent()
        assertEquals(setOf(1L, 2L), viewModel.ids().toSet())
    }

    @Test
    fun committedSearchesArePersistedAndManageable() = runTest {
        val viewModel = catalog()
        viewModel.setText("парк")
        viewModel.commitSearch()
        runCurrent()
        assertEquals(listOf("парк"), viewModel.state.value.recent)
        assertEquals(listOf("парк"), history.load())

        viewModel.setText("дарниця")
        viewModel.commitSearch()
        runCurrent()
        assertEquals(listOf("дарниця", "парк"), viewModel.state.value.recent)

        viewModel.removeRecent("парк")
        runCurrent()
        assertEquals(listOf("дарниця"), history.load())

        viewModel.clearRecent()
        runCurrent()
        assertTrue(viewModel.state.value.recent.isEmpty())
        assertTrue(history.load().isEmpty())
    }

    @Test
    fun savedHistoryIsRestored() = runTest {
        history.save(listOf("лавра", "парк"))
        val viewModel = catalog()
        assertEquals(listOf("лавра", "парк"), viewModel.state.value.recent)
    }
}
