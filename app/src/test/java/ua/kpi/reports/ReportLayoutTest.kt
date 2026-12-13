package ua.kpi.reports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportLayoutTest {

    private val measurer = EstimatedTextMeasurer()
    private val spec = PageSpec()

    private fun document(vararg blocks: ReportBlock) = ReportDocument(
        title = "Звіт",
        subtitle = "Перевірка розкладки",
        author = "Тест",
        generatedAt = "01.01.2026",
        blocks = blocks.toList()
    )

    private fun texts(pages: List<PageLayout>): List<DrawItem.Text> =
        pages.flatMap { it.items }.filterIsInstance<DrawItem.Text>()

    @Test
    fun wrapBreaksAtWordBoundaries() {
        assertEquals(
            listOf("раз два три", "чотири", "п'ять"),
            TextWrap.wrap("раз два три чотири п'ять", 60f, 10.5f, false, measurer)
        )
    }

    @Test
    fun wrapKeepsExplicitLineBreaksAndEmptyText() {
        assertEquals(listOf(""), TextWrap.wrap("", 100f, 10f, false, measurer))
        assertEquals(listOf("a", "b"), TextWrap.wrap("a\nb", 100f, 10f, false, measurer))
        assertEquals(listOf("a", "", "b"), TextWrap.wrap("a\n\nb", 100f, 10f, false, measurer))
    }

    @Test
    fun veryLongWordsAreSplitToFit() {
        val word = "а".repeat(250)
        val lines = TextWrap.wrap(word, 105f, 10f, false, measurer)
        assertTrue(lines.size > 1)
        assertTrue(lines.all { it.length <= 21 })
        assertEquals(word, lines.joinToString(""))
    }

    @Test
    fun fitAddsAnEllipsisOnlyWhenNeeded() {
        assertEquals("Коротка", TextWrap.fit("Коротка", 200f, 9f, false, measurer))
        val cut = TextWrap.fit("Дуже довга назва станції вуличного освітлення", 60f, 9f, false, measurer)
        assertTrue(cut.endsWith("…"))
        assertTrue(measurer.width(cut, 9f, false) <= 60f)
    }

    @Test
    fun aShortDocumentFitsOnOnePage() {
        val pages = ReportLayouter(spec, measurer).layout(
            document(ReportBlock.Heading("Розділ"), ReportBlock.Paragraph("Короткий текст звіту."))
        )
        assertEquals(1, pages.size)
        assertEquals(1, pages[0].number)
        assertTrue(texts(pages).any { it.text == "Звіт" && it.bold })
    }

    @Test
    fun aLongTableContinuesOnNewPagesWithARepeatedHeader() {
        val rows = (1..120).map { listOf("R%03d".format(it), "Станція $it", "Печерський", "Працює", "${it % 100}") }
        val pages = ReportLayouter(spec, measurer).layout(
            document(ReportBlock.Table(listOf("Код", "Назва", "Район", "Стан", "Навантаження"), rows))
        )
        assertTrue("Сторінок: ${pages.size}", pages.size >= 3)
        assertEquals(pages.indices.map { it + 1 }, pages.map { it.number })
        pages.forEach { page ->
            assertEquals(1, page.items.filterIsInstance<DrawItem.Text>().count { it.text == "Код" })
        }
        assertEquals(120, texts(pages).count { it.text.startsWith("R") && it.text.length == 4 })
    }

    @Test
    fun everythingStaysInsideTheContentArea() {
        val rows = (1..80).map { listOf("Рядок $it", "Дуже довгий текст у комірці, що переноситься на кілька рядків $it") }
        val pages = ReportLayouter(spec, measurer).layout(
            document(
                ReportBlock.Heading("Заголовок"),
                ReportBlock.Paragraph("слово ".repeat(600)),
                ReportBlock.Table(listOf("Назва", "Опис"), rows, weights = listOf(1f, 3f)),
                ReportBlock.KeyValues(listOf("Станцій" to "27", "Потужність" to "55 кВт"))
            )
        )
        val right = spec.contentLeft + spec.contentWidth
        texts(pages).forEach { item ->
            assertTrue("Нижче поля: ${item.text}", item.baseline <= spec.contentBottom + 0.01f)
            assertTrue("Вище поля: ${item.text}", item.baseline >= spec.contentTop)
            if (item.align == TextAlign.RIGHT) {
                assertTrue(item.x <= right + 0.01f)
            } else {
                assertTrue(item.x >= spec.contentLeft - 0.01f)
            }
        }
    }

    @Test
    fun aHeadingIsNeverLeftAloneAtTheBottomOfAPage() {
        val tiny = PageSpec(width = 300f, height = 260f, margin = 20f, headerHeight = 10f, footerHeight = 10f)
        for (fillers in 1..15) {
            val blocks = (1..fillers).map { ReportBlock.Paragraph("строка $it") } +
                listOf(ReportBlock.Heading("Заголовок"), ReportBlock.Paragraph("Текст після заголовка"))
            val pages = ReportLayouter(tiny, measurer).layout(document(*blocks.toTypedArray()))
            val headingPage = pages.first { page -> page.items.any { it is DrawItem.Text && it.text == "Заголовок" } }.number
            val bodyPage = pages.first { page -> page.items.any { it is DrawItem.Text && it.text == "Текст після заголовка" } }.number
            assertEquals("Заголовок і текст розійшлись при $fillers рядках", headingPage, bodyPage)
        }
    }

    @Test
    fun barLengthsAreProportionalToTheValues() {
        val pages = ReportLayouter(spec, measurer).layout(
            document(
                ReportBlock.BarChart(
                    "Потужність",
                    listOf(BarEntry("А", 10.0, 0xFF111111.toInt()), BarEntry("Б", 5.0, 0xFF222222.toInt()))
                )
            )
        )
        val rects = pages.flatMap { it.items }.filterIsInstance<DrawItem.Rect>()
        val first = rects.first { it.fillArgb == 0xFF111111.toInt() }
        val second = rects.first { it.fillArgb == 0xFF222222.toInt() }
        assertEquals(333f, first.width, 0.01f)
        assertEquals(first.width / 2f, second.width, 0.01f)
    }

    @Test
    fun keyValuesDrawLabelsAndValues() {
        val pages = ReportLayouter(spec, measurer).layout(
            document(ReportBlock.KeyValues(listOf("Станцій" to "27", "Економія" to "12,5%")))
        )
        val labels = texts(pages).map { it.text }
        assertTrue(labels.containsAll(listOf("Станцій", "27", "Економія", "12,5%")))
    }

    @Test
    fun accentsAndAlignmentFollowTheTableOptions() {
        val pages = ReportLayouter(spec, measurer).layout(
            document(
                ReportBlock.Table(
                    header = listOf("Станція", "Стан", "Навантаження"),
                    rows = listOf(listOf("ШК-01", "Несправність", "95"), listOf("ШК-02", "Працює", "40")),
                    rightAligned = setOf(2),
                    accentColumn = 1,
                    rowAccents = listOf(ReportStyle.RED, null)
                )
            )
        )
        val all = texts(pages)
        val fault = all.first { it.text == "Несправність" }
        assertEquals(ReportStyle.RED, fault.colorArgb)
        assertTrue(fault.bold)
        val normal = all.first { it.text == "Працює" }
        assertEquals(ReportStyle.TEXT, normal.colorArgb)
        assertEquals(TextAlign.RIGHT, all.first { it.text == "95" }.align)
        assertEquals(TextAlign.LEFT, all.first { it.text == "ШК-01" }.align)
    }

    @Test
    fun chromeShowsPageNumbersAndTheDocumentTitle() {
        val doc = document()
        val items = ReportChrome.items(spec, doc, 2, 5)
        val textItems = items.filterIsInstance<DrawItem.Text>().map { it.text }
        assertTrue(textItems.contains("Сторінка 2 з 5"))
        assertTrue(textItems.contains("Звіт"))
        assertTrue(textItems.contains("01.01.2026"))
        assertEquals(2, items.filterIsInstance<DrawItem.Line>().size)
    }
}
