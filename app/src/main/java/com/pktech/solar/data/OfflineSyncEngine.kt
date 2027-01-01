package com.pktech.solar.data

import com.pktech.solar.AuthSession
import com.pktech.solar.SupabaseCloudClient
import org.json.JSONObject
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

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
        // A delete supersedes every queued create/update for this local row.
        dao.removeSyncItemsForEntity(entityType, localId)
        val mapping = dao.findSyncMetadata(entityType, localId)
            ?: return 0L // Never-synced rows must not leave a stale UPSERT in the outbox.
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
                    dao.deleteSyncMetadata(item.entityType, item.localId)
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
            remaining = dao.countPendingSyncItems(),
            lastError = lastError
        )
    }


    /**
     * Pull company records from Supabase into the local Room database.
     * Pending local edits are never overwritten; every cloud UUID is mapped
     * to one stable local numeric ID for offline-first operation.
     */
    suspend fun pullRemote(): Int {
        var pulled = 0
        pulled += pullCustomers()
        pulled += pullTechnicians()
        pulled += pullJobs()
        pulled += pullFinanceEntries()
        pulled += pullWorkLogs()
        return pulled
    }

    private suspend fun localId(type: String, cloudId: String): Long? =
        dao.findSyncMetadataByCloudId(type, cloudId)?.localId

    private suspend fun saveMapping(type: String, localId: Long, cloudId: String) {
        val old = dao.findSyncMetadata(type, localId)
        dao.saveSyncMetadata(SyncMetadataEntity(type, localId, cloudId, System.currentTimeMillis(), old?.updatedAt ?: System.currentTimeMillis()))
    }

    private fun dateMillis(value: String): Long {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(value)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return System.currentTimeMillis()
    }

    private suspend fun pullCustomers(): Int {
        var count = 0
        val rows = cloud.select("customers")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val cloudId = row.optString("id")
            if (cloudId.isBlank()) continue
            val existing = localId("customers", cloudId)
            if (existing != null && dao.hasPendingSync("customers", existing)) continue
            val item = com.pktech.solar.data.CustomerEntity(
                id = existing ?: 0L, name = row.optString("name"),
                phone = row.optString("phone"), address = row.optString("address"),
                notes = row.optString("notes"), createdAt = dateMillis(row.optString("created_at"))
            )
            val id = dao.saveCustomer(item)
            saveMapping("customers", id, cloudId); count++
        }
        return count
    }

    private suspend fun pullTechnicians(): Int {
        var count = 0
        val rows = cloud.select("technicians")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val cloudId = row.optString("id")
            if (cloudId.isBlank()) continue
            val existing = localId("technicians", cloudId)
            if (existing != null && dao.hasPendingSync("technicians", existing)) continue
            val item = TechnicianEntity(
                id = existing ?: 0L, name = row.optString("full_name"),
                technicianCode = row.optString("technician_code"), phone = row.optString("phone"),
                lineId = row.optString("line_id"), role = row.optString("role", "TECHNICIAN"),
                dailyWageSatang = row.optLong("daily_wage_satang"), isActive = row.optBoolean("is_active", true),
                createdAt = dateMillis(row.optString("created_at"))
            )
            val id = dao.saveTechnician(item)
            saveMapping("technicians", id, cloudId); count++
        }
        return count
    }

    private suspend fun pullJobs(): Int {
        var count = 0
        val rows = cloud.select("jobs")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val cloudId = row.optString("id")
            if (cloudId.isBlank()) continue
            val existing = localId("jobs", cloudId)
            if (existing != null && dao.hasPendingSync("jobs", existing)) continue
            val item = JobEntity(
                id = existing ?: 0L, jobCode = row.optString("job_code"),
                customerName = row.optString("customer_name"), customerPhone = row.optString("customer_phone"),
                siteAddress = row.optString("site_address"), jobType = row.optString("job_type"),
                description = row.optString("description"), quotedAmountSatang = row.optLong("quoted_amount_satang"),
                status = row.optString("status", "PENDING"), createdAt = dateMillis(row.optString("created_at"))
            )
            val id = dao.saveJob(item)
            saveMapping("jobs", id, cloudId); count++
        }
        return count
    }

    private suspend fun pullFinanceEntries(): Int {
        var count = 0
        val rows = cloud.select("finance_entries")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val cloudId = row.optString("id")
            if (cloudId.isBlank()) continue
            val existing = localId("finance_entries", cloudId)
            if (existing != null && dao.hasPendingSync("finance_entries", existing)) continue
            val item = FinanceEntryEntity(
                id = existing ?: 0L, kind = row.optString("kind"),
                category = row.optString("category"), description = row.optString("description"),
                amountSatang = row.optLong("amount_satang"), entryDate = dateMillis(row.optString("entry_date")),
                createdAt = dateMillis(row.optString("created_at"))
            )
            val id = dao.upsertFinanceEntry(item)
            saveMapping("finance_entries", id, cloudId); count++
        }
        return count
    }

    private suspend fun pullWorkLogs(): Int {
        var count = 0
        val rows = cloud.select("work_logs")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val cloudId = row.optString("id")
            if (cloudId.isBlank()) continue
            val existing = localId("work_logs", cloudId)
            if (existing != null && dao.hasPendingSync("work_logs", existing)) continue
            val technicianCloudId = row.optString("technician_id")
            val technicianId = localId("technicians", technicianCloudId) ?: continue
            val workDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(row.optString("work_date"))?.time ?: continue
            val item = WorkLogEntity(
                id = existing ?: 0L, technicianId = technicianId, workDate = workDate,
                normalDays = row.optDouble("normal_days"), holidayDays = row.optDouble("holiday_days"),
                wagePerDaySatang = row.optLong("wage_per_day_satang"),
                additionalPaySatang = row.optLong("additional_pay_satang"), advanceSatang = row.optLong("advance_satang"),
                isPresent = row.optBoolean("is_present", true), clockIn = row.optString("clock_in"),
                clockOut = row.optString("clock_out"), paid = row.optBoolean("paid"),
                notes = row.optString("notes"), createdAt = dateMillis(row.optString("created_at"))
            )
            val id = dao.upsertWorkLog(item)
            saveMapping("work_logs", id, cloudId); count++
        }
        return count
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
