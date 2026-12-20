package com.pktech.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkOrderDao {
    @Query("SELECT * FROM work_orders ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(order: WorkOrderEntity)

    @Query("SELECT * FROM work_orders WHERE isSynced = 0 ORDER BY updatedAt ASC")
    suspend fun getPendingSync(): List<WorkOrderEntity>

    @Query("UPDATE work_orders SET isSynced = 1 WHERE id = :orderId")
    suspend fun markSynced(orderId: String)

    @Query("DELETE FROM work_orders WHERE id = :orderId")
    suspend fun deleteById(orderId: String)
}
