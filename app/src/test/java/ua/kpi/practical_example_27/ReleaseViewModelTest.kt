package ua.kpi.practical_example_27

import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.diagnostics.CheckResult
import ua.kpi.diagnostics.CheckGroup
import ua.kpi.diagnostics.SelfCheck
import ua.kpi.practical_example_27.viewmodel.ReleaseViewModel
import ua.kpi.release.BuildSnapshot
import ua.kpi.release.Readiness
import ua.kpi.release.ReleaseChecks
import ua.kpi.release.SigningKind

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val snapshot = BuildSnapshot(
        appName = "Тест",
        packageName = "ua.kpi.test",
        versionName = "1.0",
        versionCode = 1L,
        minSdk = 26,
        targetSdk = 36,
        deviceSdk = 35,
        deviceRelease = "15",
        deviceModel = "Pixel",
        debuggable = false,
        signing = SigningKind.RELEASE,
        signingFingerprint = "AA",
        installedAtMs = 0L,
        updatedAtMs = 0L,
        permissions = emptyList(),
        backupAllowed = true,
        kotlinVersion = "2.0.20"
    )

    private fun viewModel(checks: List<SelfCheck>) = ReleaseViewModel(
        snapshot = { snapshot },
        freeBytes = { ReleaseChecks.MIN_FREE_BYTES },
        selfChecks = { checks },
        io = Dispatchers.Main,
        clock = { 1_700_000_000_000L },
        zone = ZoneOffset.UTC
    )

    private fun check(id: String, result: CheckResult) = SelfCheck(id, CheckGroup.LOGIC, id) { result }

    @Test
    fun startsWithoutASelfCheck() {
        val state = viewModel(emptyList()).state.value
        assertNull(state.selfCheck)
        assertFalse(state.running)
        assertEquals(Readiness.WITH_WARNINGS, state.readiness)
    }

    @Test
    fun aSuccessfulSelfCheckMakesTheBuildReady() = runTest {
        val vm = viewModel(listOf(check("a", CheckResult.passed()), check("b", CheckResult.passed())))
        vm.runSelfCheck()
        val state = vm.state.value
        assertEquals(2, state.selfCheck?.passed)
        assertFalse(state.running)
        assertEquals(Readiness.READY, state.readiness)
    }

    @Test
    fun aFailingSelfCheckBlocksPublishing() = runTest {
        val vm = viewModel(listOf(check("a", CheckResult.passed()), check("b", CheckResult.failed("збій"))))
        vm.runSelfCheck()
        assertEquals(1, vm.state.value.selfCheck?.failed)
        assertEquals(Readiness.BLOCKED, vm.state.value.readiness)
    }

    @Test
    fun reportTextContainsTheVerdict() = runTest {
        val vm = viewModel(listOf(check("a", CheckResult.passed())))
        vm.runSelfCheck()
        val text = vm.reportText()
        assertTrue(text.contains("Звіт готовності до релізу"))
        assertTrue(text.contains("14.11.2023 22:13"))
        assertTrue(text.endsWith(Readiness.READY.title))
        assertEquals("14.11.2023 22:13", vm.dateText(1_700_000_000_000L))
    }

    @Test
    fun refreshKeepsTheSelfCheckSummary() = runTest {
        val vm = viewModel(listOf(check("a", CheckResult.passed())))
        vm.runSelfCheck()
        vm.refresh()
        assertEquals(1, vm.state.value.selfCheck?.passed)
    }
}
