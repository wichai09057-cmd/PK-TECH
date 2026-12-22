package com.pktech.app

import android.content.Context
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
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
    fun createOwner(c: Context, username: String, password: String, remember: Boolean = true): Boolean {
        val p = prefs(c)
        if (hasOwner(c) || username.isBlank() || password.length < 8) return false
        val key = username.trim().lowercase()
        if (p.contains("user_${key}_hash")) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val ok = p.edit().putString("user_${key}_name", username.trim())
            .putString("user_${key}_role", "เจ้าของกิจการ")
            .putString("user_${key}_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("user_${key}_hash", hash(password, salt))
            .putBoolean("initialized", true).commit()
        if (ok) login(c, username, password, remember)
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
    fun login(c: Context, username: String, password: String, remember: Boolean = true): PkSession? {
        val p = prefs(c); val key = username.trim().lowercase()
        val saltText = p.getString("user_${key}_salt", null) ?: return null
        val expected = p.getString("user_${key}_hash", null) ?: return null
        val salt = Base64.decode(saltText, Base64.NO_WRAP)
        if (hash(password, salt) != expected) return null
        val role = p.getString("user_${key}_role", null) ?: return null
        val name = p.getString("user_${key}_name", username.trim()) ?: username.trim()
        if (remember) {
            p.edit().putString("session_user", name).putString("session_role", role).apply()
        } else {
            p.edit().remove("session_user").remove("session_role").apply()
        }
        return PkSession(name, role)
    }
    fun logout(c: Context) { prefs(c).edit().remove("session_user").remove("session_role").apply() }
    fun resetOwnerAccess(c: Context) { prefs(c).edit().clear().commit() }
}

@Composable
fun AuthScreen(context: Context, onAuthenticated: (PkSession) -> Unit) {
    var setup by remember { mutableStateOf(!AuthStore.hasOwner(context)) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var rememberLogin by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    val cyan = Color(0xFF38E8FF)
    val gold = Color(0xFFFFD33D)
    val green = Color(0xFF12C928)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF9FEFFF),
        focusedLabelColor = Color(0xFF06245D), unfocusedLabelColor = Color(0xFF17335C),
        focusedTextColor = Color(0xFF06245D), unfocusedTextColor = Color(0xFF06245D),
        cursorColor = green, focusedContainerColor = Color(0xFFF8FBFF),
        unfocusedContainerColor = Color(0xFFF8FBFF)
    )
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF031746))) {
        val compact = maxHeight < 760.dp
        Column(
            Modifier.fillMaxWidth().height(if (compact) maxHeight * .34f else maxHeight * .38f)
                .background(androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color(0xFF087BEA), Color(0xFF00B9F2), Color(0xFF063B91))))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("☀", color = gold, style = MaterialTheme.typography.displayLarge)
            Text("PK TECH", color = Color.White, style = MaterialTheme.typography.displayMedium.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.Black))
            Text("โซล่าเซลล์ และไฟฟ้า", color = gold, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold))
            Text("ให้คำปรึกษา บริการติดตั้งและดูแลหลังการติดตั้ง",
                color = Color.White, textAlign = TextAlign.Center)
            Text("▰  ▰  ▰  ▰  ▰", color = cyan)
        }
        Column(
            Modifier.fillMaxSize().padding(top = if (compact) maxHeight * .30f else maxHeight * .34f)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFF062D78), Color(0xFF031746))),
                    RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp))
                .verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)
        ) {
            Text("ยินดีต้อนรับ", color = Color.White,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Black))
            Text("เข้าสู่ระบบจัดการงาน PK TECH", color = Color.White,
                style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            OutlinedTextField(username, { username = it; error = "" },
                label = { Text("ชื่อผู้ใช้งาน") }, placeholder = { Text("กรอกชื่อผู้ใช้งาน") },
                leadingIcon = { Text("👤") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp),
                shape = RoundedCornerShape(24.dp), colors = fieldColors)
            OutlinedTextField(password, { password = it; error = "" },
                label = { Text("รหัสผ่าน") }, placeholder = { Text("กรอกรหัสผ่าน") },
                leadingIcon = { Text("🔒") }, singleLine = true,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { visible = !visible }) {
                    Text(if (visible) "ซ่อน" else "แสดง", color = Color(0xFF06245D))
                } }, modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp),
                shape = RoundedCornerShape(24.dp), colors = fieldColors)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(rememberLogin, { rememberLogin = it },
                    colors = CheckboxDefaults.colors(checkedColor = green))
                Text("จดจำการเข้าสู่ระบบ", color = Color.White)
            }
            if (error.isNotBlank()) Text(error, color = Color(0xFFFFB9AE), textAlign = TextAlign.Center)
            Button(onClick = {
                error = when {
                    username.isBlank() -> "กรุณากรอกชื่อผู้ใช้งาน"
                    password.length < 8 -> "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร"
                    setup && AuthStore.createOwner(context, username, password, rememberLogin) -> {
                        AuthStore.current(context)?.let(onAuthenticated); ""
                    }
                    setup -> "ไม่สามารถเริ่มต้นบัญชีได้ กรุณาลองอีกครั้ง"
                    else -> {
                        val session = AuthStore.login(context, username, password, rememberLogin)
                        if (session == null) "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"
                        else { onAuthenticated(session); "" }
                    }
                }
            }, enabled = username.isNotBlank() && password.length >= 8,
                modifier = Modifier.fillMaxWidth().height(74.dp),
                shape = RoundedCornerShape(40.dp),
                border = androidx.compose.foundation.BorderStroke(3.dp, gold),
                colors = ButtonDefaults.buttonColors(containerColor = green,
                    contentColor = Color.White, disabledContainerColor = Color(0xFF31588E))) {
                Text(if (setup) "➜  สร้างบัญชีและเข้าสู่ระบบ" else "➜  เข้าสู่ระบบ",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black))
            }
            Text("ระบบล็อกอินออฟไลน์ • ไม่ต้องใช้อีเมล", color = Color(0xFFD8F4FF))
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
