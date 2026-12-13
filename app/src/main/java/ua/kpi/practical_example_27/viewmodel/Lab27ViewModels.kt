package ua.kpi.practical_example_27.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.kpi.diagnostics.SelfCheck
import ua.kpi.diagnostics.SelfCheckRunner
import ua.kpi.release.BuildInfoRows
import ua.kpi.release.BuildSnapshot
import ua.kpi.release.Readiness
import ua.kpi.release.ReleaseCheck
import ua.kpi.release.ReleaseChecks
import ua.kpi.release.ReleaseReport
import ua.kpi.release.SelfCheckSummary

data class ReleaseState(
    val snapshot: BuildSnapshot,
    val checks: List<ReleaseCheck>,
    val readiness: Readiness,
    val selfCheck: SelfCheckSummary? = null,
    val running: Boolean = false,
    val generatedAtMs: Long = 0L
)

class ReleaseViewModel(
    private val snapshot: () -> BuildSnapshot,
    private val freeBytes: () -> Long,
    private val selfChecks: () -> List<SelfCheck>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zone: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private val local = MutableStateFlow(compute(null, false))
    val state: StateFlow<ReleaseState> = local.asStateFlow()

    fun refresh() {
        local.update { compute(it.selfCheck, it.running) }
    }

    fun runSelfCheck() {
        if (local.value.running) return
        local.update { it.copy(running = true) }
        viewModelScope.launch {
            val report = withContext(io) { SelfCheckRunner.run(selfChecks(), clock) }
            val summary = SelfCheckSummary(report.passed, report.warnings, report.failed)
            local.value = compute(summary, false)
        }
    }

    fun reportText(): String {
        val current = local.value
        return ReleaseReport.text(
            current.snapshot,
            current.checks,
            BuildInfoRows.date(current.generatedAtMs, zone),
            zone
        )
    }

    fun dateText(millis: Long): String = BuildInfoRows.date(millis, zone)

    private fun compute(summary: SelfCheckSummary?, running: Boolean): ReleaseState {
        val current = snapshot()
        val checks = ReleaseChecks.evaluate(current, freeBytes(), summary)
        return ReleaseState(
            snapshot = current,
            checks = checks,
            readiness = ReleaseChecks.readiness(checks),
            selfCheck = summary,
            running = running,
            generatedAtMs = clock()
        )
    }
}
