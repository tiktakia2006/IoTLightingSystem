package ua.kpi.practical_example_25

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.diagnostics.CheckGroup
import ua.kpi.diagnostics.CheckResult
import ua.kpi.diagnostics.SelfCheck
import ua.kpi.practical_example_25.viewmodel.QualitySuite
import ua.kpi.practical_example_25.viewmodel.QualityViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class Lab25ViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(): QualityViewModel = QualityViewModel(
        checks = { suite ->
            when (suite) {
                QualitySuite.LOGIC -> listOf(SelfCheck("l1", CheckGroup.LOGIC, "Логіка 1") { CheckResult.passed() })
                QualitySuite.DATA -> listOf(SelfCheck("d1", CheckGroup.DATA, "Дані 1") { CheckResult.failed("збій") })
                QualitySuite.ENVIRONMENT -> listOf(SelfCheck("e1", CheckGroup.ENVIRONMENT, "Середовище 1") { CheckResult.warning("увага") })
                QualitySuite.ALL -> emptyList()
            }
        },
        io = UnconfinedTestDispatcher()
    )

    @Test
    fun nothingHasRunInTheBeginning() {
        val state = viewModel().state.value
        assertNull(state.report)
        assertTrue(state.history.isEmpty())
        assertFalse(state.running)
        assertEquals(QualitySuite.LOGIC, state.suite)
    }

    @Test
    fun runningASuiteStoresTheReportAndHistory() {
        val vm = viewModel()
        vm.run(QualitySuite.DATA)
        val state = vm.state.value
        assertFalse(state.running)
        assertEquals(QualitySuite.DATA, state.suite)
        assertEquals(1, state.report!!.failed)
        assertEquals(1, state.history.size)
        assertEquals(1, state.history[0].failed)
    }

    @Test
    fun theHistoryKeepsNewestFirstAndIsLimited() {
        val vm = viewModel()
        vm.run(QualitySuite.LOGIC)
        vm.run(QualitySuite.ENVIRONMENT)
        assertEquals(listOf(QualitySuite.ENVIRONMENT, QualitySuite.LOGIC), vm.state.value.history.map { it.suite })
        repeat(QualityViewModel.MAX_HISTORY + 5) { vm.run(QualitySuite.LOGIC) }
        assertEquals(QualityViewModel.MAX_HISTORY, vm.state.value.history.size)
        vm.clearHistory()
        assertTrue(vm.state.value.history.isEmpty())
    }

    @Test
    fun csvExportMatchesTheLastReport() {
        val vm = viewModel()
        assertEquals("", vm.csv())
        vm.run(QualitySuite.LOGIC)
        assertTrue(vm.csv().contains("LOGIC,l1,Логіка 1,PASSED"))
    }

    @Test
    fun selectingASuiteDoesNotRunIt() {
        val vm = viewModel()
        vm.select(QualitySuite.ENVIRONMENT)
        assertEquals(QualitySuite.ENVIRONMENT, vm.state.value.suite)
        assertNull(vm.state.value.report)
    }
}
