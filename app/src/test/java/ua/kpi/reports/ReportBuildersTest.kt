package ua.kpi.reports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.StationStatus

class ReportBuildersTest {

    private val stations = SampleStations.all

    private fun build(options: ReportOptions, counts: Map<Long, Int> = emptyMap()) =
        ReportBuilders.build(stations, options, "01.01.2026 10:00", counts)

    private fun <T : ReportBlock> ReportDocument.of(type: Class<T>): List<T> = blocks.filterIsInstance(type)

    @Test
    fun networkReportListsEveryStationAndCountsStatuses() {
        val document = build(ReportOptions())
        assertEquals(ReportKind.NETWORK.title, document.title)
        assertTrue(document.subtitle.contains("${stations.size}"))
        val table = document.of(ReportBlock.Table::class.java).single()
        assertEquals(stations.size, table.rows.size)
        assertEquals(stations.map { it.code }, table.rows.map { it[0] })
        assertEquals(stations.map { ReportBuilders.statusColor(it.status) }, table.rowAccents)
        val chart = document.of(ReportBlock.BarChart::class.java).single()
        assertEquals(stations.size.toDouble(), chart.entries.sumOf { it.value }, 1e-9)
        assertEquals(StationStatus.values().map { it.title }, chart.entries.map { it.label })
    }

    @Test
    fun sectionsCanBeSwitchedOff() {
        val document = build(ReportOptions(includeSummary = false, includeChart = false, includeTable = false))
        assertTrue(document.blocks.isEmpty())
        val onlySummary = build(ReportOptions(includeChart = false, includeTable = false))
        assertEquals(1, onlySummary.of(ReportBlock.KeyValues::class.java).size)
        assertTrue(onlySummary.of(ReportBlock.Table::class.java).isEmpty())
    }

    @Test
    fun onlyProblemsFiltersTheTable() {
        val document = build(ReportOptions(onlyProblems = true))
        val table = document.of(ReportBlock.Table::class.java).single()
        val problems = stations.filter { it.status.isProblem }
        assertEquals(problems.size, table.rows.size)
        assertEquals(problems.map { it.code }, table.rows.map { it[0] })
    }

    @Test
    fun attachmentCountsAddAColumn() {
        val first = stations.first()
        val document = build(ReportOptions(), mapOf(first.id to 3))
        val table = document.of(ReportBlock.Table::class.java).single()
        assertEquals("Файли", table.header.last())
        assertEquals("3", table.rows.first().last())
        assertEquals("0", table.rows[1].last())
        assertEquals(table.header.size, table.rows.first().size)
        assertEquals(table.header.size, table.weights.size)
    }

    @Test
    fun energyReportHasHourlyWeeklyAndDistrictData() {
        val document = build(ReportOptions(kind = ReportKind.ENERGY))
        val charts = document.of(ReportBlock.BarChart::class.java)
        assertEquals(listOf(24, 7), charts.map { it.entries.size })
        assertEquals("00:00", charts[0].entries.first().label)
        val table = document.of(ReportBlock.Table::class.java).single()
        val values = table.rows.map { it[1].replace(',', '.').toDouble() }
        assertEquals(values.sortedDescending(), values)
        val summary = document.of(ReportBlock.KeyValues::class.java).single()
        assertTrue(summary.rows.any { it.first == "Вартість за добу" && it.second.contains("грн") })
    }

    @Test
    fun incidentReportCoversOnlyProblemStations() {
        val document = build(ReportOptions(kind = ReportKind.INCIDENTS, title = "Мій звіт"))
        assertEquals("Мій звіт", document.title)
        val problems = stations.filter { it.status.isProblem }
        val table = document.of(ReportBlock.Table::class.java).single()
        assertEquals(problems.map { it.code }, table.rows.map { it[0] })
        assertTrue(document.of(ReportBlock.Paragraph::class.java).single().text.contains("Несправність"))
    }

    @Test
    fun aReportWithoutProblemsSaysSo() {
        val healthy = stations.map { it.copy(status = StationStatus.ONLINE) }
        val document = ReportBuilders.build(healthy, ReportOptions(kind = ReportKind.INCIDENTS), "now")
        assertTrue(document.of(ReportBlock.Table::class.java).single().rows.isEmpty())
        assertTrue(document.of(ReportBlock.Paragraph::class.java).single().text.contains("штатному"))
    }

    @Test
    fun everyStationAppearsInTheLaidOutPages() {
        val document = build(ReportOptions())
        val pages = ReportLayouter(PageSpec(), EstimatedTextMeasurer()).layout(document)
        val printed = pages.flatMap { it.items }.filterIsInstance<DrawItem.Text>().map { it.text }.toSet()
        assertTrue(stations.all { it.code in printed })
        assertTrue(pages.isNotEmpty())
    }
}
