package com.pktech.solar.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Offline-first business records. Money is stored as integer satang to avoid
 * floating-point rounding errors. Timestamps/dates are Unix milliseconds.
 */
@Entity(tableName = "customers", indices = [Index("phone"), Index("name")])
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "technicians", indices = [Index("phone"), Index(value = ["technicianCode"], unique = true)])
data class TechnicianEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val technicianCode: String = "",
    val phone: String = "",
    val lineId: String = "",
    val role: String = "TECHNICIAN",
    val dailyWageSatang: Long = 0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "jobs", indices = [Index("customerId"), Index("status"), Index("scheduledAt")])
data class JobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobCode: String = "",
    val customerId: Long? = null,
    val customerName: String,
    val customerPhone: String = "",
    val siteAddress: String = "",
    val jobType: String = "SOLAR",
    val description: String = "",
    val assignedTechnicianId: Long? = null,
    val quotedAmountSatang: Long = 0,
    val status: String = "PENDING",
    val scheduledAt: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "finance_entries", indices = [Index("entryDate"), Index("kind"), Index("jobId")])
data class FinanceEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** INCOME or EXPENSE */
    val kind: String,
    val category: String = "GENERAL",
    val description: String,
    val amountSatang: Long,
    val jobId: Long? = null,
    val entryDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "work_logs", indices = [Index("technicianId"), Index("jobId"), Index("workDate")])
data class WorkLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val technicianId: Long,
    val jobId: Long? = null,
    val workDate: Long,
    val normalDays: Double = 1.0,
    val holidayDays: Double = 0.0,
    val wagePerDaySatang: Long,
    val additionalPaySatang: Long = 0,
    val paid: Boolean = false,
    val isPresent: Boolean = true,
    val clockIn: String = "",
    val clockOut: String = "",
    val advanceSatang: Long = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)


