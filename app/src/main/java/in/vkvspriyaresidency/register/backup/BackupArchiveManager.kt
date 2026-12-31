package `in`.vkvspriyaresidency.register.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.AppDatabase
import `in`.vkvspriyaresidency.register.data.RoomRegistration
import `in`.vkvspriyaresidency.register.util.IdPhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupArchiveSummary(
    val file: File,
    val entryCount: Int,
    val photoCount: Int,
    val sizeBytes: Long
)

data class RestoreBundleResult(
    val entries: List<RoomRegistration>,
    val restoredPhotoCount: Int,
    val wasZipArchive: Boolean
)

/**
 * Packs and unpacks complete single-file `.zip` backups containing:
 * - `register_data.json` (all registration entries, schema v2)
 * - `register_table.csv` (Excel / Google Sheets summary)
 * - `priya_residency_register.db` (raw SQLite snapshot, safely checkpointed)
 * - `id_proofs/<name>.jpg` (every attached guest ID proof photo)
 *
 * Works with zero cloud SDK setup and zero OAuth keys.
 */
object BackupArchiveManager {
    const val JSON_ENTRY_NAME = "register_data.json"
    const val CSV_ENTRY_NAME = "register_table.csv"
    const val DB_ENTRY_NAME = AppConstants.DB_NAME
    private const val PHOTOS_PREFIX = "${IdPhotoStorage.PHOTOS_DIR_NAME}/"

    suspend fun createFullBackupZip(
        context: Context,
        db: AppDatabase,
        destinationZip: File
    ): BackupArchiveSummary = withContext(Dispatchers.IO) {
        val entries = db.registrationDao().getAllOnce()
        val jsonBytes = BackupSerializer.toJson(entries).toByteArray(StandardCharsets.UTF_8)
        val csvBytes = BackupSerializer.toCsv(entries).toByteArray(StandardCharsets.UTF_8)

        val tempDbFile = File(destinationZip.parentFile ?: context.cacheDir, "tmp_${AppConstants.DB_NAME}")
        val photos = IdPhotoStorage.listStoredPhotos(context)

        try {
            val dbSnapshot = db.copyDatabaseSnapshotTo(tempDbFile)
            val photoCount = packZip(
                destinationZip = destinationZip,
                jsonBytes = jsonBytes,
                csvBytes = csvBytes,
                dbFile = dbSnapshot,
                photoFiles = photos
            )
            BackupArchiveSummary(
                file = destinationZip,
                entryCount = entries.size,
                photoCount = photoCount,
                sizeBytes = destinationZip.length()
            )
        } finally {
            tempDbFile.delete()
        }
    }

    private const val IO_BUFFER_SIZE = 65536

