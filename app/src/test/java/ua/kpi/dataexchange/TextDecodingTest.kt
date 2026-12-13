package ua.kpi.dataexchange

import org.junit.Assert.assertEquals
import org.junit.Test

class TextDecodingTest {

    private val text = "Київ;Подільський;10"

    @Test
    fun utf8IsDecodedAsIs() {
        assertEquals(text, TextDecoding.decode(text.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun utf8ByteOrderMarkIsRemoved() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8)
        assertEquals(text, TextDecoding.decode(bytes))
    }

    @Test
    fun windows1251FilesFromExcelAreRecognised() {
        val bytes = text.toByteArray(charset("windows-1251"))
        assertEquals(text, TextDecoding.decode(bytes))
    }

    @Test
    fun plainAsciiStaysUnchanged() {
        assertEquals("a,b\n1,2", TextDecoding.decode("a,b\n1,2".toByteArray()))
    }
}
