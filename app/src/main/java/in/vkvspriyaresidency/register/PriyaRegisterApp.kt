package `in`.vkvspriyaresidency.register

import android.app.Application
import `in`.vkvspriyaresidency.register.backup.BackupScheduler
import `in`.vkvspriyaresidency.register.data.AppDatabase
import `in`.vkvspriyaresidency.register.data.BackupPrefs

class PriyaRegisterApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var backupPrefs: BackupPrefs
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        backupPrefs = BackupPrefs(this)
        val state = backupPrefs.load()
        BackupScheduler.scheduleWeekly(
            context = this,
            enabled = state.weeklyEnabled,
            wifiOnly = state.wifiOnly
        )
    }
}
