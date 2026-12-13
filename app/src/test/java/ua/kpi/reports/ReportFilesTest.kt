package ua.kpi.reports

import java.io.File
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReportFilesTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun fileNamesContainTheKindAndTheTimestamp() {
        assertEquals(
            "report_energy_20231114_221320.pdf",
            ReportFiles.fileName(ReportKind.ENERGY, 1_700_000_000_000L, ZoneOffset.UTC)
        )
        assertEquals(
            "report_network_20231114_221320.pdf",
            ReportFiles.fileName(ReportKind.NETWORK, 1_700_000_000_000L, ZoneOffset.UTC)
        )
    }

    @Test
    fun theKindCanBeReadBackFromTheName() {
        ReportKind.values().forEach { kind ->
            assertEquals(kind, ReportFiles.kindOf(ReportFiles.fileName(kind, 1L, ZoneOffset.UTC)))
        }
        assertNull(ReportFiles.kindOf("notes.pdf"))
        assertNull(ReportFiles.kindOf("report_unknown_20231114_221320.pdf"))
        assertNull(ReportFiles.kindOf("report_energy_20231114_221320.txt"))
    }

    @Test
    fun listingReturnsOnlyReportsNewestFirst() {
        val older = File(folder.root, "report_network_20230101_000000.pdf").apply { writeText("a"); setLastModified(1_000L) }
        val newer = File(folder.root, "report_energy_20240101_000000.pdf").apply { writeText("bb"); setLastModified(2_000L) }
        File(folder.root, "other.pdf").writeText("x")
        File(folder.root, "report_network_20230101_000000.txt").writeText("y")

        assertEquals(listOf(newer.name, older.name), ReportFiles.list(folder.root).map { it.name })
        assertEquals(3L, ReportFiles.totalBytes(folder.root))
    }

    @Test
    fun clearingDeletesOnlyReports() {
        File(folder.root, "report_network_20230101_000000.pdf").writeText("a")
        File(folder.root, "report_incidents_20230101_000001.pdf").writeText("b")
        val keep = File(folder.root, "keep.txt").apply { writeText("c") }
        assertEquals(2, ReportFiles.clear(folder.root))
        assertTrue(ReportFiles.list(folder.root).isEmpty())
        assertTrue(keep.exists())
    }

    @Test
    fun existingNamesGetANumericSuffix() {
        val name = ReportFiles.fileName(ReportKind.ENERGY, 1_700_000_000_000L, ZoneOffset.UTC)
        assertEquals(name, ReportFiles.uniqueFile(folder.root, name).name)
        File(folder.root, name).writeText("a")
        val second = ReportFiles.uniqueFile(folder.root, name)
        assertEquals("report_energy_20231114_221320_2.pdf", second.name)
        second.writeText("b")
        assertEquals("report_energy_20231114_221320_3.pdf", ReportFiles.uniqueFile(folder.root, name).name)
        assertEquals(ReportKind.ENERGY, ReportFiles.kindOf(second.name))
    }

    @Test
    fun aMissingDirectoryHasNoReports() {
        val missing = File(folder.root, "missing")
        assertTrue(ReportFiles.list(missing).isEmpty())
        assertEquals(0L, ReportFiles.totalBytes(missing))
        assertEquals(0, ReportFiles.clear(missing))
    }
}
