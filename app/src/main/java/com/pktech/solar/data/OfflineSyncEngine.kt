package com.pktech.solar.data

import com.pktech.solar.AuthSession
import com.pktech.solar.SupabaseCloudClient
import org.json.JSONObject
import java.util.UUID

data class SyncResult(
    val uploaded: Int,
    val remaining: Int,
    val lastError: String? = null
)

/**
 * Durable outbox uploader. Local IDs are never sent as UUIDs: each local row
 * receives a stable UUID stored in sync_metadata before it is uploaded.
 *
 * Call from Dispatchers.IO. Queue writes can happen while offline; this worker
 * only uploads pending entries and leaves failed entries queued for retry.
 */
class OfflineSyncEngine(
    private val dao: PkTechDao,
    session: AuthSession
) {
    private val cloud = SupabaseCloudClient(session)

    suspend fun enqueueUpsert(entityType: String, localId: Long, fields: JSONObject): Long {
        require(entityType in TABLES) { "ไม่รองรับประเภทข้อมูลนี้" }
        require(localId > 0) { "รหัสข้อมูลในเครื่องไม่ถูกต้อง" }
        val existing = dao.findSyncMetadata(entityType, localId)
        val cloudId = existing?.cloudId ?: UUID.randomUUID().toString()
        val payload = JSONObject(fields.toString()).put("id", cloudId)
        dao.saveSyncMetadata(
            SyncMetadataEntity(entityType, localId, cloudId, existing?.syncedAt)
        )
        return dao.enqueueSync(
            SyncOutboxEntity(
                entityType = entityType,
                localId = localId,
                operation = "UPSERT",
                payloadJson = payload.toString()
            )
        )
    }

    suspend fun enqueueDelete(entityType: String, localId: Long): Long {
        require(entityType in TABLES) { "ไม่รองรับประเภทข้อมูลนี้" }
        val mapping = dao.findSyncMetadata(entityType, localId)
            ?: return 0L // A never-synced local row has no cloud record to delete.
        return dao.enqueueSync(
            SyncOutboxEntity(
                entityType = entityType,
                localId = localId,
                operation = "DELETE",
                payloadJson = JSONObject().put("id", mapping.cloudId).toString()
            )
        )
    }

    suspend fun pushPending(limit: Int = 100): SyncResult {
        require(limit in 1..500)
        var uploaded = 0
        var lastError: String? = null
        val items = dao.pendingSyncItems(limit)
        for (item in items) {
            try {
                val table = TABLES[item.entityType]
                    ?: throw IllegalArgumentException("ไม่รู้จักประเภทข้อมูล: ${item.entityType}")
                val cloudId = JSONObject(item.payloadJson).optString("id")
                when (item.operation) {
                    "UPSERT" -> cloud.upsert(table, JSONObject(item.payloadJson))
                    "DELETE" -> {
                        if (cloudId.isNotBlank()) cloud.deleteById(table, cloudId)
                    }
                    else -> throw IllegalArgumentException("ไม่รู้จักคำสั่งซิงก์: ${item.operation}")
                }
                if (item.operation == "DELETE") {
                    dao.removeSyncItem(item.id)
                } else {
                    dao.findSyncMetadata(item.entityType, item.localId)?.let { mapping ->
                        dao.saveSyncMetadata(mapping.copy(cloudId = cloudId, syncedAt = System.currentTimeMillis()))
                    }
                    dao.removeSyncItem(item.id)
                }
                uploaded++
            } catch (error: Exception) {
                lastError = error.message ?: "ซิงก์ข้อมูลไม่สำเร็จ"
                dao.updateSyncItem(
                    id = item.id,
                    status = "PENDING",
                    error = lastError,
                    attemptIncrement = 1
                )
                break // Preserve order and avoid hammering a failing connection.
            }
        }
        return SyncResult(
            uploaded = uploaded,
            remaining = dao.pendingSyncItems(500).size,
            lastError = lastError
        )
    }

    companion object {
        private val TABLES = mapOf(
            "customers" to "customers",
            "technicians" to "technicians",
            "jobs" to "jobs",
            "finance_entries" to "finance_entries",
            "work_logs" to "work_logs"
        )
    }
}
