package com.pktech.solar

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Organization-scoped Supabase REST client.
 *
 * Every operation requires the authenticated user's access token and always
 * applies organization_id from the verified profile. RLS remains the security
 * boundary; this client-side scope is an additional correctness guard.
 */
class SupabaseCloudClient(private val session: AuthSession) {
    companion object {
        private const val BASE_URL = "https://xvpgmfuymjpcehktzrft.supabase.co"
        private const val API_KEY = "sb_publishable_xVXBFtvZyiAl-7XrihC_DQ_qTTZg7PR"
    }

    fun select(table: String, filters: Map<String, String> = emptyMap()): JSONArray {
        requireSafeTable(table)
        val params = linkedMapOf("organization_id" to "eq.${session.organizationId}", "select" to "*")
        filters.forEach { (key, value) ->
            require(key.matches(Regex("[a-z_]+"))) { "ชื่อตัวกรองไม่ถูกต้อง" }
            params[key] = value
        }
        val query = params.entries.joinToString("&") { (key, value) ->
            encode(key) + "=" + encode(value)
        }
        return JSONArray(request("/rest/v1/$table?$query", "GET"))
    }

    fun upsert(table: String, record: JSONObject, conflictColumn: String = "id"): JSONArray {
        requireSafeTable(table)
        require(conflictColumn.matches(Regex("[a-z_]+"))) { "ชื่อคอลัมน์ไม่ถูกต้อง" }
        val payload = JSONObject(record.toString())
            .put("organization_id", session.organizationId)
        return JSONArray(request(
            "/rest/v1/$table?on_conflict=${encode(conflictColumn)}",
            "POST",
            payload.toString(),
            "resolution=merge-duplicates,return=representation"
        ))
    }

    fun deleteById(table: String, id: String): Boolean {
        requireSafeTable(table)
        require(id.isNotBlank()) { "ไม่พบรหัสข้อมูล" }
        request(
            "/rest/v1/$table?id=eq.${encode(id)}&organization_id=eq.${encode(session.organizationId)}",
            "DELETE",
            prefer = "return=minimal"
        )
        return true
    }

    fun checkConnection(): Boolean {
        select("organizations", mapOf("id" to "eq.${session.organizationId}"))
        return true
    }

    private fun request(path: String, method: String, body: String? = null, prefer: String? = null): String {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 12000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", API_KEY)
            connection.setRequestProperty("Authorization", "Bearer ${session.accessToken}")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json")
            if (prefer != null) connection.setRequestProperty("Prefer", prefer)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val error = runCatching { JSONObject(response) }.getOrNull()
                val message = error?.optString("message").orEmpty()
                    .ifBlank { error?.optString("msg").orEmpty() }
                    .ifBlank { error?.optString("details").orEmpty() }
                    .ifBlank { "ซิงก์ข้อมูลไม่สำเร็จ (HTTP $code)" }
                throw IllegalStateException(message)
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun requireSafeTable(table: String) {
        require(table in setOf("customers", "technicians", "jobs", "finance_entries", "work_logs", "job_events", "organizations")) {
            "ไม่อนุญาตให้เข้าถึงตารางนี้"
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
