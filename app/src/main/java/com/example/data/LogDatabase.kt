package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "mission_log")
data class LogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userPrompt: String,
    val assistantReply: String,
    val personaId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val isNote: Boolean = false,
    val actionLabel: String? = null
)

@Dao
interface LogDao {
    @Query("SELECT * FROM mission_log ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<LogEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LogEntry): Long

    @Query("UPDATE mission_log SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Delete
    suspend fun delete(entry: LogEntry)

    @Query("DELETE FROM mission_log WHERE isPinned = 0 AND isNote = 0")
    suspend fun clearUnpinnedConversations()
}

@Database(entities = [LogEntry::class], version = 1, exportSchema = false)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun logDao(): LogDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_mission_log.db"
                ).build().also { INSTANCE = it }
            }
    }
}
