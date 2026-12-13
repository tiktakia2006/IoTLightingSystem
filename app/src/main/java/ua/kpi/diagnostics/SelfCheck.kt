package ua.kpi.diagnostics

import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.dataexchange.csv.CsvTable

enum class CheckGroup(val title: String) {
    LOGIC("Логіка"),
    DATA("Дані та файли"),
    ENVIRONMENT("Середовище пристрою")
}

enum class CheckStatus(val title: String) {
    PASSED("Успішно"),
    WARNING("Увага"),
    FAILED("Помилка")
}

data class CheckResult(val status: CheckStatus, val detail: String) {
    companion object {
        fun passed(detail: String = ""): CheckResult = CheckResult(CheckStatus.PASSED, detail)
        fun warning(detail: String): CheckResult = CheckResult(CheckStatus.WARNING, detail)
        fun failed(detail: String): CheckResult = CheckResult(CheckStatus.FAILED, detail)
    }
}

class SelfCheck(
    val id: String,
    val group: CheckGroup,
    val title: String,
    val run: () -> CheckResult
)

data class CheckOutcome(
    val id: String,
    val group: CheckGroup,
    val title: String,
    val result: CheckResult,
    val durationMs: Long
)

data class SuiteReport(
    val outcomes: List<CheckOutcome>,
    val startedAtMs: Long,
    val totalMs: Long
) {
    val passed: Int
        get() = outcomes.count { it.result.status == CheckStatus.PASSED }
    val warnings: Int
        get() = outcomes.count { it.result.status == CheckStatus.WARNING }
    val failed: Int
        get() = outcomes.count { it.result.status == CheckStatus.FAILED }
    val isHealthy: Boolean
        get() = failed == 0

    fun byGroup(): Map<CheckGroup, List<CheckOutcome>> = outcomes.groupBy { it.group }

    fun toTable(): CsvTable = CsvTable(
        header = listOf("group", "id", "title", "status", "duration_ms", "detail"),
        rows = outcomes.map {
            listOf(it.group.name, it.id, it.title, it.result.status.name, it.durationMs.toString(), it.result.detail)
        }
    )

    fun toCsv(delimiter: Char = CsvCodec.COMMA): String = CsvCodec.write(toTable(), delimiter)
}

object SelfCheckRunner {
    fun run(checks: List<SelfCheck>, clock: () -> Long = { System.currentTimeMillis() }): SuiteReport {
        val started = clock()
        val outcomes = checks.map { check ->
            val begin = clock()
            val result = try {
                check.run()
            } catch (e: Exception) {
                CheckResult.failed("Виняток: " + (e.message ?: e.javaClass.simpleName))
            }
            CheckOutcome(check.id, check.group, check.title, result, clock() - begin)
        }
        return SuiteReport(outcomes, started, clock() - started)
    }
}
