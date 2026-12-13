package ua.kpi.dataexchange

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.dataexchange.csv.CsvAnalytics
import ua.kpi.dataexchange.csv.CsvCodec
import ua.kpi.dataexchange.csv.CsvError
import ua.kpi.dataexchange.csv.CsvParseResult
import ua.kpi.dataexchange.csv.CsvTable

class CsvCodecTest {

    private fun table(text: String, delimiter: Char = ','): CsvTable {
        val result = CsvCodec.parse(text, delimiter)
        assertTrue("Очікувався успіх, отримано $result", result is CsvParseResult.Success)
        return (result as CsvParseResult.Success).table
    }

    private fun parseError(text: String, delimiter: Char = ','): CsvError {
        val result = CsvCodec.parse(text, delimiter)
        assertTrue("Очікувалась помилка, отримано $result", result is CsvParseResult.Failure)
        return (result as CsvParseResult.Failure).error
    }

    @Test
    fun parsesAHeaderAndRows() {
        val parsed = table("a,b,c\n1,2,3\n4,5,6\n")
        assertEquals(listOf("a", "b", "c"), parsed.header)
        assertEquals(listOf(listOf("1", "2", "3"), listOf("4", "5", "6")), parsed.rows)
    }

    @Test
    fun lastRecordMayHaveNoLineBreak() {
        assertEquals(listOf(listOf("1", "2")), table("a,b\n1,2").rows)
    }

    @Test
    fun windowsAndOldMacLineBreaksAreAccepted() {
        assertEquals(listOf(listOf("1", "2")), table("a,b\r\n1,2\r\n").rows)
        assertEquals(listOf(listOf("1", "2")), table("a,b\r1,2\r").rows)
    }

    @Test
    fun byteOrderMarkIsIgnored() {
        val parsed = table("\uFEFFa,b\n1,2\n")
        assertEquals(listOf("a", "b"), parsed.header)
    }

    @Test
    fun quotedFieldsKeepCommasQuotesAndLineBreaks() {
        assertEquals("Smith, John", table("name,city\n\"Smith, John\",Kyiv\n").rows[0][0])
        assertEquals("He said \"hi\"", table("a,b\n\"He said \"\"hi\"\"\",x\n").rows[0][0])
        val multiline = table("a,b\n\"line1\nline2\",x\nnext,y\n")
        assertEquals("line1\nline2", multiline.rows[0][0])
        assertEquals(listOf("next", "y"), multiline.rows[1])
    }

    @Test
    fun blankLinesAreSkippedButEmptyQuotedFieldsAreKept() {
        assertEquals(listOf(listOf("1", "2"), listOf("3", "4")), table("a,b\n\n1,2\n\n\n3,4\n").rows)
        assertEquals(listOf(listOf("", "x")), table("a,b\n\"\",x\n").rows)
        assertEquals(listOf(listOf("1", "")), table("a,b\n1,\n").rows)
    }

    @Test
    fun headerOnlyFileHasNoRows() {
        val parsed = table("a,b\n")
        assertEquals(listOf("a", "b"), parsed.header)
        assertTrue(parsed.rows.isEmpty())
    }

    @Test
    fun semicolonDelimiterIsSupported() {
        assertEquals(listOf(listOf("1", "2")), table("a;b\n1;2\n", ';').rows)
    }

    @Test
    fun unclosedQuoteReportsTheLineWhereTheRecordStarted() {
        val failure = parseError("a,b\n\"oops,1\n")
        assertEquals(2, failure.line)
        assertEquals("Не закрито лапки", failure.message)
    }

    @Test
    fun columnMismatchReportsTheRecordLine() {
        assertEquals(3, parseError("a,b\n1,2\n3\n").line)
        assertEquals(4, parseError("a,b\n\"x\ny\",1\n3\n").line)
        assertTrue(parseError("a,b\n1,2\n3\n").message.contains("2"))
    }

    @Test
    fun strayQuotesAreRejected() {
        assertEquals(2, parseError("a,b\nab\"c,1\n").line)
        assertEquals(2, parseError("a,b\n\"ab\"c,1\n").line)
    }

