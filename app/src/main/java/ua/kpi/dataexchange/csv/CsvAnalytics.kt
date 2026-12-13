package ua.kpi.dataexchange.csv

import kotlin.math.sqrt

data class ColumnStats(
    val column: String,
    val count: Int,
    val skipped: Int,
    val min: Double,
    val max: Double,
    val mean: Double,
    val median: Double,
    val stdDev: Double
)

object CsvAnalytics {

    fun parseNumber(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    fun numericColumns(table: CsvTable): List<String> = table.header.filter { name ->
        val values = table.column(name).orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
        values.isNotEmpty() && values.all { parseNumber(it) != null }
    }

    fun stats(table: CsvTable, column: String): ColumnStats? {
        val raw = table.column(column) ?: return null
        val numbers = raw.mapNotNull { parseNumber(it) }
        if (numbers.isEmpty()) return null
        val sorted = numbers.sorted()
        val mean = numbers.sum() / numbers.size
        val variance = numbers.sumOf { (it - mean) * (it - mean) } / numbers.size
        val middle = sorted.size / 2
        val median = if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2.0
        return ColumnStats(
            column = table.header[table.columnIndex(column)],
            count = numbers.size,
            skipped = raw.size - numbers.size,
            min = sorted.first(),
            max = sorted.last(),
            mean = mean,
            median = median,
            stdDev = sqrt(variance)
        )
    }
}
