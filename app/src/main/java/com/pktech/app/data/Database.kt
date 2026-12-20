package com.pktech.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "jobs")
data class JobEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val customer: String, val site: String, val systemSize: String, val status: String = "รอดำเนินการ", val note: String = "", val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "transactions")
data class TransactionEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val amount: Double, val type: String, val category: String, val createdAt: Long = System.currentTimeMillis())

@Dao
interface PkDao {
    @Query("SELECT * FROM jobs ORDER BY createdAt DESC") fun jobs(): Flow<List<JobEntity>>
    @Insert suspend fun addJob(job: JobEntity)
    @Query("DELETE FROM jobs WHERE id = :id") suspend fun deleteJob(id: Long)
    @Query("SELECT * FROM transactions ORDER BY createdAt DESC") fun transactions(): Flow<List<TransactionEntity>>
    @Insert suspend fun addTransaction(item: TransactionEntity)
    @Query("SELECT COALESCE(SUM(CASE WHEN type='รายรับ' THEN amount ELSE -amount END),0) FROM transactions") fun balance(): Flow<Double>
}
@Database(entities = [JobEntity::class, TransactionEntity::class], version = 1, exportSchema = false)
abstract class PkDatabase : RoomDatabase() {
    abstract fun dao(): PkDao
    companion object {
        @Volatile private var INSTANCE: PkDatabase? = null
        fun get(context: Context): PkDatabase = INSTANCE ?: synchronized(this) { INSTANCE ?: Room.databaseBuilder(context.applicationContext, PkDatabase::class.java, "pktech.db").build().also { INSTANCE = it } }
    }
}
