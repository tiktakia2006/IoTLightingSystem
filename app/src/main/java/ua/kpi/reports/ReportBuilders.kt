package ua.kpi.reports

import ua.kpi.charts.EnergyAnalytics
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

enum class ReportKind(val title: String) {
    NETWORK("Стан мережі"),
    ENERGY("Енергоспоживання"),
    INCIDENTS("Аварії та обслуговування")
}

data class ReportOptions(
    val kind: ReportKind = ReportKind.NETWORK,
    val includeSummary: Boolean = true,
    val includeChart: Boolean = true,
    val includeTable: Boolean = true,
    val onlyProblems: Boolean = false,
    val title: String = "",
    val author: String = "Оператор системи"
)

object ReportBuilders {

    fun statusColor(status: StationStatus): Int = when (status) {
        StationStatus.ONLINE -> ReportStyle.GREEN
        StationStatus.MAINTENANCE -> ReportStyle.AMBER
        StationStatus.OFFLINE -> ReportStyle.GREY
        StationStatus.FAULT -> ReportStyle.RED
    }

    fun build(
        stations: List<LightingStation>,
        options: ReportOptions,
        generatedAt: String,
        attachmentCounts: Map<Long, Int> = emptyMap()
    ): ReportDocument {
        val blocks = when (options.kind) {
            ReportKind.NETWORK -> network(stations, options, attachmentCounts)
            ReportKind.ENERGY -> energy(stations, options)
            ReportKind.INCIDENTS -> incidents(stations, options)
        }
        return ReportDocument(
            title = options.title.ifBlank { options.kind.title },
            subtitle = "Система освітлення з IoT. Станцій у системі: ${stations.size}",
            author = options.author,
            generatedAt = generatedAt,
            blocks = blocks
        )
    }

    private fun currentPowerKw(stations: List<LightingStation>): Double =
        stations.filter { it.status == StationStatus.ONLINE }.sumOf { it.ratedPowerKw * it.loadPercent / 100.0 }

    private fun network(
        stations: List<LightingStation>,
        options: ReportOptions,
        attachmentCounts: Map<Long, Int>
    ): List<ReportBlock> {
        val blocks = ArrayList<ReportBlock>()
        val online = stations.filter { it.status == StationStatus.ONLINE }
        if (options.includeSummary) {
            blocks += ReportBlock.Heading("Підсумок")
            blocks += ReportBlock.KeyValues(
                listOf(
                    "Станцій у системі" to stations.size.toString(),
                    "Працює" to stations.count { it.status == StationStatus.ONLINE }.toString(),
                    "На обслуговуванні" to stations.count { it.status == StationStatus.MAINTENANCE }.toString(),
                    "Немає зв'язку" to stations.count { it.status == StationStatus.OFFLINE }.toString(),
                    "Несправність" to stations.count { it.status == StationStatus.FAULT }.toString(),
                    "Номінальна потужність" to ReportFormat.number(stations.sumOf { it.ratedPowerKw }) + " кВт",
                    "Поточна потужність" to ReportFormat.number(currentPowerKw(stations)) + " кВт",
                    "Середнє навантаження" to
                        ReportFormat.number(if (online.isEmpty()) 0.0 else online.map { it.loadPercent }.average()) + "%"
                )
            )
        }
        if (options.includeChart) {
            blocks += ReportBlock.BarChart(
                title = "Станції за станом",
                entries = StationStatus.values().map { status ->
                    BarEntry(status.title, stations.count { it.status == status }.toDouble(), statusColor(status))
                }
            )
        }
        if (options.includeTable) {
            val rows = stations.filter { !options.onlyProblems || it.status.isProblem }
            blocks += ReportBlock.Heading(if (options.onlyProblems) "Станції з проблемами" else "Усі станції")
            blocks += stationTable(rows, attachmentCounts)
        }
        return blocks
    }

    private fun stationTable(rows: List<LightingStation>, attachmentCounts: Map<Long, Int>): ReportBlock.Table {
        val withFiles = attachmentCounts.isNotEmpty()
        val header = listOf("Код", "Назва", "Район", "Стан", "Навантаження, %", "Потужність, кВт") +
            if (withFiles) listOf("Файли") else emptyList()
        val weights = listOf(1.1f, 2.6f, 2.0f, 1.6f, 1.3f, 1.3f) + if (withFiles) listOf(0.8f) else emptyList()
        val right = if (withFiles) setOf(4, 5, 6) else setOf(4, 5)
        return ReportBlock.Table(
            header = header,
            rows = rows.map { station ->
                listOf(
                    station.code,
                    station.name,
                    station.district,
                    station.status.title,
                    station.loadPercent.toString(),
                    ReportFormat.number(station.ratedPowerKw)
                ) + if (withFiles) listOf((attachmentCounts[station.id] ?: 0).toString()) else emptyList()
            },
            weights = weights,
            rightAligned = right,
            accentColumn = 3,
            rowAccents = rows.map { statusColor(it.status) }
        )
    }

