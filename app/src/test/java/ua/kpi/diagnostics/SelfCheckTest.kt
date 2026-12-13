package ua.kpi.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SelfCheckTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun check(id: String, group: CheckGroup = CheckGroup.LOGIC, run: () -> CheckResult) =
        SelfCheck(id, group, "Перевірка $id", run)

    @Test
    fun runnerCountsStatusesAndMeasuresTime() {
        var now = 1_000L
        val report = SelfCheckRunner.run(
            listOf(
                check("ok") { CheckResult.passed("добре") },
                check("warn") { CheckResult.warning("увага") },
                check("bad") { CheckResult.failed("погано") }
            )
        ) { now.also { now += 10 } }
        assertEquals(1, report.passed)
        assertEquals(1, report.warnings)
        assertEquals(1, report.failed)
        assertFalse(report.isHealthy)
        assertEquals(1_000L, report.startedAtMs)
        assertTrue(report.outcomes.all { it.durationMs == 10L })
        assertTrue(report.totalMs > 0)
    }

    @Test
    fun anExceptionBecomesAFailureInsteadOfStoppingTheRun() {
        val report = SelfCheckRunner.run(
            listOf(
                check("boom") { throw IllegalStateException("зламано") },
                check("after") { CheckResult.passed() }
            )
        )
        assertEquals(2, report.outcomes.size)
        assertEquals(CheckStatus.FAILED, report.outcomes[0].result.status)
        assertTrue(report.outcomes[0].result.detail.contains("зламано"))
        assertEquals(CheckStatus.PASSED, report.outcomes[1].result.status)
    }

    @Test
    fun warningsDoNotMakeTheSuiteUnhealthy() {
        val report = SelfCheckRunner.run(listOf(check("warn") { CheckResult.warning("ok") }))
        assertTrue(report.isHealthy)
    }

    @Test
    fun resultsAreGroupedAndExportedAsCsv() {
        val report = SelfCheckRunner.run(
            listOf(
                check("a", CheckGroup.LOGIC) { CheckResult.passed("x, y") },
                check("b", CheckGroup.DATA) { CheckResult.failed("z") }
            )
        )
        assertEquals(setOf(CheckGroup.LOGIC, CheckGroup.DATA), report.byGroup().keys)
        val csv = report.toCsv()
        assertTrue(csv.startsWith("group,id,title,status,duration_ms,detail"))
        assertTrue(csv.contains("LOGIC,a,Перевірка a,PASSED"))
        assertTrue(csv.contains("\"x, y\""))
    }

    @Test
    fun everyLogicCheckPasses() {
        val report = SelfCheckRunner.run(LogicChecks.all())
        val failures = report.outcomes.filter { it.result.status != CheckStatus.PASSED }
        assertTrue(failures.joinToString { it.id + ": " + it.result.detail }, failures.isEmpty())
        assertTrue(report.outcomes.size >= 10)
        assertEquals(report.outcomes.size, report.outcomes.map { it.id }.toSet().size)
    }

    @Test
    fun everyDataCheckPassesInATemporaryFolder() {
        val report = SelfCheckRunner.run(LogicChecks.data(folder.root))
        val failures = report.outcomes.filter { it.result.status != CheckStatus.PASSED }
        assertTrue(failures.joinToString { it.id + ": " + it.result.detail }, failures.isEmpty())
    }
}
