package `in`.vkvspriyaresidency.register.backup

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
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

class WeeklyBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = BackupPrefs(applicationContext)
        val db = AppDatabase.getInstance(applicationContext)

        return try {
            val timestamp = Formatters.fileTimestamp()
            val zipName = "vkv_backup_$timestamp.zip"
            val localDir = File(applicationContext.filesDir, "exports").apply { mkdirs() }
            val localZip = File(localDir, "latest_backup.zip")

            val archive = BackupArchiveManager.createFullBackupZip(
                context = applicationContext,
                db = db,
                destinationZip = localZip
            )

            val photoText = if (archive.photoCount == 1) "1 ID photo" else "${archive.photoCount} ID photos"
            val entryText = if (archive.entryCount == 1) "1 entry" else "${archive.entryCount} entries"

            val state = prefs.load()
            val folderUriString = state.backupFolderUri
            if (folderUriString.isNullOrBlank()) {
                val msg = "Saved locally ($entryText + $photoText). Pick a cloud folder or tap Share Backup (.zip)."
                prefs.recordBackupResult(success = true, summary = msg, fileName = "latest_backup.zip")
                return Result.success()
            }

            val folderUri = Uri.parse(folderUriString)
            val folderLabel = state.backupFolderLabel ?: "Backup Folder"

            BackupArchiveManager.saveZipToDocumentTree(
                context = applicationContext,
                treeUri = folderUri,
                fileName = zipName,
                sourceFile = archive.file
            )

            val summary = "Saved $entryText + $photoText to \"$folderLabel\" ($zipName)"
            prefs.recordBackupResult(success = true, summary = summary, fileName = zipName)
            notifyUser(
                title = "Weekly Backup Complete",
                body = "$entryText + $photoText saved to $folderLabel."
            )
            Result.success()
        } catch (ex: Exception) {
            val errMsg = ex.message ?: "Backup failed — please re-select your backup folder."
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
