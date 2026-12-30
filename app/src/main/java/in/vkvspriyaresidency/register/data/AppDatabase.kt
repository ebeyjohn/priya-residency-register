package `in`.vkvspriyaresidency.register.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

@Database(
    entities = [RoomRegistration::class],
    version = 2,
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
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE registrations ADD COLUMN idProofPhotoPath TEXT NOT NULL DEFAULT ''"
                )
            }
        }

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
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
