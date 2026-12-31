package com.pktech.solar

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthSession(val userId: String, val organizationId: String, val displayName: String, val accessToken: String, val refreshToken: String, val role: String)

object SupabaseAuth {
    private const val BASE_URL = "https://xvpgmfuymjpcehktzrft.supabase.co"
    private const val API_KEY = "sb_publishable_xVXBFtvZyiAl-7XrihC_DQ_qTTZg7PR"

    fun signInWithPhone(phoneInput: String, password: String): AuthSession {
        val phone = normalizeThaiPhone(phoneInput)
        require(phone.matches(Regex("""^\+[1-9][0-9]{7,14}$"""))) {
            "กรุณากรอกเบอร์โทรศัพท์ เช่น 0812345678"
        }
        val auth = JSONObject(request("/auth/v1/token?grant_type=password", "POST",
            JSONObject().put("phone", phone).put("password", password).toString()))
        val user = auth.optJSONObject("user") ?: error("ไม่พบข้อมูลผู้ใช้")
        val userId = user.getString("id")
        val token = auth.getString("access_token")
        val profileRows = JSONArray(request("/rest/v1/profiles?id=eq.$userId&select=role,organization_id,full_name,is_active", "GET", token = token))
        check(profileRows.length() == 1) {
            "ไม่พบโปรไฟล์ผู้ใช้ กรุณาให้เจ้าของกิจการกำหนดสิทธิ์ในตาราง profiles"
        }
        val profile = profileRows.getJSONObject(0)
        check(profile.optBoolean("is_active", false)) { "บัญชีนี้ถูกระงับการใช้งาน กรุณาติดต่อเจ้าของกิจการ" }
        val organizationId = profile.optString("organization_id")
        check(organizationId.isNotBlank()) { "บัญชีนี้ยังไม่ได้ผูกกับกิจการ" }
        val displayName = profile.optString("full_name").ifBlank { phone }
        val rawRole = profile.optString("role").uppercase()
        val role = when (rawRole) {
            "OWNER" -> "OWNER"
            "LEAD", "SUPERVISOR", "MANAGER" -> "LEAD"
            "TECHNICIAN", "TECH" -> "TECHNICIAN"
            else -> error("บัญชีนี้ยังไม่ได้กำหนดบทบาทที่รองรับ")
        }
        return AuthSession(userId, organizationId, displayName, token, auth.optString("refresh_token"), role)
    }



    fun signInWithEmail(emailInput: String, password: String): AuthSession {
        val email = emailInput.trim().lowercase()
        require(email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"))) {
            "กรุณากรอกอีเมลให้ถูกต้อง"
        }
        require(password.isNotBlank()) { "กรุณากรอกรหัสผ่าน" }
        val auth = JSONObject(request(
            "/auth/v1/token?grant_type=password",
            "POST",
            JSONObject().put("email", email).put("password", password).toString()
        ))
        val user = auth.optJSONObject("user") ?: error("ไม่พบข้อมูลผู้ใช้")
        val userId = user.getString("id")
        val token = auth.getString("access_token")
        val rows = JSONArray(request(
            "/rest/v1/profiles?id=eq.$userId&select=role,organization_id,full_name,is_active",
            "GET",
            token = token
        ))
        check(rows.length() == 1) { "บัญชีนี้ยังไม่มีโปรไฟล์กิจการ กรุณาให้เจ้าของกิจการอนุมัติและกำหนดสิทธิ์" }
        val profile = rows.getJSONObject(0)
        check(profile.optBoolean("is_active", false)) { "บัญชีนี้ถูกระงับการใช้งาน" }
        val organizationId = profile.optString("organization_id")
        check(organizationId.isNotBlank()) { "บัญชีนี้ยังไม่ได้ผูกกับกิจการ" }
        val role = when (profile.optString("role").uppercase()) {
            "OWNER" -> "OWNER"
            "LEAD", "SUPERVISOR", "MANAGER" -> "LEAD"
            "TECHNICIAN", "TECH" -> "TECHNICIAN"
            else -> error("บัญชีนี้ยังไม่ได้กำหนดบทบาทที่รองรับ")
        }
        return AuthSession(
            userId, organizationId,
            profile.optString("full_name").ifBlank { email },
            token, auth.optString("refresh_token"), role
        )
    }

