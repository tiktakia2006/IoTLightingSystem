package ua.kpi.reports

enum class TextAlign { LEFT, RIGHT, CENTER }

data class PageSpec(
    val width: Float = 595f,
    val height: Float = 842f,
    val margin: Float = 40f,
    val headerHeight: Float = 30f,
    val footerHeight: Float = 30f
) {
    val contentLeft: Float
        get() = margin
    val contentWidth: Float
        get() = width - margin * 2
    val contentTop: Float
        get() = margin + headerHeight
    val contentBottom: Float
        get() = height - margin - footerHeight
}

interface TextMeasurer {
    fun width(text: String, sizePt: Float, bold: Boolean): Float
}

class EstimatedTextMeasurer(
    private val regularFactor: Float = 0.5f,
    private val boldFactor: Float = 0.55f
) : TextMeasurer {
    override fun width(text: String, sizePt: Float, bold: Boolean): Float =
        text.length * sizePt * (if (bold) boldFactor else regularFactor)
}

sealed interface DrawItem {
    data class Text(
        val x: Float,
        val baseline: Float,
        val text: String,
        val sizePt: Float,
        val bold: Boolean,
        val colorArgb: Int,
        val align: TextAlign = TextAlign.LEFT
    ) : DrawItem

    data class Line(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val widthPt: Float,
        val colorArgb: Int
    ) : DrawItem

    data class Rect(val x: Float, val y: Float, val width: Float, val height: Float, val fillArgb: Int) : DrawItem
}

data class PageLayout(val number: Int, val items: List<DrawItem>)

object TextWrap {
    fun wrap(text: String, maxWidth: Float, sizePt: Float, bold: Boolean, measurer: TextMeasurer): List<String> {
        if (text.isEmpty()) return listOf("")
        val result = ArrayList<String>()
        for (paragraph in text.split('\n')) {
            if (paragraph.isEmpty()) {
                result.add("")
                continue
            }
            var line = ""
            for (word in paragraph.split(' ')) {
                if (word.isEmpty()) continue
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (measurer.width(candidate, sizePt, bold) <= maxWidth) {
                    line = candidate
                    continue
                }
                if (line.isNotEmpty()) {
                    result.add(line)
                    line = ""
                }
                var rest = word
                while (measurer.width(rest, sizePt, bold) > maxWidth && rest.length > 1) {
                    var cut = rest.length - 1
                    while (cut > 1 && measurer.width(rest.substring(0, cut), sizePt, bold) > maxWidth) cut--
                    result.add(rest.substring(0, cut))
                    rest = rest.substring(cut)
                }
                line = rest
            }
            result.add(line)
        }
        return result
    }

    fun fit(text: String, maxWidth: Float, sizePt: Float, bold: Boolean, measurer: TextMeasurer): String {
        if (measurer.width(text, sizePt, bold) <= maxWidth) return text
        var end = text.length
        while (end > 1 && measurer.width(text.substring(0, end) + "…", sizePt, bold) > maxWidth) end--
        return text.substring(0, end) + "…"
    }
}

