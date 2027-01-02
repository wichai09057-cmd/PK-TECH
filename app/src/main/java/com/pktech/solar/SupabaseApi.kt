package com.pktech.solar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val displayName: String,
    val role: String,
    val organizationId: String
)

object SupabaseApi {
    private const val BASE_URL = "https://xvpgmfuymjpcehktzrft.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_xVXBFtvZyiAl-7XrihC_DQ_qTTZg7PR"

    suspend fun signIn(username: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        val login = username.trim().lowercase()
        require(login.isNotBlank() && password.isNotBlank()) { "กรุณากรอกชื่อผู้ใช้และรหัสผ่าน" }
        // New and existing PK TECH accounts use a deterministic internal email alias.
        // This also supports technician profiles created before username was stored in profiles.
        val directAuth = runCatching {
            JSONObject(request("POST", "/auth/v1/token?grant_type=password",
                JSONObject().put("email", "$login@accounts.pktech.invalid").put("password", password)))
        }.getOrNull()
        if (directAuth != null && directAuth.has("access_token")) {
            val user = directAuth.getJSONObject("user")
            val userId = user.getString("id")
            val profileRows = JSONArray(request("GET",
                "/rest/v1/profiles?select=display_name,role,organization_id,is_active&id=eq.$userId",
                token = directAuth.getString("access_token")))
            require(profileRows.length() == 1) { "ไม่พบข้อมูลบัญชีผู้ใช้ กรุณาติดต่อเจ้าของกิจการ" }
            val profile = profileRows.getJSONObject(0)
            require(profile.optBoolean("is_active", true)) { "บัญชีนี้ถูกปิดใช้งาน กรุณาติดต่อเจ้าของกิจการ" }
            return@withContext AuthSession(
                directAuth.getString("access_token"), directAuth.optString("refresh_token"),
                userId, profile.optString("display_name").ifBlank { login },
                profile.optString("role", "technician"), profile.optString("organization_id")
            )
        }
        val result = JSONObject(request("POST", "/functions/v1/login-with-username",
            JSONObject().put("username", login).put("password", password)))
        AuthSession(result.getString("access_token"), result.optString("refresh_token"),
            result.getString("user_id"), result.optString("display_name").ifBlank { login },
            result.optString("role", "technician"), result.optString("organization_id"))
    }

    suspend fun registerOwner(fullName: String, phone: String, username: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        request("POST", "/functions/v1/register-owner",
            JSONObject().put("full_name", fullName).put("phone", phone)
                .put("username", username.trim().lowercase()).put("password", password))
        signIn(username, password)
    }

    suspend fun rows(table: String, query: String, token: String): JSONArray = withContext(Dispatchers.IO) {
        JSONArray(request("GET", "/rest/v1/$table?$query", token = token))
    }

    suspend fun insert(table: String, body: JSONObject, token: String): JSONArray = withContext(Dispatchers.IO) {
        JSONArray(request("POST", "/rest/v1/$table", body, token, "return=representation"))
    }

    suspend fun update(table: String, filter: String, body: JSONObject, token: String): JSONArray = withContext(Dispatchers.IO) {
        JSONArray(request("PATCH", "/rest/v1/$table?$filter", body, token, "return=representation"))
    }

    suspend fun upsert(table: String, conflict: String, body: JSONObject, token: String): JSONArray = withContext(Dispatchers.IO) {
        JSONArray(request("POST", "/rest/v1/$table?on_conflict=$conflict", body, token, "resolution=merge-duplicates,return=representation"))
    }

    suspend fun delete(table: String, filter: String, token: String) = withContext(Dispatchers.IO) {
        request("DELETE", "/rest/v1/$table?$filter", token = token, prefer = "return=minimal")
    }

    suspend fun rpc(functionName: String, body: JSONObject, token: String): String = withContext(Dispatchers.IO) {
        request("POST", "/rest/v1/rpc/$functionName", body, token, "return=minimal")
    }

    suspend fun createTeam(token: String, name: String, username: String, password: String,
                           phone: String, lineId: String, role: String, wageSatang: Long): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(request("POST", "/functions/v1/owner-create-team-account",
            JSONObject().put("full_name", name).put("username", username).put("password", password)
                .put("phone", phone).put("line_id", lineId).put("role", role)
                .put("daily_wage_satang", wageSatang), token))
    }

    private fun request(method: String, path: String, body: JSONObject? = null,
                        token: String? = null, prefer: String? = null): String {
        val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching {
                    val json = JSONObject(response)
                    listOf("msg", "message", "error_description", "error")
                        .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
                }.getOrNull()
                throw IllegalStateException(message ?: "เชื่อมต่อระบบไม่สำเร็จ (HTTP $code)")
            }
            return response
        } finally { connection.disconnect() }
    }
}