    fun registerWithEmail(emailInput: String, password: String, fullName: String) {
        val email = emailInput.trim().lowercase()
        require(email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"))) { "กรุณากรอกอีเมลให้ถูกต้อง" }
        require(password.length >= 8) { "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร" }
        require(fullName.isNotBlank()) { "กรุณากรอกชื่อ–นามสกุล" }
        request("/auth/v1/signup", "POST", JSONObject()
            .put("email", email)
            .put("password", password)
            .put("data", JSONObject().put("full_name", fullName).put("registration_status", "PENDING_APPROVAL"))
            .toString())
    }

    fun registerWithPhone(phoneInput: String, password: String, fullName: String) {
        val phone = normalizeThaiPhone(phoneInput)
        require(phone.matches(Regex("""^\\+[1-9][0-9]{7,14}$"""))) { "กรุณากรอกเบอร์โทรศัพท์ เช่น 0812345678" }
        require(password.length >= 8) { "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร" }
        require(fullName.isNotBlank()) { "กรุณากรอกชื่อ–นามสกุล" }
        request("/auth/v1/signup", "POST", JSONObject()
            .put("phone", phone)
            .put("password", password)
            .put("data", JSONObject().put("full_name", fullName).put("registration_status", "PENDING_APPROVAL"))
            .toString())
    }

    fun refreshSession(refreshToken: String): AuthSession {
        require(refreshToken.isNotBlank()) { "เซสชันหมดอายุ กรุณาเข้าสู่ระบบอีกครั้ง" }
        val auth = JSONObject(request(
            "/auth/v1/token?grant_type=refresh_token",
            "POST",
            JSONObject().put("refresh_token", refreshToken).toString()
        ))
        val user = auth.optJSONObject("user") ?: error("ไม่พบข้อมูลผู้ใช้หลังต่ออายุเซสชัน")
        val userId = user.getString("id")
        val token = auth.getString("access_token")
        val rows = JSONArray(request(
            "/rest/v1/profiles?id=eq.$userId&select=role,organization_id,full_name,is_active",
            "GET",
            token = token
        ))
        check(rows.length() == 1) { "ไม่พบโปรไฟล์ผู้ใช้ กรุณาติดต่อผู้ดูแลระบบ" }
        val profile = rows.getJSONObject(0)
        check(profile.optBoolean("is_active", false)) { "บัญชีนี้ถูกระงับการใช้งาน" }
        val organizationId = profile.optString("organization_id")
        check(organizationId.isNotBlank()) { "บัญชีนี้ยังไม่ได้ผูกกับกิจการ" }
        val role = when (profile.optString("role").uppercase()) {
            "OWNER" -> "OWNER"
            "SUPERVISOR", "LEAD", "MANAGER" -> "LEAD"
            "TECHNICIAN", "TECH" -> "TECHNICIAN"
            else -> error("บัญชีนี้ยังไม่ได้กำหนดบทบาทที่รองรับ")
        }
        return AuthSession(
            userId, organizationId,
            profile.optString("full_name").ifBlank { user.optString("phone") },
            token, auth.optString("refresh_token").ifBlank { refreshToken }, role
        )
    }

    private fun request(path: String, method: String, body: String? = null, token: String? = null): String {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", API_KEY)
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val error = runCatching { JSONObject(response) }.getOrNull()
                val message = error?.optString("msg").orEmpty()
                    .ifBlank { error?.optString("message").orEmpty() }
                    .ifBlank { error?.optString("error_description").orEmpty() }
                    .ifBlank { "เชื่อมต่อ Supabase ไม่สำเร็จ (HTTP " + code + ")" }
                throw IllegalStateException(message)
            }
            return response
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