class ReportLayouter(
    private val spec: PageSpec,
    private val measurer: TextMeasurer
) {
    fun layout(document: ReportDocument): List<PageLayout> {
        val pages = ArrayList<PageLayout>()
        var current = ArrayList<DrawItem>()
        var y = spec.contentTop
        val left = spec.contentLeft
        val width = spec.contentWidth

        fun breakPage() {
            pages.add(PageLayout(pages.size + 1, current))
            current = ArrayList()
            y = spec.contentTop
        }

        fun ensure(height: Float) {
            if (y + height > spec.contentBottom && y > spec.contentTop) breakPage()
        }

        fun lineHeight(size: Float): Float = size * ReportStyle.LINE_FACTOR

        fun text(x: Float, size: Float, value: String, bold: Boolean, color: Int, align: TextAlign = TextAlign.LEFT) {
            current.add(DrawItem.Text(x, y + size, value, size, bold, color, align))
        }

        text(left, ReportStyle.TITLE, document.title, true, ReportStyle.TEXT)
        y += lineHeight(ReportStyle.TITLE)
        if (document.subtitle.isNotEmpty()) {
            text(left, ReportStyle.SUBTITLE, document.subtitle, false, ReportStyle.MUTED)
            y += lineHeight(ReportStyle.SUBTITLE)
        }
        val meta = listOf(document.generatedAt, document.author).filter { it.isNotEmpty() }.joinToString(" · ")
        if (meta.isNotEmpty()) {
            text(left, ReportStyle.SMALL, meta, false, ReportStyle.MUTED)
            y += lineHeight(ReportStyle.SMALL)
        }
        y += 4f
        current.add(DrawItem.Line(left, y, left + width, y, 1f, ReportStyle.ACCENT))
        y += 8f

        for (block in document.blocks) {
            when (block) {
                is ReportBlock.Spacer -> y += block.heightPt
                is ReportBlock.Heading -> {
                    val size = if (block.level <= 1) ReportStyle.H1 else ReportStyle.H2
                    val before = if (block.level <= 1) 8f else 6f
                    val lines = TextWrap.wrap(block.text, width, size, true, measurer)
                    ensure(before + lines.size * lineHeight(size) + lineHeight(ReportStyle.BODY) * 2)
                    if (y > spec.contentTop) y += before
                    lines.forEach { line ->
                        text(left, size, line, true, ReportStyle.TEXT)
                        y += lineHeight(size)
                    }
                    y += 4f
                }
                is ReportBlock.Paragraph -> {
                    val lines = TextWrap.wrap(block.text, width, ReportStyle.BODY, false, measurer)
                    lines.forEach { line ->
                        ensure(lineHeight(ReportStyle.BODY))
                        text(left, ReportStyle.BODY, line, false, ReportStyle.TEXT)
                        y += lineHeight(ReportStyle.BODY)
                    }
                    y += 4f
                }
                is ReportBlock.KeyValues -> {
                    val rowHeight = lineHeight(ReportStyle.BODY) + 4f
                    val valueX = left + width * 0.6f
                    block.rows.forEach { row ->
                        ensure(rowHeight)
                        text(left, ReportStyle.BODY, row.first, false, ReportStyle.MUTED)
                        text(valueX, ReportStyle.BODY, row.second, true, ReportStyle.TEXT)
                        y += rowHeight - 2f
                        current.add(DrawItem.Line(left, y, left + width, y, 0.5f, ReportStyle.RULE))
                        y += 2f
                    }
                    y += 4f
                }
                is ReportBlock.BarChart -> {
                    val rowHeight = 15f
                    val labelWidth = 130f
                    val valueWidth = 52f
                    val barX = left + labelWidth
                    val barWidth = width - labelWidth - valueWidth
                    ensure(lineHeight(ReportStyle.H2) + rowHeight * minOf(3, block.entries.size))
                    text(left, ReportStyle.H2, block.title, true, ReportStyle.TEXT)
                    y += lineHeight(ReportStyle.H2) + 2f
                    val top = block.entries.maxOfOrNull { it.value }?.takeIf { it > 0.0 } ?: 1.0
                    block.entries.forEach { entry ->
                        ensure(rowHeight)
                        val label = TextWrap.fit(entry.label, labelWidth - 6f, ReportStyle.SMALL, false, measurer)
                        current.add(DrawItem.Text(left, y + rowHeight - 4f, label, ReportStyle.SMALL, false, ReportStyle.TEXT))
                        current.add(DrawItem.Rect(barX, y + 3f, barWidth, rowHeight - 6f, ReportStyle.TRACK))
                        val filled = (barWidth * (entry.value / top)).toFloat().coerceIn(0f, barWidth)
                        if (filled > 0f) {
                            current.add(DrawItem.Rect(barX, y + 3f, filled, rowHeight - 6f, entry.colorArgb))
                        }
                        current.add(
                            DrawItem.Text(
                                barX + barWidth + 4f, y + rowHeight - 4f, ReportFormat.number(entry.value, 1),
                                ReportStyle.SMALL, true, ReportStyle.TEXT
                            )
                        )
                        y += rowHeight
                    }
                    y += 6f
                }
                is ReportBlock.Table -> {
                    val count = block.header.size
                    val weights = if (block.weights.size == count && block.weights.sum() > 0f) block.weights else List(count) { 1f }
                    val total = weights.sum()
                    val widths = weights.map { it / total * width }
                    val starts = ArrayList<Float>()
                    var offset = left
                    widths.forEach {
                        starts.add(offset)
                        offset += it
                    }
                    val pad = 4f
                    val vertical = 3f

                    fun wrapped(cells: List<String>, bold: Boolean): List<List<String>> =
                        cells.mapIndexed { index, cell ->
                            TextWrap.wrap(cell, widths[index] - pad * 2, ReportStyle.TABLE, bold, measurer)
                        }

                    fun heightOf(lines: List<List<String>>): Float =
                        (lines.maxOfOrNull { it.size } ?: 1) * lineHeight(ReportStyle.TABLE) + vertical * 2

                    fun drawRow(lines: List<List<String>>, bold: Boolean, accent: Int?, fill: Int?) {
                        val rowHeight = heightOf(lines)
                        if (fill != null) current.add(DrawItem.Rect(left, y, width, rowHeight, fill))
                        lines.forEachIndexed { column, cellLines ->
                            val isRight = column in block.rightAligned
                            val x = if (isRight) starts[column] + widths[column] - pad else starts[column] + pad
                            val useAccent = accent != null && column == block.accentColumn
                            cellLines.forEachIndexed { lineIndex, line ->
                                current.add(
                                    DrawItem.Text(
                                        x = x,
                                        baseline = y + vertical + ReportStyle.TABLE + lineIndex * lineHeight(ReportStyle.TABLE),
                                        text = line,
                                        sizePt = ReportStyle.TABLE,
                                        bold = bold || useAccent,
                                        colorArgb = if (useAccent && accent != null) accent else ReportStyle.TEXT,
                                        align = if (isRight) TextAlign.RIGHT else TextAlign.LEFT
                                    )
                                )
                            }
                        }
                        y += rowHeight
                        current.add(DrawItem.Line(left, y, left + width, y, 0.5f, ReportStyle.RULE))
                    }

                    val headerLines = wrapped(block.header, true)
                    val firstRowLines = block.rows.firstOrNull()?.let { wrapped(it, false) }
                    ensure(heightOf(headerLines) + (firstRowLines?.let { heightOf(it) } ?: 0f))
                    drawRow(headerLines, true, null, ReportStyle.HEADER_FILL)
                    block.rows.forEachIndexed { rowIndex, cells ->
                        val rowLines = wrapped(cells, false)
                        if (y + heightOf(rowLines) > spec.contentBottom && y > spec.contentTop) {
                            breakPage()
                            drawRow(headerLines, true, null, ReportStyle.HEADER_FILL)
                        }
                        drawRow(rowLines, false, block.rowAccents.getOrNull(rowIndex), null)
                    }
                    y += 8f
                }
            }
        }
        pages.add(PageLayout(pages.size + 1, current))
        return pages
    }
}

object ReportChrome {
    fun items(spec: PageSpec, document: ReportDocument, pageNumber: Int, pageCount: Int): List<DrawItem> {
        val left = spec.contentLeft
        val right = spec.contentLeft + spec.contentWidth
        val headerRule = spec.margin + spec.headerHeight - 6f
        val footerRule = spec.height - spec.margin - spec.footerHeight + 6f
        return listOf(
            DrawItem.Text(left, spec.margin + 12f, document.title, ReportStyle.SMALL, false, ReportStyle.MUTED),
            DrawItem.Line(left, headerRule, right, headerRule, 0.5f, ReportStyle.RULE),
            DrawItem.Line(left, footerRule, right, footerRule, 0.5f, ReportStyle.RULE),
            DrawItem.Text(left, spec.height - spec.margin - 4f, document.generatedAt, ReportStyle.SMALL, false, ReportStyle.MUTED),
            DrawItem.Text(
                right, spec.height - spec.margin - 4f, "Сторінка $pageNumber з $pageCount",
                ReportStyle.SMALL, false, ReportStyle.MUTED, TextAlign.RIGHT
            )
        )
    }
}
