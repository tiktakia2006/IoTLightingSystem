package ua.kpi.reports

import java.util.Locale

data class BarEntry(val label: String, val value: Double, val colorArgb: Int)

sealed interface ReportBlock {
    data class Heading(val text: String, val level: Int = 1) : ReportBlock
    data class Paragraph(val text: String) : ReportBlock
    data class KeyValues(val rows: List<Pair<String, String>>) : ReportBlock
    data class Table(
        val header: List<String>,
        val rows: List<List<String>>,
        val weights: List<Float> = emptyList(),
        val rightAligned: Set<Int> = emptySet(),
        val accentColumn: Int? = null,
        val rowAccents: List<Int?> = emptyList()
    ) : ReportBlock
    data class BarChart(val title: String, val entries: List<BarEntry>) : ReportBlock
    data class Spacer(val heightPt: Float) : ReportBlock
}

data class ReportDocument(
    val title: String,
    val subtitle: String,
    val author: String,
    val generatedAt: String,
    val blocks: List<ReportBlock>
)

object ReportStyle {
    const val TITLE = 20f
    const val SUBTITLE = 11f
    const val H1 = 15f
    const val H2 = 12.5f
    const val BODY = 10.5f
    const val SMALL = 9f
    const val TABLE = 9.5f
    const val LINE_FACTOR = 1.3f

    val TEXT: Int = 0xFF212121.toInt()
    val MUTED: Int = 0xFF616161.toInt()
    val RULE: Int = 0xFFBDBDBD.toInt()
    val HEADER_FILL: Int = 0xFFEEEEEE.toInt()
    val TRACK: Int = 0xFFE0E0E0.toInt()
    val ACCENT: Int = 0xFF1565C0.toInt()
    val GREEN: Int = 0xFF2E7D32.toInt()
    val AMBER: Int = 0xFFF9A825.toInt()
    val GREY: Int = 0xFF757575.toInt()
    val RED: Int = 0xFFC62828.toInt()
}

object ReportFormat {
    private val UK: Locale = Locale.forLanguageTag("uk-UA")

    fun number(value: Double, decimals: Int = 1): String = String.format(UK, "%.${decimals}f", value)
}
