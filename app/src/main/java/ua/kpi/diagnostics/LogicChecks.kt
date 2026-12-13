package ua.kpi.diagnostics

import java.io.File
import kotlinx.coroutines.runBlocking
import ua.kpi.animation.BarRace
import ua.kpi.animation.LoadBands
import ua.kpi.animation.RaceItem
import ua.kpi.attachments.AddResult
import ua.kpi.attachments.FileAttachmentStore
import ua.kpi.attachments.FileTypes
import ua.kpi.attachments.ImageSizing
import ua.kpi.attachments.StoreLimits
import ua.kpi.charts.ChartMath
import ua.kpi.dataexchange.ImportBatch
import ua.kpi.dataexchange.ImportedStation
import ua.kpi.dataexchange.StationCsv
import ua.kpi.dataexchange.StationImporter
import ua.kpi.dataexchange.csv.CsvAnalytics
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.dataexchange.csv.CsvParseResult
import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.dataexchange.json.JsonParseResult
import ua.kpi.dataexchange.json.StationJson
import ua.kpi.dataexchange.toImported
import ua.kpi.reports.DrawItem
import ua.kpi.reports.EstimatedTextMeasurer
import ua.kpi.reports.PageSpec
import ua.kpi.reports.ReportBlock
import ua.kpi.reports.ReportBuilders
import ua.kpi.reports.ReportDocument
import ua.kpi.reports.ReportKind
import ua.kpi.reports.ReportLayouter
import ua.kpi.reports.ReportOptions
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.model.StationType
import ua.kpi.stations.model.pluralUk

object LogicChecks {

    private fun check(id: String, title: String, run: () -> CheckResult) =
        SelfCheck(id, CheckGroup.LOGIC, title, run)

    private fun verdict(ok: Boolean, success: String, failure: String): CheckResult =
        if (ok) CheckResult.passed(success) else CheckResult.failed(failure)

    fun all(): List<SelfCheck> = listOf(
        check("csv.roundtrip", "CSV: круговий обмін зі складними значеннями") {
            val table = CsvTable(
                listOf("id", "text"),
                listOf(listOf("1", "line1\nline2"), listOf("2", "a, \"b\""), listOf("3", ""), listOf("4", " пробіл"))
            )
            val parsed = CsvCodec.parse(CsvCodec.write(table))
            verdict(
                parsed is CsvParseResult.Success && parsed.table == table,
                "Чотири рядки збігаються",
                "Дані після обміну відрізняються"
            )
        },
        check("csv.errors", "CSV: помилки мають номер рядка") {
            val failure = CsvCodec.parse("a,b\n1,2\n3\n")
            verdict(
                failure is CsvParseResult.Failure && failure.error.line == 3,
                "Помилку знайдено в рядку 3",
                "Номер рядка помилки неправильний"
            )
        },
        check("csv.stats", "CSV: статистика числової колонки") {
            val table = CsvTable(listOf("v"), listOf(listOf("1"), listOf("2"), listOf("3"), listOf("4")))
            val stats = CsvAnalytics.stats(table, "v")
            verdict(stats != null && stats.mean == 2.5 && stats.median == 2.5, "Середнє й медіана 2,5", "Статистика неправильна")
        },
        check("json.roundtrip", "JSON: станції зберігаються без втрат") {
            val stations = SampleStations.all
            val parsed = StationJson.parse(StationJson.write(stations, "2026-01-01T00:00:00Z", "test"))
            verdict(
                parsed is JsonParseResult.Success && parsed.batch.stations == stations.map { it.toImported() },
                "Станцій: ${stations.size}",
                "JSON змінив дані станцій"
            )
        },
        check("csv.stations", "CSV станцій імпортується без помилок") {
            val table = StationCsv.toTable(SampleStations.all)
            val batch = StationCsv.fromTable(table)
            verdict(batch.issues.isEmpty() && batch.stations.size == table.rows.size, "Рядків: ${table.rows.size}", "Є рядки з помилками")
        },
        check("plurals", "Відмінювання: 1 станція, 2 станції, 5 станцій") {
            val forms = listOf(1, 2, 5, 11, 21, 22, 25).map { pluralUk(it, "станція", "станції", "станцій") }
            verdict(
                forms == listOf("станція", "станції", "станцій", "станцій", "станція", "станції", "станцій"),
                "Усі форми правильні",
                "Неправильні форми: $forms"
            )
        },
        check("chart.scale", "Графіки: шкала осі охоплює дані") {
            val scale = ChartMath.niceScale(3.0, 97.0)
            verdict(scale.min <= 3.0 && scale.max >= 97.0, "Шкала ${scale.min}..${scale.max}", "Шкала не охоплює діапазон")
        },
        check("animation.race", "Анімація: рейтинг сортується за значенням") {
            val rows = BarRace.rank(listOf(RaceItem(1, "A", 1.0), RaceItem(2, "B", 5.0), RaceItem(3, "C", 3.0)))
            verdict(rows.map { it.item.id } == listOf(2L, 3L, 1L), "Порядок B, C, A", "Рейтинг впорядковано неправильно")
        },
        check("animation.load", "Навантаження: межі статусів") {
            verdict(
                LoadBands.status(60) == ThresholdStatus.NORMAL &&
                    LoadBands.status(61) == ThresholdStatus.WARNING &&
                    LoadBands.status(86) == ThresholdStatus.CRITICAL,
                "60, 61 і 86 відносяться до правильних смуг",
                "Межі статусів зсунуті"
            )
        },
        check("files.names", "Файли: небезпечні імена очищаються") {
            val name = FileTypes.sanitizeName("../../etc/pass?wd.txt")
            verdict(name == "passwd.txt", "Результат: $name", "Результат: $name")
        },
        check("files.types", "Файли: виконувані типи блокуються") {
            verdict(
                !FileTypes.isAllowed("application/vnd.android.package-archive", "a.apk") && FileTypes.isAllowed("image/png", "a.png"),
                "APK заблоковано, PNG дозволено",
                "Фільтр типів працює неправильно"
            )
        },
        check("image.sizing", "Зображення: розрахунок зменшення") {
            val sample = ImageSizing.inSampleSize(4000, 3000, 1000, 750)
            val fit = ImageSizing.fitWithin(4000, 3000, 1600)
            verdict(sample == 4 && fit == (1600 to 1200), "inSampleSize 4, розмір 1600x1200", "sample=$sample fit=$fit")
        },
        check("report.pages", "PDF: довга таблиця переноситься на сторінки") {
            val rows = (1..150).map { listOf("R$it", "Станція $it", "Район", "Працює", "50") }
            val document = ReportDocument(
                "Тест", "", "", "",
                listOf(ReportBlock.Table(listOf("Код", "Назва", "Район", "Стан", "%"), rows))
            )
            val pages = ReportLayouter(PageSpec(), EstimatedTextMeasurer()).layout(document)
            val headers = pages.map { page -> page.items.count { it is DrawItem.Text && it.text == "Код" } }
            verdict(pages.size > 1 && headers.all { it == 1 }, "Сторінок: ${pages.size}, заголовок на кожній", "Сторінок: ${pages.size}, заголовки: $headers")
        },
        check("report.builders", "PDF: звіт містить усі станції") {
            val document = ReportBuilders.build(SampleStations.all, ReportOptions(kind = ReportKind.NETWORK), "тест")
            val table = document.blocks.filterIsInstance<ReportBlock.Table>().singleOrNull()
            verdict(table != null && table.rows.size == SampleStations.all.size, "Рядків: ${table?.rows?.size}", "Таблиця неповна")
        }
    )

