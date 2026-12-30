package `in`.vkvspriyaresidency.register.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface RegistrationDao {
    @Query("SELECT * FROM registrations ORDER BY checkInEpochDay DESC, updatedAtMillis DESC")
    fun observeAll(): Flow<List<RoomRegistration>>

    @Query("SELECT * FROM registrations ORDER BY checkInEpochDay DESC, updatedAtMillis DESC")
    suspend fun getAllOnce(): List<RoomRegistration>

    @Query("SELECT * FROM registrations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RoomRegistration?

    @Query("SELECT COUNT(*) FROM registrations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RoomRegistration): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<RoomRegistration>)

    @Update
    suspend fun update(entry: RoomRegistration)

    @Delete
    suspend fun delete(entry: RoomRegistration)

    @Query("DELETE FROM registrations")
    suspend fun deleteAll()

    @RawQuery
    suspend fun checkpoint(supportSQLiteQuery: SupportSQLiteQuery): Int

    @Transaction
    suspend fun replaceAll(entries: List<RoomRegistration>) {
        deleteAll()
        if (entries.isNotEmpty()) {
            insertAll(entries)
        }
    }
}
