package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_submissions")
data class CachedSubmissionEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val trackingCode: String,
    val serviceCode: String,
    val serviceName: String,
    val status: String,
    val applicantName: String,
    val nik: String,
    val lingkungan: String,
    val rw: String,
    val rt: String,
    val purpose: String,
    val letterNumber: String,
    val adminNote: String,
    val printCount: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "cached_citizens")
data class CachedCitizenEntity(
    @PrimaryKey val id: String,
    val nik: String,
    val fullName: String,
    val gender: String,
    val lingkungan: String,
    val rw: String,
    val rt: String,
    val phone: String,
    val updatedAtMillis: Long,
)

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val submissionId: String,
    val title: String,
    val message: String,
    val status: String,
    val createdAtMillis: Long,
    val readFlag: Boolean = false,
)

@Dao
interface LocalCacheDao {
    @Query("SELECT * FROM cached_submissions WHERE ownerUid = :uid ORDER BY createdAtMillis DESC")
    fun observeUserSubmissions(uid: String): Flow<List<CachedSubmissionEntity>>

    @Query("SELECT * FROM cached_submissions ORDER BY createdAtMillis DESC")
    fun observeAllSubmissions(): Flow<List<CachedSubmissionEntity>>

    @Query("SELECT COUNT(*) FROM cached_submissions")
    fun observeSubmissionCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubmissions(items: List<CachedSubmissionEntity>)

    @Query("DELETE FROM cached_submissions")
    suspend fun clearSubmissions()

    @Transaction
    suspend fun replaceSubmissions(items: List<CachedSubmissionEntity>) {
        clearSubmissions()
        if (items.isNotEmpty()) upsertSubmissions(items)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCitizens(items: List<CachedCitizenEntity>)

    @Query("DELETE FROM cached_citizens")
    suspend fun clearCitizens()

    @Transaction
    suspend fun replaceCitizens(items: List<CachedCitizenEntity>) {
        clearCitizens()
        if (items.isNotEmpty()) upsertCitizens(items)
    }

    @Query("SELECT * FROM notification_logs WHERE userId = :uid ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeNotifications(uid: String): Flow<List<NotificationLogEntity>>

    @Query("SELECT COUNT(*) FROM notification_logs WHERE userId = :uid AND readFlag = 0")
    fun observeUnreadCount(uid: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(log: NotificationLogEntity)

    @Query("UPDATE notification_logs SET readFlag = 1 WHERE userId = :uid")
    suspend fun markAllNotificationsRead(uid: String)

    @Query("DELETE FROM notification_logs")
    suspend fun clearNotifications()
}

@Database(
    entities = [
        CachedSubmissionEntity::class,
        CachedCitizenEntity::class,
        NotificationLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LanteraLocalDatabase : RoomDatabase() {
    abstract fun dao(): LocalCacheDao

    companion object {
        @Volatile
        private var INSTANCE: LanteraLocalDatabase? = null

        fun getInstance(context: Context): LanteraLocalDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LanteraLocalDatabase::class.java,
                    "lantera_mekarsari_sql.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