    /**
     * Pure JVM zip packing helper (also exercised directly by unit tests).
     * Already-compressed ID proof photos use [ZipEntry.STORED] (zero wasted CPU),
     * while JSON/CSV/SQLite use [Deflater.BEST_SPEED] with 64 KB buffered I/O.
     */
    internal fun packZip(
        destinationZip: File,
        jsonBytes: ByteArray,
        csvBytes: ByteArray,
        dbFile: File?,
        photoFiles: List<File>
    ): Int {
        destinationZip.parentFile?.mkdirs()
        var photoCount = 0
        val buffer = ByteArray(IO_BUFFER_SIZE)
        val crc = CRC32()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(destinationZip), IO_BUFFER_SIZE)).use { zos ->
            zos.setLevel(Deflater.BEST_SPEED)
            writeZipBytes(zos, JSON_ENTRY_NAME, jsonBytes)
            writeZipBytes(zos, CSV_ENTRY_NAME, csvBytes)
            if (dbFile != null && dbFile.exists()) {
                writeZipFileDeflated(zos, DB_ENTRY_NAME, dbFile, buffer)
            }
            val seenNames = HashSet<String>(photoFiles.size)
            for (photo in photoFiles) {
                val safeName = sanitizePhotoFileName(photo.name) ?: continue
                if (photo.exists() && photo.isFile && seenNames.add(safeName)) {
                    writeZipFileStored(zos, "$PHOTOS_PREFIX$safeName", photo, buffer, crc)
                    photoCount++
                }
            }
        }
        return photoCount
    }

    /**
     * Restores from either a full `.zip` backup (entries + ID proof photos) or a legacy `.json` file.
     */
    suspend fun restoreFromStream(
        context: Context,
        rawStream: InputStream
    ): RestoreBundleResult = withContext(Dispatchers.IO) {
        val photosDir = IdPhotoStorage.photosDir(context)
        unpackZipOrJson(rawStream, photosDir)
    }

    /**
     * Pure JVM zip/json restore helper (also exercised directly by unit tests).
     * Rejects zip-slip path traversal entries.
     */
    internal fun unpackZipOrJson(
        rawStream: InputStream,
        photosOutputDir: File
    ): RestoreBundleResult {
        val buffered = BufferedInputStream(rawStream)
        buffered.mark(4)
        val header = ByteArray(4)
        val read = buffered.read(header)
        buffered.reset()

        val isZip = read >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
        if (!isZip) {
            val json = buffered.readBytes().toString(StandardCharsets.UTF_8)
            return RestoreBundleResult(
                entries = BackupSerializer.fromJson(json),
                restoredPhotoCount = 0,
                wasZipArchive = false
            )
        }

        var jsonText: String? = null
        var photoCount = 0
        photosOutputDir.mkdirs()

        ZipInputStream(buffered).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/')
                if (!entry.isDirectory) {
                    when {
                        name == JSON_ENTRY_NAME || name.endsWith("/$JSON_ENTRY_NAME") -> {
                            jsonText = readCurrentEntryBytes(zis).toString(StandardCharsets.UTF_8)
                        }
                        name.startsWith(PHOTOS_PREFIX) -> {
                            val relative = name.removePrefix(PHOTOS_PREFIX)
                            val safeName = sanitizePhotoFileName(relative)
                            if (safeName != null) {
                                val target = File(photosOutputDir, safeName)
                                FileOutputStream(target).use { out ->
                                    zis.copyTo(out)
                                }
                                photoCount++
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val resolvedJson = jsonText
            ?: throw IllegalStateException("This ZIP file does not contain $JSON_ENTRY_NAME")
        val entries = BackupSerializer.fromJson(resolvedJson)
        return RestoreBundleResult(
            entries = entries,
            restoredPhotoCount = photoCount,
            wasZipArchive = true
        )
    }

    /**
     * Writes a backup `.zip` file into a user-chosen SAF folder (works with OneDrive, Dropbox,
     * Nextcloud, Google Drive, pCloud, SD card, or phone storage).
     */
    suspend fun saveZipToDocumentTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        sourceFile: File
    ): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/zip",
            fileName
        ) ?: throw IllegalStateException("Could not create backup file in selected folder")

        resolver.openOutputStream(createdUri)?.use { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Could not write to selected backup folder")

        createdUri
    }

    fun getFriendlyFolderLabel(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val tail = docId.substringAfter(':').trim('/')
            if (tail.isNotEmpty()) tail else docId.substringBefore(':').ifBlank { "Selected Folder" }
        } catch (_: Exception) {
            treeUri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Selected Folder" }
                ?: "Selected Folder"
        }
    }

    private fun writeZipBytes(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun writeZipFileDeflated(
        zos: ZipOutputStream,
        name: String,
        file: File,
        buffer: ByteArray
    ) {
        val entry = ZipEntry(name).apply { method = ZipEntry.DEFLATED }
        zos.putNextEntry(entry)
        FileInputStream(file).use { input ->
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) zos.write(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        zos.closeEntry()
    }

    private fun writeZipFileStored(
        zos: ZipOutputStream,
        name: String,
        file: File,
        buffer: ByteArray,
        crc: CRC32
    ) {
        crc.reset()
        var totalSize = 0L
        FileInputStream(file).use { input ->
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) {
                    crc.update(buffer, 0, read)
                    totalSize += read
                }
                read = input.read(buffer)
            }
        }
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = totalSize
            compressedSize = totalSize
            this.crc = crc.value
        }
        zos.putNextEntry(entry)
        FileInputStream(file).use { input ->
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) zos.write(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        zos.closeEntry()
    }

    private fun readCurrentEntryBytes(zis: ZipInputStream): ByteArray {
        val baos = ByteArrayOutputStream()
        zis.copyTo(baos)
        return baos.toByteArray()
    }

    internal fun sanitizePhotoFileName(name: String): String? {
        val clean = name.trim()
        if (clean.isEmpty() || clean.contains('/') || clean.contains('\\') || clean.contains("..")) {
            return null
        }
        return if (clean.endsWith(".jpg", ignoreCase = true) ||
            clean.endsWith(".jpeg", ignoreCase = true) ||
            clean.endsWith(".png", ignoreCase = true)
        ) clean else null
    }
}
