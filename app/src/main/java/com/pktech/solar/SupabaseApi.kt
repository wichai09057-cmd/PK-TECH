package com.pktech.solar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
        val body = JSONObject().put("username", login).put("password", password)
        val result = JSONObject(request(
            method = "POST",
            path = "/functions/v1/login-with-username",
            body = body
        ))
        AuthSession(
            accessToken = result.getString("access_token"),
            refreshToken = result.optString("refresh_token"),
            userId = result.getString("user_id"),
            displayName = result.optString("display_name").ifBlank { login },
            role = result.optString("role", "technician"),
            organizationId = result.optString("organization_id")
        )
    }

    private fun request(method: String, path: String, body: JSONObject? = null): String {
        val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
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
        } finally {
            connection.disconnect()
        }
    }
}
