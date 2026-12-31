package `in`.vkvspriyaresidency.register.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Private on-device storage helper for guest ID proof photos.
 *
 * Photos are stored inside `filesDir/id_proofs/` using relative filenames so the
 * Room database remains portable across restores and backups. Every imported
 * image is rotated according to EXIF orientation, downscaled to at most 1600px on
 * its longest side, and re-encoded as JPEG (stripping extra EXIF metadata such as GPS).
 */
object IdPhotoStorage {
    const val PHOTOS_DIR_NAME = "id_proofs"
    private const val CAPTURE_CACHE_DIR = "id_captures"
    private const val MAX_FULL_EDGE_PX = 1600
    private const val JPEG_QUALITY = 82

    fun photosDir(context: Context): File =
        File(context.applicationContext.filesDir, PHOTOS_DIR_NAME).apply { mkdirs() }

    private fun captureCacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, CAPTURE_CACHE_DIR).apply { mkdirs() }

    fun createTempCaptureFile(context: Context): File =
        File(captureCacheDir(context), "capture_${UUID.randomUUID()}.jpg")

    fun getCaptureUri(context: Context, tempFile: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )

    /** Safely resolves a stored relative photo filename, rejecting any path traversal. */
    fun resolveFile(context: Context, fileName: String): File? {
        val clean = fileName.trim()
        if (clean.isEmpty() || clean.contains('/') || clean.contains('\\') || clean.contains("..")) {
            return null
        }
        val file = File(photosDir(context), clean)
        return if (file.exists() && file.isFile) file else null
    }

    /**
     * Copies, rotates, resizes, and JPEG-compresses an image from a camera or gallery [Uri]
     * into private app storage. Returns the stored relative filename.
     */
    suspend fun importFromUri(context: Context, sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val resolver = appCtx.contentResolver

        // Copy to a short-lived cache file so both ExifInterface and BitmapFactory can read cleanly.
        val staging = File(captureCacheDir(appCtx), "staging_${UUID.randomUUID()}.tmp")
        try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(staging).use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Unable to read selected photo")

            val orientation = readExifOrientation(staging)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(staging.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IllegalStateException("Selected file is not a valid image")
            }

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_FULL_EDGE_PX)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(staging.absolutePath, decodeOpts)
                ?: throw IllegalStateException("Could not decode selected photo")

            val rotated = applyExifRotation(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()

            val scaled = scaleDownIfNeeded(rotated, MAX_FULL_EDGE_PX)
            if (scaled !== rotated) rotated.recycle()

            val fileName = "id_${UUID.randomUUID().toString().replace("-", "").take(16)}.jpg"
            val destFile = File(photosDir(appCtx), fileName)
            try {
                FileOutputStream(destFile).use { out ->
                    if (!scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                        throw IllegalStateException("Failed to save ID photo")
                    }
                }
            } finally {
                scaled.recycle()
            }
            fileName
        } finally {
            staging.delete()
        }
    }

    suspend fun decodeBitmap(
        context: Context,
        fileName: String,
        maxEdgePx: Int,
        useRgb565: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = resolveFile(context, fileName) ?: return@withContext null
        decodeBitmapFromFile(file, maxEdgePx, useRgb565)
    }

    fun decodeBitmapFromFile(
        file: File,
        maxEdgePx: Int,
        useRgb565: Boolean = false
    ): Bitmap? {
        if (!file.exists() || !file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            if (useRgb565) inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun deletePhoto(context: Context, fileName: String) {
        resolveFile(context, fileName)?.delete()
    }

    fun clearAllPhotos(context: Context) {
        photosDir(context).listFiles()?.forEach { file ->
            if (file.isFile) file.delete()
        }
    }

    fun listStoredPhotos(context: Context): List<File> =
        photosDir(context).listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".jpg", ignoreCase = true) || it.name.endsWith(".jpeg", ignoreCase = true)) }
            ?.sortedBy { it.name }
            .orEmpty()

    private fun readExifOrientation(file: File): Int = try {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMaxEdge: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        if (longest > reqMaxEdge) {
            val halfLongest = longest / 2
            while ((halfLongest / inSampleSize) >= reqMaxEdge) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
