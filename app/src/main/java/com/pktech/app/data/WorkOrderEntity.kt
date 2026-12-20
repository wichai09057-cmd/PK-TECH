package com.pktech.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "work_orders")
data class WorkOrderEntity(
    @PrimaryKey val id: String,
    val customerName: String,
    val phone: String,
    val siteAddress: String,
    val workDescription: String,
    val assignedTeam: String,
    val status: String = "NEW",
    val updatedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)
