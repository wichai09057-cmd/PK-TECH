package com.pktech.app

import android.content.Context
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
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
    val setup = remember { !AuthStore.hasOwner(context) }
    var error by remember { mutableStateOf<String?>(null) }
    PkTechLoginScreen(
        errorMessage = error,
        setupMode = setup,
        onLoginClick = { username, password ->
            error = when {
                username.isBlank() -> "กรุณากรอกชื่อผู้ใช้"
                password.length < 8 -> "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร"
                setup -> {
                    if (AuthStore.createOwner(context, username, password, true)) {
                        AuthStore.current(context)?.let(onAuthenticated)
                        null
                    } else "ไม่สามารถสร้างบัญชีเจ้าของกิจการได้ กรุณาลองอีกครั้ง"
                }
                else -> {
                    val session = AuthStore.login(context, username, password, true)
                    if (session == null) "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"
                    else { onAuthenticated(session); null }
                }
            }
        }
    )
}

@Composable
fun PkTechLoginScreen(
    onLoginClick: (username: String, password: String) -> Unit,
    errorMessage: String? = null,
    setupMode: Boolean = false
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.pk_tech_bg),
            contentDescription = "PK TECH Login Background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Color(0x55031832)))
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(112.dp))
            Column(
                Modifier.fillMaxWidth()
                    .shadow(16.dp, RoundedCornerShape(22.dp), ambientColor = Color(0xFF00B0FF), spotColor = Color(0xFF00E5FF))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xE6061C3B))
                    .border(2.dp, Brush.verticalGradient(listOf(Color(0xFF40C4FF), Color(0xFF0091EA))), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (setupMode) "สร้างบัญชีเจ้าของกิจการ" else "เข้าสู่ระบบ PK TECH",
                    color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = username, onValueChange = { username = it },
                    placeholder = { Text("ชื่อผู้ใช้", color = Color(0xFFE3F2FD), fontSize = 16.sp) },
                    leadingIcon = { Icon(Icons.Default.Person, null, tint = Color.White) },
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xE60A2447), unfocusedContainerColor = Color(0xD90A2447),
                        focusedBorderColor = Color(0xFF40C4FF), unfocusedBorderColor = Color(0xFF29B6F6),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        cursorColor = Color(0xFF76FF03)
                    ), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    placeholder = { Text("รหัสผ่าน", color = Color(0xFFE3F2FD), fontSize = 16.sp) },
                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = Color.White) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                if (passwordVisible) "ซ่อนรหัสผ่าน" else "แสดงรหัสผ่าน", tint = Color.White)
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xE60A2447), unfocusedContainerColor = Color(0xD90A2447),
                        focusedBorderColor = Color(0xFF40C4FF), unfocusedBorderColor = Color(0xFF29B6F6),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        cursorColor = Color(0xFF76FF03)
                    ), modifier = Modifier.fillMaxWidth()
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = Color(0xFFFF8A80), fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 4.dp))
                }
                Button(
                    onClick = { onLoginClick(username.trim(), password) },
                    enabled = username.isNotBlank() && password.length >= 8,
                    contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent,
                        disabledContainerColor = Color(0xFF31588E)),
                    modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(28.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF76FF03), Color(0xFF1B9E00))))
                        .border(1.5.dp, Color(0xFFB2FF59), RoundedCornerShape(28.dp))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Login, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Text(if (setupMode) "สร้างบัญชีและเข้าสู่ระบบ" else "เข้าสู่ระบบ",
                            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text("ระบบล็อกอินออฟไลน์ • ไม่ต้องใช้อีเมล", color = Color(0xFFD8F4FF), fontSize = 12.sp)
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
