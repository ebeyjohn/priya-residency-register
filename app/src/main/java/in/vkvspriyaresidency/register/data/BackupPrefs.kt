package `in`.vkvspriyaresidency.register.data

import android.content.Context
import android.content.SharedPreferences

data class BackupStatusState(
    val weeklyEnabled: Boolean = true,
    val wifiOnly: Boolean = false,
    val lastBackupMillis: Long = 0L,
    val lastBackupSummary: String = "No backup completed yet",
    val lastBackupSuccess: Boolean = false,
    val connectedEmail: String? = null,
    val driveFolderId: String? = null,
    val lastBackupFileName: String? = null
)

class BackupPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): BackupStatusState = BackupStatusState(
        weeklyEnabled = prefs.getBoolean(KEY_WEEKLY_ENABLED, true),
        wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
        lastBackupMillis = prefs.getLong(KEY_LAST_BACKUP_MILLIS, 0L),
        lastBackupSummary = prefs.getString(KEY_LAST_SUMMARY, "No backup completed yet")
            ?: "No backup completed yet",
        lastBackupSuccess = prefs.getBoolean(KEY_LAST_SUCCESS, false),
        connectedEmail = prefs.getString(KEY_CONNECTED_EMAIL, null),
        driveFolderId = prefs.getString(KEY_DRIVE_FOLDER_ID, null),
        lastBackupFileName = prefs.getString(KEY_LAST_FILE_NAME, null)
    )

    fun setWeeklyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEEKLY_ENABLED, enabled).apply()
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, wifiOnly).apply()
    }

    fun setConnectedEmail(email: String?) {
        prefs.edit().putString(KEY_CONNECTED_EMAIL, email).apply()
    }

    fun setDriveFolderId(folderId: String?) {
        prefs.edit().putString(KEY_DRIVE_FOLDER_ID, folderId).apply()
    }

    fun recordBackupResult(success: Boolean, summary: String, fileName: String? = null) {
        val editor = prefs.edit()
            .putBoolean(KEY_LAST_SUCCESS, success)
            .putString(KEY_LAST_SUMMARY, summary)
        if (success) {
            editor.putLong(KEY_LAST_BACKUP_MILLIS, System.currentTimeMillis())
        }
        if (fileName != null) {
            editor.putString(KEY_LAST_FILE_NAME, fileName)
        }
        editor.apply()
    }

    companion object {
        const val PREFS_NAME = "backup_prefs"
        private const val KEY_WEEKLY_ENABLED = "weekly_enabled"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
        private const val KEY_LAST_SUMMARY = "last_summary"
        private const val KEY_LAST_SUCCESS = "last_success"
        private const val KEY_CONNECTED_EMAIL = "connected_email"
        private const val KEY_DRIVE_FOLDER_ID = "drive_folder_id"
        private const val KEY_LAST_FILE_NAME = "last_file_name"
    }
}