    private fun energy(stations: List<LightingStation>, options: ReportOptions): List<ReportBlock> {
        val blocks = ArrayList<ReportBlock>()
        val summary = EnergyAnalytics.summary(stations)
        if (options.includeSummary) {
            blocks += ReportBlock.Heading("Добовий підсумок")
            blocks += ReportBlock.KeyValues(
                listOf(
                    "Споживання за добу" to ReportFormat.number(summary.energyKwh) + " кВт·год",
                    "Пікове навантаження" to
                        ReportFormat.number(summary.peakKw) + " кВт о " + summary.peakHour.toString().padStart(2, '0') + ":00",
                    "Без регулювання яскравості" to ReportFormat.number(summary.baselineKwh) + " кВт·год",
                    "Економія" to
                        ReportFormat.number(summary.savingsKwh) + " кВт·год (" + ReportFormat.number(summary.savingsPercent) + "%)",
                    "Вартість за добу" to
                        ReportFormat.number(summary.cost, 2) + " грн за тарифом " + ReportFormat.number(summary.tariff, 2)
                )
            )
        }
        if (options.includeChart) {
            blocks += ReportBlock.BarChart(
                title = "Потужність за годинами, кВт",
                entries = EnergyAnalytics.hourly(stations).map {
                    BarEntry(it.hour.toString().padStart(2, '0') + ":00", it.powerKw, ReportStyle.ACCENT)
                }
            )
            blocks += ReportBlock.BarChart(
                title = "Споживання за тиждень, кВт·год",
                entries = EnergyAnalytics.weekly(stations).map { BarEntry(it.label, it.energyKwh, ReportStyle.GREEN) }
            )
        }
        if (options.includeTable) {
            blocks += ReportBlock.Heading("Споживання за районами")
            val districts = EnergyAnalytics.byDistrict(stations).sortedByDescending { it.second }
            blocks += ReportBlock.Table(
                header = listOf("Район", "кВт·год за добу"),
                rows = districts.map { listOf(it.first, ReportFormat.number(it.second)) },
                weights = listOf(3f, 1.5f),
                rightAligned = setOf(1)
            )
        }
        return blocks
    }

    private fun incidents(stations: List<LightingStation>, options: ReportOptions): List<ReportBlock> {
        val blocks = ArrayList<ReportBlock>()
        val problems = stations.filter { it.status.isProblem }
        if (options.includeSummary) {
            blocks += ReportBlock.Heading("Підсумок")
            blocks += ReportBlock.KeyValues(
                listOf(
                    "Станцій із проблемами" to problems.size.toString(),
                    "Немає зв'язку" to problems.count { it.status == StationStatus.OFFLINE }.toString(),
                    "Несправність" to problems.count { it.status == StationStatus.FAULT }.toString(),
                    "На обслуговуванні" to stations.count { it.status == StationStatus.MAINTENANCE }.toString()
                )
            )
        }
        if (options.includeChart) {
            blocks += ReportBlock.BarChart(
                title = "Проблемні станції за районами",
                entries = problems.groupBy { it.district }
                    .map { BarEntry(it.key, it.value.size.toDouble(), ReportStyle.RED) }
                    .sortedByDescending { it.value }
            )
        }
        if (options.includeTable) {
            blocks += ReportBlock.Heading("Перелік станцій")
            blocks += ReportBlock.Table(
                header = listOf("Код", "Назва", "Район", "Стан", "Без зв'язку, хв", "Світильників"),
                rows = problems.map { station ->
                    listOf(
                        station.code,
                        station.name,
                        station.district,
                        station.status.title,
                        station.lastSeenMinutesAgo.toString(),
                        station.lampCount.toString()
                    )
                },
                weights = listOf(1.1f, 2.6f, 2.0f, 1.6f, 1.3f, 1.3f),
                rightAligned = setOf(4, 5),
                accentColumn = 3,
                rowAccents = problems.map { statusColor(it.status) }
            )
        }
        blocks += ReportBlock.Heading("Рекомендації", 2)
        blocks += ReportBlock.Paragraph(
            if (problems.isEmpty()) {
                "Усі станції працюють у штатному режимі, виїзд бригад не потрібен."
            } else {
                "Для станцій у стані «Несправність» потрібен виїзд бригади. " +
                    "Станції без зв'язку перевірте за живленням і мобільним каналом передачі даних."
            }
        )
        return blocks
    }
}