    fun data(workDir: File): List<SelfCheck> = listOf(
        SelfCheck("store.files", CheckGroup.DATA, "Сховище вкладень: запис, читання, видалення") {
            val store = FileAttachmentStore(File(workDir, "selfcheck-attachments"), StoreLimits(1_000, 5_000))
            val bytes = ByteArray(64) { it.toByte() }
            val added = store.add(1L, "перевірка.txt", "text/plain", bytes)
            if (added !is AddResult.Added) {
                CheckResult.failed("Файл не додано")
            } else {
                val same = store.fileOf(added.attachment).readBytes().contentEquals(bytes)
                val deleted = store.delete(added.attachment.id)
                verdict(same && deleted && store.list().isEmpty(), "Файл записано, прочитано й видалено", "Вміст або видалення некоректні")
            }
        },
        SelfCheck("store.limits", CheckGroup.DATA, "Сховище вкладень: ліміти розміру", {
            val store = FileAttachmentStore(File(workDir, "selfcheck-limits"), StoreLimits(10, 15))
            val big = store.add(1L, "big.bin", "application/octet-stream", ByteArray(11))
            val first = store.add(1L, "a.bin", "application/octet-stream", ByteArray(10))
            val second = store.add(1L, "b.bin", "application/octet-stream", ByteArray(10))
            store.list().forEach { store.delete(it.id) }
            verdict(
                big is AddResult.Rejected && first is AddResult.Added && second is AddResult.Rejected,
                "Завеликий файл і перевищення квоти відхилено",
                "Ліміти не спрацювали"
            )
        }),
        SelfCheck("import.stations", CheckGroup.DATA, "Імпорт: додавання й пропуск дублікатів", {
            val repository = SimulatedStationRepository(latencyMs = 0)
            val before = repository.stations.value.size
            val station = ImportedStation("Самоперевірка", "Тестовий", StationType.STREET, 4, 1.0, 50.0, 30.0)
            val report = runBlocking { StationImporter.import(repository, ImportBatch(listOf(station, station), emptyList())) }
            verdict(
                report.added == 1 && report.skippedDuplicates == 1 && repository.stations.value.size == before + 1,
                "Додано 1, дублікат пропущено",
                "Імпорт: ${report.added} додано, ${report.skippedDuplicates} пропущено"
            )
        })
    )
}
