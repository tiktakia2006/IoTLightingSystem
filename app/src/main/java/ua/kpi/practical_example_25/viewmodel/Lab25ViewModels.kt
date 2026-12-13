package ua.kpi.practical_example_25.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import ua.kpi.diagnostics.SuiteReport

enum class QualitySuite(val title: String) {
    LOGIC("Логіка"),
    DATA("Дані та файли"),
    ENVIRONMENT("Середовище"),
    ALL("Усі перевірки")
}

data class RunSummary(
    val suite: QualitySuite,
    val passed: Int,
    val warnings: Int,
    val failed: Int,
    val totalMs: Long,
    val startedAtMs: Long
)

data class QualityState(
    val suite: QualitySuite = QualitySuite.LOGIC,
    val running: Boolean = false,
    val report: SuiteReport? = null,
    val history: List<RunSummary> = emptyList()
)

class QualityViewModel(
    private val checks: (QualitySuite) -> List<SelfCheck>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val local = MutableStateFlow(QualityState())
    val state: StateFlow<QualityState> = local.asStateFlow()

    fun select(suite: QualitySuite) {
        local.update { it.copy(suite = suite) }
    }

    fun run(suite: QualitySuite = local.value.suite) {
        if (local.value.running) return
        viewModelScope.launch {
            local.update { it.copy(suite = suite, running = true) }
            val report = withContext(io) { SelfCheckRunner.run(checks(suite), clock) }
            val summary = RunSummary(suite, report.passed, report.warnings, report.failed, report.totalMs, report.startedAtMs)
            local.update {
                it.copy(running = false, report = report, history = (listOf(summary) + it.history).take(MAX_HISTORY))
            }
        }
    }

    fun csv(): String = local.value.report?.toCsv().orEmpty()

    fun clearHistory() {
        local.update { it.copy(history = emptyList()) }
    }

    companion object {
        const val MAX_HISTORY = 20
    }
}
