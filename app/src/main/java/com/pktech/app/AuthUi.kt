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
    fun createOwner(c: Context, username: String, password: String): Boolean {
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
    fun resetOwnerAccess(c: Context) { prefs(c).edit().clear().commit() }
}

@Composable
fun AuthScreen(context: Context, onAuthenticated: (PkSession) -> Unit) {
    var setup by remember { mutableStateOf(!AuthStore.hasOwner(context)) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var rememberLogin by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    val cyan = Color(0xFF39D9FF)
    val gold = Color(0xFFFFD52A)
    val navy = Color(0xFF08265F)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = cyan,
        unfocusedBorderColor = Color(0xFFBDEEFF),
        focusedLabelColor = Color(0xFF0879B9),
        unfocusedLabelColor = Color(0xFF17335C),
        focusedTextColor = navy,
        unfocusedTextColor = navy,
        cursorColor = Color(0xFF0076C9),
        focusedContainerColor = Color(0xFFF7FBFF),
        unfocusedContainerColor = Color(0xFFF7FBFF)
    )

    Box(
        Modifier.fillMaxSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(Color(0xFF006BFF), Color(0xFF003B9F), Color(0xFF00143F))
            )
        )
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xF005205B)),
                border = androidx.compose.foundation.BorderStroke(3.dp, Color(0xFF19DFFF))
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Solar-themed banner uses the app's bundled vector artwork.
                    Box(
                        Modifier.fillMaxWidth().height(205.dp)
                            .background(Color(0xFF0645A7), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.pk_tech_login_banner),
                            contentDescription = "ภาพพื้นหลังพลังงานแสงอาทิตย์และแผงโซลาร์เซลล์",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alpha = 1f
                        )
                        Box(
                            Modifier.fillMaxSize()
                                .background(Color(0x18052D78), RoundedCornerShape(22.dp))
                        )
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("⚡", color = gold, style = MaterialTheme.typography.headlineLarge)
                            Text(
                                "PK TECH",
                                color = Color.White,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                                ),
                                maxLines = 1
                            )
                            Text(
                                "SOLAR ENERGY & ELECTRICAL",
                                color = cyan,
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            Text(
                                "โซล่าเซลล์และไฟฟ้า",
                                color = gold,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            Text(
                                "ให้คำปรึกษา • ติดตั้ง • ดูแลหลังการติดตั้ง",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }

                    Text(
                        if (setup) "สร้างบัญชีเจ้าของกิจการ" else "ยินดีต้อนรับ",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 27.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        if (setup) "ตั้งค่าบัญชีผู้ดูแลระบบครั้งแรก"
                        else "เข้าสู่ระบบจัดการงาน PK TECH",
                        color = Color(0xFFD9F4FF),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; error = "" },
                        label = { Text("ชื่อผู้ใช้งาน") },
                        placeholder = { Text("กรอกชื่อผู้ใช้งาน") },
                        leadingIcon = { Text("👤", style = MaterialTheme.typography.titleLarge) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 78.dp),
                        colors = fieldColors
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; error = "" },
                        label = { Text("รหัสผ่าน") },
                        placeholder = { Text("กรอกรหัสผ่าน") },
                        leadingIcon = { Text("🔒", style = MaterialTheme.typography.titleLarge) },
                        singleLine = true,
                        visualTransformation = if (visible) VisualTransformation.None
                            else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { visible = !visible }) {
                                Text(if (visible) "ซ่อน" else "แสดง",
                                    color = Color(0xFF0879B9))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = fieldColors
                    )
                    if (setup) {
                        OutlinedTextField(
                            value = confirm,
                            onValueChange = { confirm = it; error = "" },
                            label = { Text("ยืนยันรหัสผ่าน") },
                            placeholder = { Text("กรอกรหัสผ่านอีกครั้ง") },
                            leadingIcon = { Text("🔐", style = MaterialTheme.typography.titleLarge) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = fieldColors
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rememberLogin,
                            onCheckedChange = { rememberLogin = it },
                            colors = CheckboxDefaults.colors(checkedColor = Color(0xFF19D43B))
                        )
                        Text("จดจำการเข้าสู่ระบบ", color = Color.White,
                            style = MaterialTheme.typography.titleMedium)
                    }

                    if (error.isNotBlank()) {
                        Text(
                            error,
                            color = Color(0xFFFFC4BC),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            error = when {
                                username.isBlank() -> "กรุณากรอกชื่อผู้ใช้งาน"
                                password.length < 8 -> "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร"
                                setup && password != confirm -> "รหัสผ่านไม่ตรงกัน"
                                setup && AuthStore.createOwner(context, username, password) -> {
                                    AuthStore.current(context)?.let(onAuthenticated)
                                    ""
                                }
                                setup -> "สร้างบัญชีไม่สำเร็จ หรือชื่อผู้ใช้ซ้ำ"
                                else -> {
                                    val session = AuthStore.login(context, username, password)
                                    if (session == null) "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"
                                    else { onAuthenticated(session); "" }
                                }
                            }
                        },
                        enabled = username.isNotBlank() && password.length >= 8 &&
                            (!setup || (confirm.isNotBlank() && confirm == password)),
                        modifier = Modifier.fillMaxWidth().height(76.dp),
                        shape = RoundedCornerShape(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF13C92C),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF31588E),
                            disabledContentColor = Color(0xFFB7CBE5)
                        )
                    ) {
                        Text(
                            if (setup) "สร้างบัญชีและเข้าสู่ระบบ" else "เข้าสู่ระบบ",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 21.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                            ),
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        if (setup) "กรอกชื่อผู้ใช้และรหัสผ่านอย่างน้อย 8 ตัวอักษรให้ครบทั้ง 2 ช่อง"
                        else "ระบบล็อกอินแบบออฟไลน์ • ไม่ต้องใช้อีเมล",
                        color = Color(0xFFD9F4FF),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    if (!setup) {
                        TextButton(onClick = { showResetConfirm = true }) {
                            Text(
                                "ลืมบัญชี? ตั้งค่าบัญชีเจ้าของกิจการใหม่",
                                color = Color(0xFF9BEAFF),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (showResetConfirm) {
            AlertDialog(
                onDismissRequest = { showResetConfirm = false },
                title = { Text("ตั้งค่าบัญชีเจ้าของกิจการใหม่") },
                text = {
                    Text("ระบบจะล้างเฉพาะบัญชีและรหัสผ่านที่บันทึกในเครื่องนี้ ข้อมูลงาน ลูกค้า ทีมช่าง และการเงินจะไม่ถูกลบ ต้องการดำเนินการต่อหรือไม่?")
                },
                confirmButton = {
                    TextButton(onClick = {
                        AuthStore.resetOwnerAccess(context)
                        username = ""; password = ""; confirm = ""; error = ""
                        setup = true
                        showResetConfirm = false
                    }) { Text("ตั้งค่าใหม่") }
                },
                dismissButton = {
                    TextButton(onClick = { showResetConfirm = false }) { Text("ยกเลิก") }
                }
            )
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
