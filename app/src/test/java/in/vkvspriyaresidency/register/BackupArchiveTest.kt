package `in`.vkvspriyaresidency.register

import `in`.vkvspriyaresidency.register.backup.BackupArchiveManager
import `in`.vkvspriyaresidency.register.backup.BackupSerializer
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {
    @Test
    fun zipRoundTripRestoresEntriesAndAllIdPhotos() {
        val tempDir = Files.createTempDirectory("vkv_zip_test").toFile()
        try {
            val photo1 = File(tempDir, "id_alpha.jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3)) }
            val photo2 = File(tempDir, "id_beta.jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 4, 5, 6, 7)) }
            val fakeDb = File(tempDir, "priya_residency_register.db").apply { writeBytes("sqlite-dummy".toByteArray()) }

            val entries = listOf(
                RoomRegistration(
                    id = 1L,
                    unitCode = "1A1",
                    guestName = "Arun Nair",
                    phone = "9847012345",
                    guestCount = 4,
                    checkInEpochDay = LocalDate.of(2026, 12, 30).toEpochDay(),
                    checkOutEpochDay = LocalDate.of(2027, 1, 1).toEpochDay(),
                    idProofType = "Aadhaar",
                    idProofNumber = "123456789012",
                    idProofPhotoPath = "id_alpha.jpg"
                ),
                RoomRegistration(
                    id = 2L,
                    unitCode = "2A2",
                    guestName = "Meera K",
                    phone = "9446098765",
                    guestCount = 2,
                    checkInEpochDay = LocalDate.of(2026, 12, 29).toEpochDay(),
                    checkOutEpochDay = LocalDate.of(2027, 1, 5).toEpochDay(),
                    idProofType = "Passport",
                    idProofNumber = "Z9876543",
                    idProofPhotoPath = "id_beta.jpg"
                )
            )

            val zipFile = File(tempDir, "backup.zip")
            val packedPhotos = BackupArchiveManager.packZip(
                destinationZip = zipFile,
                jsonBytes = BackupSerializer.toJson(entries).toByteArray(StandardCharsets.UTF_8),
                csvBytes = BackupSerializer.toCsv(entries).toByteArray(StandardCharsets.UTF_8),
                dbFile = fakeDb,
                photoFiles = listOf(photo1, photo2)
            )
            assertEquals(2, packedPhotos)

            val restoreDir = File(tempDir, "restored_photos")
            val result = FileInputStream(zipFile).use { stream ->
                BackupArchiveManager.unpackZipOrJson(stream, restoreDir)
            }

            assertTrue(result.wasZipArchive)
            assertEquals(2, result.entries.size)
            assertEquals(2, result.restoredPhotoCount)
            assertEquals("id_alpha.jpg", result.entries[0].idProofPhotoPath)
            assertEquals("id_beta.jpg", result.entries[1].idProofPhotoPath)
            assertArrayEquals(photo1.readBytes(), File(restoreDir, "id_alpha.jpg").readBytes())
            assertArrayEquals(photo2.readBytes(), File(restoreDir, "id_beta.jpg").readBytes())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun legacyJsonStreamRestoresCleanly() {
        val tempDir = Files.createTempDirectory("vkv_json_test").toFile()
        try {
            val entries = listOf(
                RoomRegistration(
                    id = 5L,
                    unitCode = "1A2",
                    guestName = "Legacy User",
                    phone = "9895001122",
                    checkInEpochDay = LocalDate.of(2026, 12, 30).toEpochDay(),
                    checkOutEpochDay = LocalDate.of(2026, 12, 31).toEpochDay()
                )
            )
            val jsonFile = File(tempDir, "legacy.json").apply {
                writeText(BackupSerializer.toJson(entries), StandardCharsets.UTF_8)
            }

            val result = FileInputStream(jsonFile).use { stream ->
                BackupArchiveManager.unpackZipOrJson(stream, File(tempDir, "photos"))
            }

            assertFalse(result.wasZipArchive)
            assertEquals(1, result.entries.size)
            assertEquals(0, result.restoredPhotoCount)
            assertEquals("Legacy User", result.entries.first().guestName)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun zipSlipPhotoNamesAreRejected() {
        assertNull(BackupArchiveManager.sanitizePhotoFileName("../evil.jpg"))
        assertNull(BackupArchiveManager.sanitizePhotoFileName("subdir/photo.jpg"))
        assertNull(BackupArchiveManager.sanitizePhotoFileName("script.sh"))
        assertEquals("id_1234abcd.jpg", BackupArchiveManager.sanitizePhotoFileName("id_1234abcd.jpg"))

        val tempDir = Files.createTempDirectory("vkv_slip_test").toFile()
        try {
            val zipFile = File(tempDir, "slip.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry(BackupArchiveManager.JSON_ENTRY_NAME))
                zos.write(BackupSerializer.toJson(emptyList()).toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("id_proofs/../escape.jpg"))
                zos.write(byteArrayOf(1, 2, 3))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("id_proofs/id_safe.jpg"))
                zos.write(byteArrayOf(9, 8, 7))
                zos.closeEntry()
            }

            val restoreDir = File(tempDir, "out")
            val result = FileInputStream(zipFile).use { stream ->
                BackupArchiveManager.unpackZipOrJson(stream, restoreDir)
            }
            assertEquals(1, result.restoredPhotoCount)
            assertTrue(File(restoreDir, "id_safe.jpg").exists())
            assertFalse(File(tempDir, "escape.jpg").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
