package com.pktech.app.data

data class WorkOrder(
    val id: String,
    val customerName: String,
    val phone: String = "",
    val siteAddress: String,
    val workDescription: String,
    val assignedTeam: String = "",
    val status: WorkOrderStatus = WorkOrderStatus.NEW,
    val updatedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)

enum class WorkOrderStatus {
    NEW,
    ASSIGNED,
    IN_PROGRESS,
    WAITING_FOR_PARTS,
    COMPLETED,
    CANCELLED
}