@Entity(
    tableName = "sync_metadata",
    primaryKeys = ["entityType", "localId"],
    indices = [Index(value = ["entityType", "cloudId"], unique = true)]
)
data class SyncMetadataEntity(
    val entityType: String,
    val localId: Long,
    val cloudId: String? = null,
    val syncedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_outbox", indices = [Index("createdAt"), Index("status")])
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val localId: Long,
    val operation: String,
    val payloadJson: String,
    val status: String = "PENDING",
    val attempts: Int = 0,
    val lastError: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface PkTechDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSyncMetadata(item: SyncMetadataEntity)

    @Query("SELECT * FROM sync_metadata WHERE entityType = :entityType AND localId = :localId LIMIT 1")
    suspend fun findSyncMetadata(entityType: String, localId: Long): SyncMetadataEntity?

    @Query("SELECT * FROM sync_metadata WHERE entityType = :entityType AND cloudId = :cloudId LIMIT 1")
    suspend fun findSyncMetadataByCloudId(entityType: String, cloudId: String): SyncMetadataEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM sync_outbox WHERE entityType = :entityType AND localId = :localId AND status = 'PENDING')")
    suspend fun hasPendingSync(entityType: String, localId: Long): Boolean

    @Query("SELECT * FROM sync_outbox WHERE status = 'PENDING' ORDER BY createdAt ASC LIMIT :limit")
    suspend fun pendingSyncItems(limit: Int = 100): List<SyncOutboxEntity>

    @Insert
    suspend fun enqueueSync(item: SyncOutboxEntity): Long

    @Query("UPDATE sync_outbox SET status = :status, attempts = attempts + :attemptIncrement, lastError = :error, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncItem(id: Long, status: String, error: String = "", attemptIncrement: Int = 0, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun removeSyncItem(id: Long)

    @Query("DELETE FROM sync_outbox WHERE entityType = :entityType AND localId = :localId")
    suspend fun removeSyncItemsForEntity(entityType: String, localId: Long)

    @Query("DELETE FROM sync_metadata WHERE entityType = :entityType AND localId = :localId")
    suspend fun deleteSyncMetadata(entityType: String, localId: Long)

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status = 'PENDING'")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status = 'PENDING'")
    suspend fun countPendingSyncItems(): Int

    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCustomer(item: CustomerEntity): Long

    @Delete
    suspend fun deleteCustomer(item: CustomerEntity)

    @Query("SELECT * FROM technicians WHERE isActive = 1 ORDER BY name COLLATE NOCASE")
    fun observeTechnicians(): Flow<List<TechnicianEntity>>

    @Query("SELECT * FROM technicians WHERE technicianCode = :code LIMIT 1")
    suspend fun findTechnicianByCode(code: String): TechnicianEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTechnician(item: TechnicianEntity): Long

    @Update
    suspend fun updateTechnician(item: TechnicianEntity)

    @Query("UPDATE technicians SET isActive = 0 WHERE id = :id")
    suspend fun deactivateTechnician(id: Long)

    @Query("SELECT * FROM jobs ORDER BY createdAt DESC")
    fun observeJobs(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id LIMIT 1")
    fun observeJob(id: Long): Flow<JobEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveJob(item: JobEntity): Long

    @Update
    suspend fun updateJob(item: JobEntity)

    @Delete
    suspend fun deleteJob(item: JobEntity)

    @Query("UPDATE jobs SET status = :status, updatedAt = :updatedAt, completedAt = :completedAt WHERE id = :id")
    suspend fun updateJobStatus(id: Long, status: String, updatedAt: Long = System.currentTimeMillis(), completedAt: Long? = null)

    @Query("SELECT * FROM finance_entries ORDER BY entryDate DESC, id DESC")
    fun observeFinanceEntries(): Flow<List<FinanceEntryEntity>>

    @Insert
    suspend fun addFinanceEntry(item: FinanceEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinanceEntry(item: FinanceEntryEntity): Long

    @Delete
    suspend fun deleteFinanceEntry(item: FinanceEntryEntity)

    @Update
    suspend fun updateFinanceEntry(item: FinanceEntryEntity)

    @Query("SELECT COALESCE(SUM(CASE WHEN kind = 'INCOME' THEN amountSatang ELSE -amountSatang END), 0) FROM finance_entries")
    fun observeNetBalanceSatang(): Flow<Long>

    @Query("SELECT * FROM work_logs ORDER BY workDate DESC, id DESC")
    fun observeWorkLogs(): Flow<List<WorkLogEntity>>

    @Insert
    suspend fun addWorkLog(item: WorkLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkLog(item: WorkLogEntity): Long

    @Update
    suspend fun updateWorkLog(item: WorkLogEntity)

    @Delete
    suspend fun deleteWorkLog(item: WorkLogEntity)

    @Query("UPDATE work_logs SET paid = :paid WHERE id = :id")
    suspend fun setWorkLogPaid(id: Long, paid: Boolean)

    @Query("SELECT COALESCE(SUM(MAX(0, CAST(normalDays * wagePerDaySatang AS INTEGER) + CAST(holidayDays * wagePerDaySatang * 1.5 AS INTEGER) + additionalPaySatang - advanceSatang)), 0) FROM work_logs WHERE technicianId = :technicianId AND paid = 0")
    fun observeUnpaidWagesSatang(technicianId: Long): Flow<Long>

    // Clear all tenant-owned records and pending sync operations before another account uses this device.
    @Query("DELETE FROM sync_outbox") suspend fun clearSyncOutbox()
    @Query("DELETE FROM sync_metadata") suspend fun clearSyncMetadata()
    @Query("DELETE FROM work_logs") suspend fun clearWorkLogs()
    @Query("DELETE FROM finance_entries") suspend fun clearFinanceEntries()
    @Query("DELETE FROM jobs") suspend fun clearJobs()
    @Query("DELETE FROM technicians") suspend fun clearTechnicians()
    @Query("DELETE FROM customers") suspend fun clearCustomers()
}

@Database(
    entities = [
        CustomerEntity::class,
        TechnicianEntity::class,
        JobEntity::class,
        FinanceEntryEntity::class,
        WorkLogEntity::class,
        SyncMetadataEntity::class,
        SyncOutboxEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PkTechDatabase : RoomDatabase() {
    abstract fun dao(): PkTechDao

    companion object {
        @Volatile private var INSTANCE: PkTechDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sync_metadata (
                        entityType TEXT NOT NULL,
                        localId INTEGER NOT NULL,
                        cloudId TEXT,
                        syncedAt INTEGER,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(entityType, localId)
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sync_metadata_entityType_cloudId ON sync_metadata(entityType, cloudId)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sync_outbox (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        entityType TEXT NOT NULL,
                        localId INTEGER NOT NULL,
                        operation TEXT NOT NULL,
                        payloadJson TEXT NOT NULL,
                        status TEXT NOT NULL,
                        attempts INTEGER NOT NULL,
                        lastError TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_outbox_createdAt ON sync_outbox(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_outbox_status ON sync_outbox(status)")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE technicians ADD COLUMN technicianCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE technicians SET technicianCode = 'PK-' || printf('%04d', id) WHERE technicianCode = ''")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_technicians_technicianCode ON technicians(technicianCode)")
                db.execSQL("ALTER TABLE work_logs ADD COLUMN isPresent INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE work_logs ADD COLUMN clockIn TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE work_logs ADD COLUMN clockOut TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE work_logs ADD COLUMN advanceSatang INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): PkTechDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PkTechDatabase::class.java,
                    "pktech-business.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
    }
}
