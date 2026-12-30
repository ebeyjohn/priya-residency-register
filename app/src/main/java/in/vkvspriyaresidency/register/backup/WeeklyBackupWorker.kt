package `in`.vkvspriyaresidency.register.backup

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import `in`.vkvspriyaresidency.register.R
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.AppDatabase
import `in`.vkvspriyaresidency.register.data.BackupPrefs
import `in`.vkvspriyaresidency.register.util.Formatters
import java.io.File
import java.nio.charset.StandardCharsets

class WeeklyBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = BackupPrefs(applicationContext)
        val db = AppDatabase.getInstance(applicationContext)
        val dao = db.registrationDao()

        return try {
            val entries = dao.getAllOnce()
            val timestamp = Formatters.fileTimestamp()
            val jsonName = "vkv_register_$timestamp.json"
            val csvName = "vkv_register_$timestamp.csv"
            val dbName = "vkv_register_$timestamp.db"

            val jsonBytes = BackupSerializer.toJson(entries).toByteArray(StandardCharsets.UTF_8)
            val csvBytes = BackupSerializer.toCsv(entries).toByteArray(StandardCharsets.UTF_8)

            // Always keep a fresh local safety snapshot in app storage
            val localDir = File(applicationContext.filesDir, "exports").apply { mkdirs() }
            File(localDir, "latest_backup.json").writeBytes(jsonBytes)
            File(localDir, "latest_backup.csv").writeBytes(csvBytes)
            val dbSnapshot = db.copyDatabaseSnapshotTo(File(localDir, "latest_backup.db"))

            val connectedEmail = prefs.load().connectedEmail
            if (connectedEmail.isNullOrBlank()) {
                val msg = "Saved locally (${entries.size} entries). Connect Google Drive for weekly cloud uploads."
                prefs.recordBackupResult(success = true, summary = msg, fileName = "latest_backup.json")
                return Result.success()
            }

            // Upload JSON + CSV + SQLite DB to Google Drive folder
            val drive = GoogleDriveRestClient(applicationContext, prefs)
            val token = drive.getAccessToken()
            val folderId = drive.ensureBackupFolder(token)

            drive.uploadFile(token, folderId, jsonName, "application/json", jsonBytes)
            drive.uploadFile(token, folderId, csvName, "text/csv", csvBytes)
            drive.uploadFile(token, folderId, dbName, "application/x-sqlite3", dbSnapshot.readBytes())

            // Incrementally back up new guest ID proof photos into a subfolder
            val storedPhotos = `in`.vkvspriyaresidency.register.util.IdPhotoStorage.listStoredPhotos(applicationContext)
            var uploadedPhotos = 0
            if (storedPhotos.isNotEmpty()) {
                runCatching {
                    val photosFolderId = drive.ensureSubFolder(
                        token,
                        folderId,
                        `in`.vkvspriyaresidency.register.util.IdPhotoStorage.PHOTOS_DIR_NAME
                    )
                    val existingNames = drive.listFileNamesInFolder(token, photosFolderId)
                    for (photo in storedPhotos) {
                        if (photo.name !in existingNames) {
                            runCatching {
                                drive.uploadFile(token, photosFolderId, photo.name, "image/jpeg", photo.readBytes())
                                uploadedPhotos++
                            }
                        }
                    }
                }
            }

            val photoNote = if (uploadedPhotos > 0) " + $uploadedPhotos new ID photo${if (uploadedPhotos == 1) "" else "s"}" else ""
            val summary = "Backed up ${entries.size} entries$photoNote to Google Drive ($jsonName)"
            prefs.recordBackupResult(success = true, summary = summary, fileName = jsonName)
            notifyUser(
                title = "Weekly Backup Complete",
                body = "${entries.size} entries$photoNote saved to Google Drive."
            )
            Result.success()
        } catch (ex: Exception) {
            val errMsg = ex.message ?: "Backup failed — will retry automatically."
            prefs.recordBackupResult(success = false, summary = errMsg)
            notifyUser(
                title = "Backup Needed Attention",
                body = errMsg.take(120)
            )
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    private fun notifyUser(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                AppConstants.BACKUP_CHANNEL_ID,
                applicationContext.getString(R.string.backup_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = applicationContext.getString(R.string.backup_channel_desc)
            }
            mgr.createNotificationChannel(channel)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = NotificationCompat.Builder(applicationContext, AppConstants.BACKUP_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(2026, notification)
    }
}
