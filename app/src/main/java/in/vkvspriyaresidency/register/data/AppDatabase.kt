package `in`.vkvspriyaresidency.register.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import java.io.File

@Database(
    entities = [RoomRegistration::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun registrationDao(): RegistrationDao

    suspend fun copyDatabaseSnapshotTo(destination: File): File {
        registrationDao().checkpoint(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)"))
        val dbFile = contextRef?.getDatabasePath(AppConstants.DB_NAME)
            ?: throw IllegalStateException("Database path unavailable")
        destination.parentFile?.mkdirs()
        dbFile.copyTo(destination, overwrite = true)
        return destination
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        @Volatile
        private var contextRef: Context? = null

        fun getInstance(context: Context): AppDatabase {
            val appCtx = context.applicationContext
            contextRef = appCtx
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    appCtx,
                    AppDatabase::class.java,
                    AppConstants.DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
