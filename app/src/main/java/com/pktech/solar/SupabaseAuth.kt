package com.pktech.solar

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthSession(val userId: String, val accessToken: String, val refreshToken: String)

object SupabaseAuth {
    private const val BASE_URL = "https://xvpgmfuymjpcehktzrft.supabase.co"
    private const val API_KEY = "sb_publishable_xVXBFtvZyiAl-7XrihC_DQ_qTTZg7PR"

    fun signInWithPhone(phoneInput: String, password: String): AuthSession {
        val phone = normalizeThaiPhone(phoneInput)
        require(phone.matches(Regex("^\\+[1-9][0-9]{7,14}$"))) {
            "กรุณากรอกเบอร์โทรศัพท์พร้อมรหัสประเทศ เช่น +66812345678"
        }
        val connection = (URL("$BASE_URL/auth/v1/token?grant_type=password").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("apikey", API_KEY)
            val body = JSONObject().put("phone", phone).put("password", password).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrElse {
                throw IllegalStateException("เซิร์ฟเวอร์ส่งข้อมูลไม่ถูกต้อง (HTTP $code)")
            }
            if (code !in 200..299) {
                val message = json.optString("msg").ifBlank { json.optString("message") }
                    .ifBlank { json.optString("error_description") }
                    .ifBlank { "เข้าสู่ระบบไม่สำเร็จ (HTTP $code)" }
                throw IllegalStateException(message)
            }
            val user = json.optJSONObject("user") ?: throw IllegalStateException("ไม่พบข้อมูลผู้ใช้")
            return AuthSession(userId = user.getString("id"),
                accessToken = json.getString("access_token"),
                refreshToken = json.optString("refresh_token"))
        } finally {
            connection.disconnect()
        }
    }

    private fun normalizeThaiPhone(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            input.trim().startsWith("+") -> "+" + digits
            digits.startsWith("66") -> "+" + digits
            digits.startsWith("0") && digits.length == 10 -> "+66" + digits.drop(1)
            else -> input.trim()
        }
    }
}
