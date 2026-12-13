package ua.kpi.attachments

import java.io.File
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.stations.data.SampleStations

class AttachmentsCoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var ids = 0
    private var now = 1_000L

    private fun store(
        root: File = File(folder.root, "attachments"),
        limits: StoreLimits = StoreLimits(maxFileBytes = 100, maxTotalBytes = 250)
    ): FileAttachmentStore = FileAttachmentStore(
        root = root,
        limits = limits,
        clock = { now++ },
        newId = { "id${++ids}" }
    )

    private fun added(result: AddResult): Attachment {
        assertTrue("Очікувалось додавання, отримано $result", result is AddResult.Added)
        return (result as AddResult.Added).attachment
    }

    @Test
    fun kindsFollowTheMimeTypeAndTheExtension() {
        assertEquals(AttachmentKind.PHOTO, FileTypes.kindOf("image/jpeg", "a.jpg"))
        assertEquals(AttachmentKind.PDF, FileTypes.kindOf("application/octet-stream", "scan.PDF"))
        assertEquals(AttachmentKind.TEXT, FileTypes.kindOf("text/plain", "n.txt"))
        assertEquals(AttachmentKind.TEXT, FileTypes.kindOf("application/json", "x"))
        assertEquals(AttachmentKind.TEXT, FileTypes.kindOf("application/octet-stream", "data.csv"))
        assertEquals(
            AttachmentKind.DOCUMENT,
            FileTypes.kindOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "r.docx")
        )
    }

    @Test
    fun executablesAreNotAllowed() {
        assertFalse(FileTypes.isAllowed("application/vnd.android.package-archive", "a.apk"))
        assertFalse(FileTypes.isAllowed("application/pdf", "evil.exe"))
        assertFalse(FileTypes.isAllowed("text/plain", "run.SH"))
        assertTrue(FileTypes.isAllowed("image/png", "a.png"))
        assertTrue(FileTypes.isAllowed("application/pdf", "report.pdf"))
    }

    @Test
    fun extensionComesFromTheNameOrFromTheMimeType() {
        assertEquals("jpg", FileTypes.extensionFor("image/jpeg", "photo"))
        assertEquals("docx", FileTypes.extensionFor("x/y", "report.DOCX"))
        assertEquals("bin", FileTypes.extensionFor("x/y", "weird.ext-long!"))
        assertEquals("pdf", FileTypes.extensionFor("application/pdf", ""))
    }

    @Test
    fun namesAreStrippedOfPathsAndForbiddenCharacters() {
        assertEquals("passwd", FileTypes.sanitizeName("../../etc/passwd"))
        assertEquals("file.txt", FileTypes.sanitizeName("C:\\dir\\file?.txt"))
        assertEquals("hidden", FileTypes.sanitizeName("  ..hidden "))
        assertEquals("файл", FileTypes.sanitizeName(""))
        assertEquals("файл", FileTypes.sanitizeName("???"))
        val long = FileTypes.sanitizeName("a".repeat(100) + ".pdf")
        assertEquals(FileTypes.MAX_NAME_LENGTH, long.length)
        assertTrue(long.endsWith(".pdf"))
    }

    @Test
    fun extensionCanBeReplaced() {
        assertEquals("photo.jpg", FileTypes.withExtension("photo.png", "jpg"))
        assertEquals("noext.jpg", FileTypes.withExtension("noext", "jpg"))
        assertEquals(".hidden.jpg", FileTypes.withExtension(".hidden", "jpg"))
    }

    @Test
    fun sizesAreFormattedWithUkrainianUnits() {
        assertEquals("512 Б", FileTypes.formatSize(512))
        assertEquals("1,5 КБ", FileTypes.formatSize(1536))
        assertEquals("2,0 МБ", FileTypes.formatSize(2L * 1024 * 1024))
    }

    @Test
    fun timestampedNamesUseTheGivenZone() {
        assertEquals(
            "Фото_20231114_221320.jpg",
            FileTypes.timestampedName("Фото", "jpg", 1_700_000_000_000L, ZoneOffset.UTC)
        )
    }

    @Test
    fun sampleSizeIsTheLargestPowerOfTwoThatKeepsTheTarget() {
        assertEquals(4, ImageSizing.inSampleSize(4000, 3000, 1000, 750))
        assertEquals(1, ImageSizing.inSampleSize(4000, 3000, 1600, 1600))
        assertEquals(1, ImageSizing.inSampleSize(0, 3000, 1000, 750))
        assertEquals(1, ImageSizing.inSampleSize(4000, 3000, 0, 750))
    }

    @Test
    fun imagesAreScaledProportionallyAndNeverEnlarged() {
        assertEquals(1600 to 1200, ImageSizing.fitWithin(4000, 3000, 1600))
        assertEquals(800 to 600, ImageSizing.fitWithin(800, 600, 1600))
        assertEquals(25 to 1000, ImageSizing.fitWithin(100, 4000, 1000))
        assertEquals(1 to 1000, ImageSizing.fitWithin(1, 4000, 1000))
    }

    @Test
    fun exifOrientationMapsToRotation() {
        assertEquals(90, ImageSizing.rotationFor(6))
        assertEquals(180, ImageSizing.rotationFor(3))
        assertEquals(270, ImageSizing.rotationFor(8))
        assertEquals(0, ImageSizing.rotationFor(1))
        assertEquals(0, ImageSizing.rotationFor(0))
    }

    @Test
    fun addedFilesAreStoredAndListedPerStation() {
        val store = store()
        val bytes = ByteArray(10) { it.toByte() }
        val photo = added(store.add(1, "Фото щита.jpg", "image/jpeg", bytes))
        added(store.add(2, "Акт.pdf", "application/pdf", ByteArray(20)))

        assertEquals("id1.jpg", photo.fileName)
        assertEquals(AttachmentKind.PHOTO, photo.kind)
        assertEquals(bytes.toList(), store.fileOf(photo).readBytes().toList())
        assertEquals(listOf("Фото щита.jpg"), store.list(1).map { it.displayName })
        assertEquals(listOf("Акт.pdf"), store.list(2).map { it.displayName })
        assertEquals(2, store.list().size)
        assertEquals(30L, store.totalBytes())
    }

    @Test
    fun newestFilesComeFirst() {
        val store = store()
        added(store.add(1, "first.txt", "text/plain", ByteArray(1)))
        added(store.add(1, "second.txt", "text/plain", ByteArray(1)))
        added(store.add(2, "third.txt", "text/plain", ByteArray(1)))
        assertEquals(listOf("third.txt", "second.txt", "first.txt"), store.list().map { it.displayName })
    }

    @Test
    fun unsafeEmptyOversizedAndOverQuotaFilesAreRejected() {
        val store = store()
        assertTrue(store.add(1, "a.apk", "application/vnd.android.package-archive", ByteArray(5)) is AddResult.Rejected)
        assertTrue(store.add(1, "empty.txt", "text/plain", ByteArray(0)) is AddResult.Rejected)
        val tooBig = store.add(1, "big.bin", "application/octet-stream", ByteArray(101)) as AddResult.Rejected
        assertTrue(tooBig.reason.contains("завеликий"))

        added(store.add(1, "one.bin", "application/octet-stream", ByteArray(100)))
        added(store.add(1, "two.bin", "application/octet-stream", ByteArray(100)))
        val full = store.add(1, "three.bin", "application/octet-stream", ByteArray(100)) as AddResult.Rejected
        assertTrue(full.reason.contains("Сховище заповнене"))
        assertEquals(200L, store.totalBytes())
    }

    @Test
    fun namesAreSanitizedWhenStored() {
        val saved = added(store().add(1, "../x?.pdf", "application/pdf", ByteArray(3)))
        assertEquals("x.pdf", saved.displayName)
    }

    @Test
    fun deletingRemovesTheFileAndTheEntry() {
        val store = store()
        val saved = added(store.add(1, "a.txt", "text/plain", ByteArray(4)))
        val file = store.fileOf(saved)
        assertTrue(file.exists())
        assertTrue(store.delete(saved.id))
        assertFalse(file.exists())
        assertTrue(store.list().isEmpty())
        assertFalse(store.delete(saved.id))
    }

    @Test
    fun theIndexSurvivesARestart() {
        val root = File(folder.root, "persist")
        val first = store(root)
        added(first.add(7, "Паспорт станції.pdf", "application/pdf", ByteArray(12)))
        added(first.add(7, "Схема.png", "image/png", ByteArray(8)))

        val second = store(root)
        assertEquals(first.list(), second.list())
        assertEquals(listOf("Схема.png", "Паспорт станції.pdf"), second.list(7).map { it.displayName })
        assertEquals(20L, second.totalBytes())
    }

    @Test
    fun entriesWithoutAFileAndBrokenLinesAreIgnoredOnLoad() {
        val root = File(folder.root, "broken")
        val first = store(root)
        val kept = added(first.add(1, "keep.txt", "text/plain", ByteArray(2)))
        val lost = added(first.add(1, "lost.txt", "text/plain", ByteArray(2)))
        first.fileOf(lost).delete()
        File(root, FileAttachmentStore.INDEX_NAME).appendText("\nthis is not a valid line\nid\tx\ty\n")

        val second = store(root)
        assertEquals(listOf(kept.id), second.list().map { it.id })
    }

    @Test
    fun corruptIndexIsPreservedBeforeAValidIndexIsWritten() {
        val root = File(folder.root, "corrupt-index")
        assertTrue(root.mkdirs())
        val index = File(root, FileAttachmentStore.INDEX_NAME)
        val original = "damaged index\ninvalid record"
        index.writeText(original)
        val store = store(root)

        val added = added(store.add(1, "restored.txt", "text/plain", byteArrayOf(1, 2, 3)))

        val backups = root.listFiles { _, name -> name.startsWith(".index.tsv.corrupt.") }.orEmpty()
        assertEquals(1, backups.size)
        assertEquals(original, backups.single().readText())
        assertEquals(listOf(added.id), store(root).list().map { it.id })
    }

    @Test
    fun indexCorruptedAfterLoadIsPreservedBeforeTheNextChange() {
        val root = File(folder.root, "index-changed-after-load")
        val store = store(root)
        val first = added(store.add(1, "first.txt", "text/plain", byteArrayOf(1)))
        val index = File(root, FileAttachmentStore.INDEX_NAME)
        val damaged = "externally damaged index"
        index.writeText(damaged)

        val second = added(store.add(1, "second.txt", "text/plain", byteArrayOf(2)))

        val backups = root.listFiles { _, name -> name.startsWith(".index.tsv.corrupt.") }.orEmpty()
        assertEquals(1, backups.size)
        assertEquals(damaged, backups.single().readText())
        assertEquals(listOf(second.id, first.id), FileAttachmentStore(root).list().map { it.id })
    }

    @Test
    fun directoryAtIndexPathIsPreservedBeforeRecovery() {
        val root = File(folder.root, "directory-index")
        assertTrue(root.mkdirs())
        val index = File(root, FileAttachmentStore.INDEX_NAME)
        assertTrue(index.mkdirs())
        File(index, "keep.txt").writeText("original")
        val store = store(root)

        val added = added(store.add(1, "after-recovery.txt", "text/plain", byteArrayOf(1)))

        val backups = root.listFiles { _, name -> name.startsWith(".index.tsv.corrupt.") }.orEmpty()
        assertEquals(1, backups.size)
        assertEquals("original", File(backups.single(), "keep.txt").readText())
        assertEquals(listOf(added.id), store(root).list().map { it.id })
    }

    @Test
    fun addIsRejectedWhenTheStoragePathIsNotADirectory() {
        val root = File(folder.root, "blocked-add")
        root.writeText("not a directory")
        val store = store(root)

        val result = store.add(1, "a.txt", "text/plain", ByteArray(4))

        assertTrue(result is AddResult.Rejected)
        assertTrue(store.list().isEmpty())
        assertEquals(0L, store.totalBytes())
        assertEquals("not a directory", root.readText())
    }

    @Test
    fun deleteKeepsTheEntryWhenTheStoragePathBecomesUnavailable() {
        val root = File(folder.root, "blocked-delete")
        val store = store(root)
        val saved = added(store.add(1, "a.txt", "text/plain", ByteArray(4)))
        val movedRoot = File(folder.root, "blocked-delete-backup")
        assertTrue(root.renameTo(movedRoot))
        root.writeText("storage unavailable")

        assertFalse(store.delete(saved.id))
        assertEquals(listOf(saved.id), store.list().map { it.id })
        assertTrue(File(movedRoot, saved.fileName).isFile)
        assertEquals("storage unavailable", root.readText())
    }

    @Test
    fun generatedIdentifiersCannotEscapeTheAttachmentDirectory() {
        val root = File(folder.root, "unsafe-id")
        val unsafeStore = FileAttachmentStore(
            root = root,
            limits = StoreLimits(100, 250),
            clock = { 1_000L },
            newId = { "../outside" }
        )

        val result = unsafeStore.add(1, "safe.txt", "text/plain", byteArrayOf(1))

        assertTrue(result is AddResult.Rejected)
        assertFalse(File(folder.root, "outside.txt").exists())
        assertTrue(unsafeStore.list().isEmpty())
    }

    @Test
    fun fileOfRejectsPathTraversalFromAnUntrustedAttachment() {
        val store = store()
        val forged = Attachment(
            id = "safe",
            stationId = 1,
            displayName = "safe.txt",
            mimeType = "text/plain",
            sizeBytes = 1,
            addedAtMs = 1,
            fileName = "../../outside.txt"
        )

        try {
            store.fileOf(forged)
            fail("Очікувалась відмова для небезпечного шляху")
        } catch (_: IllegalArgumentException) {

        }
    }

    @Test
    fun interruptedDeleteIsRecoveredWhenTheIndexStillReferencesTheFile() {
        val root = File(folder.root, "interrupted-delete")
        val first = store(root)
        val saved = added(first.add(1, "recover.txt", "text/plain", byteArrayOf(1, 2, 3)))
        val payload = File(root, saved.fileName)
        val tombstone = File(root, ".${saved.fileName}.delete")
        assertTrue(payload.renameTo(tombstone))

        val recovered = store(root)

        assertEquals(listOf(saved.id), recovered.list().map { it.id })
        assertTrue(File(root, saved.fileName).exists())
        assertFalse(tombstone.exists())
    }

    @Test
    fun tombstoneFromACommittedDeleteIsCleanedOnRestart() {
        val root = File(folder.root, "committed-delete")
        val first = store(root)
        val saved = added(first.add(1, "removed.txt", "text/plain", byteArrayOf(1, 2, 3)))
        val payload = File(root, saved.fileName)
        val tombstone = File(root, ".${saved.fileName}.delete")
        assertTrue(payload.renameTo(tombstone))
        File(root, FileAttachmentStore.INDEX_NAME).writeText("")

        val recovered = store(root)

        assertTrue(recovered.list().isEmpty())
        assertFalse(tombstone.exists())
    }

    @Test
    fun unreadableOrMissingIndexDoesNotDeleteUnreferencedPayloads() {
        val root = File(folder.root, "missing-index")
        assertTrue(root.mkdirs())
        val payload = File(root, "orphan1.txt")
        payload.writeBytes(byteArrayOf(1, 2, 3))

        FileAttachmentStore(root)

        assertTrue("Payload must be retained when its index is unavailable", payload.exists())
    }

    @Test
    fun csvListingUsesStationCodes() {
        val station = SampleStations.all.first()
        val table = AttachmentCsv.toTable(
            listOf(
                Attachment("a", station.id, "Акт.pdf", "application/pdf", 2048, 5, "a.pdf"),
                Attachment("b", 99_999L, "x.jpg", "image/jpeg", 10, 6, "b.jpg")
            ),
            SampleStations.all
        )
        assertEquals(AttachmentCsv.HEADER, table.header)
        assertEquals(listOf(station.code, "Акт.pdf", "PDF", "application/pdf", "2048", "5"), table.rows[0])
        assertEquals("99999", table.rows[1][0])
    }
    @Test
    fun stationIdsMustBePositive() {
        val store = store()
        assertTrue(store.add(0L, "bad.txt", "text/plain", byteArrayOf(1)) is AddResult.Rejected)
        assertTrue(store.add(-1L, "bad.txt", "text/plain", byteArrayOf(1)) is AddResult.Rejected)
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun fileLookupOnlyAcceptsAttachmentsOwnedByTheStore() {
        val store = store()
        val forged = Attachment(
            id = "id900",
            stationId = 1,
            displayName = "missing.txt",
            mimeType = "text/plain",
            sizeBytes = 1,
            addedAtMs = 1,
            fileName = "id900.txt"
        )

        try {
            store.fileOf(forged)
            fail("Очікувалась відмова для вкладення з іншого сховища")
        } catch (_: IllegalArgumentException) {
            assertTrue(store.list().isEmpty())
        }
    }

}
