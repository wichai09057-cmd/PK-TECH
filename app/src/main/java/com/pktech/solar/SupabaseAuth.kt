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
        val profileRows = JSONArray(request("/rest/v1/profiles?id=eq.$userId&select=role,display_name,phone,organization_id", "GET", token = token))
        check(profileRows.length() == 1) {
            "ไม่พบโปรไฟล์ผู้ใช้ กรุณาให้เจ้าของกิจการกำหนดสิทธิ์ในตาราง profiles"
        }
        val profile = profileRows.getJSONObject(0)
        // Legacy PK TECH schema stores display_name and lowercase roles; organization-scoped cloud sync
        // remains disabled until the organization migration is applied.
        val organizationId = profile.optString("organization_id").ifBlank { "legacy" }
        val displayName = profile.optString("display_name").ifBlank { phone }
        val role = when (profile.optString("role").lowercase()) {
            "owner" -> "OWNER"
            "lead", "supervisor" -> "LEAD"
            "technician" -> "TECHNICIAN"
            else -> error("บัญชีนี้ยังไม่ได้กำหนดบทบาทที่รองรับ")
        }
        return AuthSession(userId, organizationId, displayName, token, auth.optString("refresh_token"), role)
    }



    fun signInWithEmail(emailInput: String, password: String): AuthSession {
        val raw = emailInput.trim().lowercase()
        val email = if (raw.contains("@")) raw else {
            require(raw.matches(Regex("^[a-z0-9][a-z0-9._-]{3,29}$"))) { "กรุณากรอก Username หรืออีเมลให้ถูกต้อง" }
            "$raw@accounts.pktech.invalid"
        }
        require(email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"))) { "กรุณากรอก Username หรืออีเมลให้ถูกต้อง" }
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
            "/rest/v1/profiles?id=eq.$userId&select=role,display_name,phone,organization_id",
            "GET",
            token = token
        ))
        check(rows.length() == 1) { "บัญชีนี้ยังไม่มีโปรไฟล์กิจการ กรุณาให้เจ้าของกิจการอนุมัติและกำหนดสิทธิ์" }
        val profile = rows.getJSONObject(0)
        val organizationId = profile.optString("organization_id").ifBlank { "legacy" }
        val role = when (profile.optString("role").lowercase()) {
            "owner" -> "OWNER"
            "lead", "supervisor" -> "LEAD"
            "technician" -> "TECHNICIAN"
            else -> error("บัญชีนี้ยังไม่ได้กำหนดบทบาทที่รองรับ")
        }
        return AuthSession(
            userId, organizationId,
            profile.optString("display_name").ifBlank { email },
            token, auth.optString("refresh_token"), role
        )
    }

    fun registerWithEmail(emailInput: String, password: String, fullName: String, inviteCode: String) {
        val email = emailInput.trim().lowercase()
        require(email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"))) { "กรุณากรอกอีเมลให้ถูกต้อง" }
        require(password.length >= 8) { "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร" }
        require(fullName.isNotBlank()) { "กรุณากรอกชื่อ–นามสกุล" }
        require(inviteCode.trim().isNotBlank()) { "กรุณากรอกรหัสเชิญจากเจ้าของกิจการ" }
        request("/auth/v1/signup", "POST", JSONObject()
            .put("email", email)
            .put("password", password)
            .put("data", JSONObject().put("full_name", fullName).put("display_name", fullName).put("invite_code", inviteCode.trim().uppercase()))
            .toString())
    }

    fun registerWithPhone(phoneInput: String, password: String, fullName: String, inviteCode: String) {
        val phone = normalizeThaiPhone(phoneInput)
        require(phone.matches(Regex("""^\+[1-9][0-9]{7,14}$"""))) { "กรุณากรอกเบอร์โทรศัพท์ เช่น 0812345678" }
        require(password.length >= 8) { "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร" }
        require(fullName.isNotBlank()) { "กรุณากรอกชื่อ–นามสกุล" }
        require(inviteCode.trim().isNotBlank()) { "กรุณากรอกรหัสเชิญจากเจ้าของกิจการ" }
        request("/auth/v1/signup", "POST", JSONObject()
            .put("phone", phone)
            .put("password", password)
            .put("data", JSONObject().put("full_name", fullName).put("display_name", fullName).put("invite_code", inviteCode.trim().uppercase()))
            .toString())
    }


    fun createTeamAccount(fullName: String, phone: String, lineId: String, role: String, dailyWageSatang: Long, username: String, password: String, accessToken: String): JSONObject {
        require(fullName.isNotBlank()) { "กรุณากรอกชื่อทีมงาน" }
        require(username.matches(Regex("^[a-z0-9][a-z0-9._-]{3,29}$"))) { "Username ต้องมี 4-30 ตัวอักษร" }
        require(password.matches(Regex("^[0-9]{6,8}$"))) { "Password ต้องเป็นตัวเลข 6-8 หลัก (Supabase กำหนดขั้นต่ำ 6 ตัว)" }
        val body = JSONObject()
            .put("full_name", fullName.trim())
            .put("phone", phone.trim())
            .put("line_id", lineId.trim())
            .put("role", role.lowercase())
            .put("daily_wage_satang", dailyWageSatang)
            .put("username", username.trim().lowercase())
            .put("password", password)
        return JSONObject(request("/functions/v1/owner-create-team-account", "POST", body.toString(), accessToken))
    }

    fun createTeamInvite(fullName: String, phone: String, lineId: String, role: String, dailyWageSatang: Long, accessToken: String): JSONObject {
        require(fullName.isNotBlank()) { "กรุณากรอกชื่อทีมงาน" }
        val body = JSONObject().put("p_full_name", fullName.trim())
            .put("p_phone", phone.trim()).put("p_line_id", lineId.trim())
            .put("p_role", role.lowercase()).put("p_daily_wage_satang", dailyWageSatang)
        return JSONObject(request("/rest/v1/rpc/create_team_invite", "POST", body.toString(), accessToken))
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
            "/rest/v1/profiles?id=eq.$userId&select=role,display_name,phone,organization_id",
            "GET",
            token = token
        ))
        check(rows.length() == 1) { "ไม่พบโปรไฟล์ผู้ใช้ กรุณาติดต่อผู้ดูแลระบบ" }
        val profile = rows.getJSONObject(0)
        val organizationId = profile.optString("organization_id").ifBlank { "legacy" }
        val role = when (profile.optString("role").lowercase()) {
            "owner" -> "OWNER"
            "lead", "supervisor" -> "LEAD"
            "technician" -> "TECHNICIAN"
            else -> error("บัญชีนี้ยังไม่ได้กำหนดบทบาทที่รองรับ")
        }
        return AuthSession(
            userId, organizationId,
            profile.optString("display_name").ifBlank { user.optString("phone") },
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
                    .ifBlank { error?.optString("error").orEmpty() }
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
