package com.pktech.app

import android.content.Context
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PkSession(val username: String, val role: String)

object AuthStore {
    private const val PREF = "pktech_local_auth_v1"
    private const val ITERATIONS = 120000
    private const val KEY_LEN = 256
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    fun hasOwner(c: Context) = prefs(c).getBoolean("initialized", false)
    fun current(c: Context): PkSession? {
        val p = prefs(c)
        val name = p.getString("session_user", null) ?: return null
        val role = p.getString("session_role", null) ?: return null
        return PkSession(name, role)
    }
    private fun hash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LEN)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    fun createOwner(c: Context, username: String, password: String): Boolean {
        val p = prefs(c)
        if (hasOwner(c) || username.isBlank() || password.length < 8) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val ok = p.edit().putString("user_${username.lowercase()}_name", username.trim())
            .putString("user_${username.lowercase()}_role", "เจ้าของกิจการ")
            .putString("user_${username.lowercase()}_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("user_${username.lowercase()}_hash", hash(password, salt))
            .putBoolean("initialized", true).commit()
        if (ok) login(c, username, password)
        return ok
    }
    fun addAccount(c: Context, username: String, password: String, role: String): Boolean {
        val p = prefs(c); val key = username.trim().lowercase()
        if (!hasOwner(c) || key.isBlank() || password.length < 8 || role !in listOf("หัวหน้าช่าง", "ช่างติดตั้ง") || p.contains("user_${key}_hash")) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return p.edit().putString("user_${key}_name", username.trim()).putString("user_${key}_role", role)
            .putString("user_${key}_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("user_${key}_hash", hash(password, salt)).commit()
    }
    fun login(c: Context, username: String, password: String): PkSession? {
        val p = prefs(c); val key = username.trim().lowercase()
        val saltText = p.getString("user_${key}_salt", null) ?: return null
        val expected = p.getString("user_${key}_hash", null) ?: return null
        val salt = Base64.decode(saltText, Base64.NO_WRAP)
        if (hash(password, salt) != expected) return null
        val role = p.getString("user_${key}_role", null) ?: return null
        val name = p.getString("user_${key}_name", username.trim()) ?: username.trim()
        p.edit().putString("session_user", name).putString("session_role", role).apply()
        return PkSession(name, role)
    }
    fun logout(c: Context) { prefs(c).edit().remove("session_user").remove("session_role").apply() }
}

@Composable
fun AuthScreen(context: Context, onAuthenticated: (PkSession) -> Unit) {
    val setup = !AuthStore.hasOwner(context)
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color(0xFF071426)).padding(22.dp), contentAlignment = Alignment.Center) {
        Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF102B49)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("☀", color = Color(0xFFFFD447), style = MaterialTheme.typography.displayLarge)
                Text("PK TECH", color = Color.White, style = MaterialTheme.typography.headlineLarge)
                Text("SOLAR ENERGY & ELECTRICAL", color = Color(0xFF8DE7FF), style = MaterialTheme.typography.labelLarge)
                Text(if (setup) "สร้างบัญชีเจ้าของกิจการ" else "เข้าสู่ระบบ", color = Color.White, style = MaterialTheme.typography.titleLarge)
                if (setup) Text("ตั้งค่าบัญชีผู้ดูแลระบบครั้งแรก ชื่อผู้ใช้และรหัสผ่านจะเก็บไว้ในเครื่องนี้", color = Color(0xFFBBD4E8))
                OutlinedTextField(username, { username = it }, label = { Text("ชื่อผู้ใช้งาน") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it }, label = { Text("รหัสผ่าน (อย่างน้อย 8 ตัว)") }, singleLine = true, visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(), trailingIcon = { TextButton(onClick = { visible = !visible }) { Text(if (visible) "ซ่อน" else "แสดง") } }, modifier = Modifier.fillMaxWidth())
                if (setup) OutlinedTextField(confirm, { confirm = it }, label = { Text("ยืนยันรหัสผ่าน") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error, color = Color(0xFFFF8A80))
                Button(onClick = {
                    error = when {
                        username.isBlank() -> "กรุณากรอกชื่อผู้ใช้งาน"
                        password.length < 8 -> "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร"
                        setup && password != confirm -> "รหัสผ่านไม่ตรงกัน"
                        setup && AuthStore.createOwner(context, username, password) -> { onAuthenticated(AuthStore.current(context)!!); "" }
                        setup -> "สร้างบัญชีไม่สำเร็จ หรือชื่อผู้ใช้ซ้ำ"
                        else -> {
                            val session = AuthStore.login(context, username, password)
                            if (session == null) "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง" else { onAuthenticated(session); "" }
                        }
                    }
                }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (setup) "สร้างบัญชีและเข้าสู่ระบบ" else "เข้าสู่ระบบ") }
                Text("ระบบล็อกอินแบบออฟไลน์ • ไม่ต้องใช้อีเมล", color = Color(0xFFBBD4E8), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun AccountManagement(context: Context, role: String) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var accountRole by remember { mutableStateOf("ช่างติดตั้ง") }
    var menu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    if (role != "เจ้าของกิจการ") return
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF102B49)), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("สร้างบัญชีทีมงาน", color = Color.White, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(username, { username = it }, label = { Text("ชื่อผู้ใช้งานใหม่") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("รหัสผ่าน (อย่างน้อย 8 ตัว)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Box {
                OutlinedButton(onClick = { menu = true }) { Text("สิทธิ์: $accountRole") }
                DropdownMenu(menu, { menu = false }) {
                    listOf("หัวหน้าช่าง", "ช่างติดตั้ง").forEach { r -> DropdownMenuItem(text = { Text(r) }, onClick = { accountRole = r; menu = false }) }
                }
            }
            Button(onClick = {
                val ok = AuthStore.addAccount(context, username, password, accountRole)
                message = if (ok) "สร้างบัญชีสำเร็จ" else "สร้างไม่สำเร็จ: ตรวจชื่อผู้ใช้ซ้ำและรหัสผ่านอย่างน้อย 8 ตัว"
                if (ok) { username = ""; password = "" }
            }, enabled = username.isNotBlank() && password.length >= 8, modifier = Modifier.fillMaxWidth()) { Text("เพิ่มบัญชี") }
            if (message.isNotBlank()) Text(message, color = Color(0xFF8DE7FF))
        }
    }
}