    @Test
    fun emptyInputAndEmptyHeaderNamesAreRejected() {
        assertEquals(1, parseError("").line)
        assertEquals(1, parseError("\n\n").line)
        assertEquals(1, parseError("a,,c\n1,2,3\n").line)
    }

    @Test
    fun writeQuotesOnlyWhenNeeded() {
        val written = CsvCodec.write(
            CsvTable(listOf("name", "note"), listOf(listOf("plain", "a,b"), listOf("quote\"d", " padded")))
        )
        assertEquals("name,note\r\nplain,\"a,b\"\r\n\"quote\"\"d\",\" padded\"\r\n", written)
    }

    @Test
    fun roundTripKeepsTrickyValues() {
        val original = CsvTable(
            header = listOf("id", "text"),
            rows = listOf(
                listOf("1", "line1\nline2"),
                listOf("2", "comma, and \"quotes\""),
                listOf("3", ""),
                listOf("4", " leading"),
                listOf("5", "Київ, вул. Хрещатик")
            )
        )
        assertEquals(original, table(CsvCodec.write(original)))
        assertEquals(original, table(CsvCodec.write(original, ';'), ';'))
    }

    @Test
    fun singleColumnEmptyValuesSurviveTheRoundTrip() {
        val original = CsvTable(listOf("x"), listOf(listOf("a"), listOf(""), listOf("b")))
        assertEquals(original, table(CsvCodec.write(original)))
    }

    @Test
    fun delimiterIsDetectedFromTheHeader() {
        assertEquals(',', CsvCodec.detectDelimiter("a,b,c\n1,2,3"))
        assertEquals(';', CsvCodec.detectDelimiter("a;b;c\n1;2;3"))
        assertEquals('\t', CsvCodec.detectDelimiter("a\tb\tc\n1\t2\t3"))
        assertEquals(',', CsvCodec.detectDelimiter(""))
        assertEquals(';', CsvCodec.detectDelimiter("\"a,b\";c\n1;2"))
    }

    @Test
    fun columnLookupIgnoresCaseAndSurroundingSpaces() {
        val parsed = table(" Name ,District\nA,B\n")
        assertEquals(0, parsed.columnIndex("name"))
        assertEquals(listOf("B"), parsed.column("DISTRICT"))
        assertNull(parsed.column("missing"))
    }

    @Test
    fun numbersAcceptDotAndCommaDecimals() {
        assertEquals(3.5, CsvAnalytics.parseNumber("3,5")!!, 1e-9)
        assertEquals(3.5, CsvAnalytics.parseNumber(" 3.5 ")!!, 1e-9)
        assertNull(CsvAnalytics.parseNumber("abc"))
        assertNull(CsvAnalytics.parseNumber("NaN"))
        assertNull(CsvAnalytics.parseNumber("Infinity"))
        assertNull(CsvAnalytics.parseNumber(""))
    }

    @Test
    fun statsDescribeANumericColumn() {
        val parsed = table("v,label\n1,a\n2,b\n3,c\n4,d\nx,e\n")
        val stats = CsvAnalytics.stats(parsed, "v")!!
        assertEquals(4, stats.count)
        assertEquals(1, stats.skipped)
        assertEquals(1.0, stats.min, 1e-9)
        assertEquals(4.0, stats.max, 1e-9)
        assertEquals(2.5, stats.mean, 1e-9)
        assertEquals(2.5, stats.median, 1e-9)
        assertEquals(Math.sqrt(1.25), stats.stdDev, 1e-9)
        assertNull(CsvAnalytics.stats(parsed, "label"))
        assertNull(CsvAnalytics.stats(parsed, "missing"))
    }

    @Test
    fun medianOfAnOddCountIsTheMiddleValue() {
        val parsed = table("v\n9\n1\n5\n")
        assertEquals(5.0, CsvAnalytics.stats(parsed, "v")!!.median, 1e-9)
    }

    @Test
    fun numericColumnsSkipTextAndEmptyColumns() {
        val parsed = table("id,name,power,note\n1,A,2.5,\n2,B,3,\n")
        assertEquals(listOf("id", "power"), CsvAnalytics.numericColumns(parsed))
    }
}
