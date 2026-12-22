package com.pktech.app

import android.content.Context
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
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

    val navy = when (BuildConfig.LOGIN_THEME) {
        "emerald" -> Color(0xFF073B35)
        "gold" -> Color(0xFF49300A)
        else -> Color(0xFF061B48)
    }
    val deep = when (BuildConfig.LOGIN_THEME) {
        "emerald" -> Color(0xFF021A18)
        "gold" -> Color(0xFF1F1605)
        else -> Color(0xFF020B20)
    }
    val cyan = when (BuildConfig.LOGIN_THEME) {
        "emerald" -> Color(0xFF54E0B4)
        "gold" -> Color(0xFFFFD36A)
        else -> Color(0xFF22D9F5)
    }
    val gold = when (BuildConfig.LOGIN_THEME) {
        "emerald" -> Color(0xFFFFD36A)
        "gold" -> Color(0xFFFFA91F)
        else -> Color(0xFFFFC928)
    }
    val green = when (BuildConfig.LOGIN_THEME) {
        "emerald" -> Color(0xFF16B981)
        "gold" -> Color(0xFFB7791F)
        else -> Color(0xFF16C94A)
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF9EDCF2),
        focusedLabelColor = cyan, unfocusedLabelColor = Color(0xFF17335C),
        focusedTextColor = navy, unfocusedTextColor = navy, cursorColor = green,
        focusedContainerColor = Color(0xFFF8FBFF), unfocusedContainerColor = Color(0xFFF8FBFF)
    )

    Box(
        Modifier.fillMaxSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0759C8), navy, deep))
        )
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(containerColor = navy.copy(alpha = 0.98f)),
                border = androidx.compose.foundation.BorderStroke(3.dp, cyan)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.pk_tech_login_banner),
                        contentDescription = "PK TECH โซลาร์เซลล์และไฟฟ้า",
                        modifier = Modifier.fillMaxWidth().height(270.dp),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        "เข้าสู่ระบบ PK TECH",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                        ),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        if (setup) "สร้างบัญชีเจ้าของกิจการครั้งแรกเพื่อเริ่มใช้งาน" else "ระบบจัดการงานช่าง PK TECH",
                        color = Color(0xFFD8F4FF),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; error = "" },
                        label = { Text("ชื่อผู้ใช้งาน") },
                        leadingIcon = { Text("👤") },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp),
                        colors = fieldColors
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; error = "" },
                        label = { Text("รหัสผ่าน") },
                        leadingIcon = { Text("🔒") },
                        singleLine = true,
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { visible = !visible }) {
                                Text(if (visible) "ซ่อน" else "แสดง", color = Color(0xFF0879B9))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = fieldColors
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rememberLogin,
                            onCheckedChange = { rememberLogin = it },
                            colors = CheckboxDefaults.colors(checkedColor = green)
                        )
                        Text("จดจำการเข้าสู่ระบบ", color = Color.White)
                    }
                    if (error.isNotBlank()) {
                        Text(error, color = Color(0xFFFFB9AE), textAlign = TextAlign.Center)
                    }
                    Button(
                        onClick = {
                            error = when {
                                username.isBlank() -> "กรุณากรอกชื่อผู้ใช้งาน"
                                password.length < 8 -> "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร"
                                setup && AuthStore.createOwner(context, username, password, rememberLogin) -> {
                                    AuthStore.current(context)?.let(onAuthenticated)
                                    ""
                                }
                                setup -> "ไม่สามารถเริ่มต้นบัญชีได้ กรุณาลองอีกครั้ง"
                                else -> {
                                    val session = AuthStore.login(context, username, password, rememberLogin)
                                    if (session == null) "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"
                                    else { onAuthenticated(session); "" }
                                }
                            }
                        },
                        enabled = username.isNotBlank() && password.length >= 8,
                        modifier = Modifier.fillMaxWidth().height(70.dp),
                        shape = RoundedCornerShape(38.dp),
                        border = androidx.compose.foundation.BorderStroke(2.dp, gold),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = green, contentColor = Color.White,
                            disabledContainerColor = Color(0xFF31588E),
                            disabledContentColor = Color(0xFFB7CBE5)
                        )
                    ) {
                        Text(if (setup) "สร้างบัญชีและเข้าสู่ระบบ" else "เข้าสู่ระบบ", style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                        ))
                    }
                    Text(
                        "ระบบล็อกอินออฟไลน์ • ไม่ต้องใช้อีเมล",
                        color = Color(0xFFD8F4FF),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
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
