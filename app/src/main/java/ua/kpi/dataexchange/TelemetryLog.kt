package ua.kpi.dataexchange

import java.util.Locale
import ua.kpi.dataexchange.csv.CsvTable

data class LogRow(
    val timestampMs: Long,
    val stationCode: String,
    val powerKw: Double,
    val voltageV: Double,
    val temperatureC: Double
)

class TelemetryLog(private val capacity: Int = DEFAULT_CAPACITY) {

    private val rows = ArrayDeque<LogRow>()

    init {
        require(capacity > 0) { "Місткість журналу має бути додатною" }
    }

    val size: Int
        get() = rows.size

    fun add(row: LogRow) {
        rows.addLast(row)
        while (rows.size > capacity) rows.removeFirst()
    }

    fun clear() {
        rows.clear()
    }

    fun snapshot(): List<LogRow> = rows.toList()

    fun toTable(): CsvTable = CsvTable(
        header = HEADER,
        rows = rows.map { row ->
            listOf(
                row.timestampMs.toString(),
                row.stationCode,
                format(row.powerKw),
                format(row.voltageV),
                format(row.temperatureC)
            )
        }
    )

    private fun format(value: Double): String = String.format(Locale.ROOT, "%.3f", value)

    companion object {
        const val DEFAULT_CAPACITY = 5_000
        val HEADER = listOf("timestamp_ms", "station_code", "power_kw", "voltage_v", "temperature_c")
    }
}
