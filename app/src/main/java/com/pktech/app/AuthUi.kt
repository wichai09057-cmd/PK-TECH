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
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var rememberLogin by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    val themes = listOf(
        listOf("น้ำเงินนีออน", 0xFF006BFF, 0xFF00143F, 0xFF05205B, 0xFF19DFFF, 0xFF39D9FF, 0xFFFFD52A, 0xFF13C92C, 0xFF08265F),
        listOf("ทองพรีเมียม", 0xFF49300A, 0xFF160D05, 0xFF241707, 0xFFFFC84A, 0xFFFFE0A0, 0xFFFFD36A, 0xFFB97812, 0xFF38220A),
        listOf("เงินไฮเทค", 0xFF31516F, 0xFF081725, 0xFF142C43, 0xFFB8D8F2, 0xFFE5F4FF, 0xFFFFD36A, 0xFF2679B9, 0xFF18334B),
        listOf("เขียวทองโซลาร์", 0xFF087A45, 0xFF032719, 0xFF063D2A, 0xFFFFD15C, 0xFF8CF5C0, 0xFFFFE17A, 0xFF13B86A, 0xFF073A27)
    )
    var themeIndex by remember { mutableIntStateOf(context.getSharedPreferences("pktech_ui", Context.MODE_PRIVATE).getInt("login_theme", 0).coerceIn(0, 3)) }
    val theme = themes[themeIndex]
    val bgTop = Color(theme[1].toLong())
    val bgBottom = Color(theme[2].toLong())
    val cardColor = Color(theme[3].toLong())
    val borderColor = Color(theme[4].toLong())
    val cyan = Color(theme[5].toLong())
    val gold = Color(theme[6].toLong())
    val buttonColor = Color(theme[7].toLong())
    val navy = Color(theme[8].toLong())
    val cardRadius = when (themeIndex) { 1 -> 22.dp; 2 -> 16.dp; 3 -> 30.dp; else -> 30.dp }
    val fieldRadius = when (themeIndex) { 1 -> 16.dp; 2 -> 12.dp; 3 -> 26.dp; else -> 26.dp }
    val buttonRadius = when (themeIndex) { 1 -> 18.dp; 2 -> 14.dp; 3 -> 38.dp; else -> 40.dp }
    val borderWidth = if (themeIndex == 3) 4.dp else 3.dp
    val bannerHeight = if (themeIndex == 2) 190.dp else 205.dp
    val fieldColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = cyan, unfocusedBorderColor = borderColor, focusedLabelColor = cyan, unfocusedLabelColor = Color(0xFF17335C), focusedTextColor = navy, unfocusedTextColor = navy, cursorColor = buttonColor, focusedContainerColor = Color(0xFFF7FBFF), unfocusedContainerColor = Color(0xFFF7FBFF))

    Box(
        Modifier.fillMaxSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(bgTop, bgBottom, Color(0xFF001020))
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
                shape = RoundedCornerShape(cardRadius),
                colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = 0.96f)),
                border = androidx.compose.foundation.BorderStroke(borderWidth, borderColor)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Solar-themed banner uses the app's bundled vector artwork.
                    Box(
                        Modifier.fillMaxWidth().height(bannerHeight)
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

                    Text("เลือกธีมหน้าล็อกอิน", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        themes.forEachIndexed { index, item ->
                            FilterChip(selected = themeIndex == index, onClick = {
                                themeIndex = index
                                context.getSharedPreferences("pktech_ui", Context.MODE_PRIVATE).edit().putInt("login_theme", index).apply()
                            }, label = { Text(item[0].toString(), maxLines = 1) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(item[4].toLong()), selectedLabelColor = Color(0xFF062044), labelColor = Color.White))
                        }
                    }
                    Text(
                        "ยินดีต้อนรับ",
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
                        "เข้าสู่ระบบจัดการงาน PK TECH",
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
                        shape = RoundedCornerShape(fieldRadius),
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
                        shape = RoundedCornerShape(fieldRadius),
                        colors = fieldColors
                    )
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
                                setup && AuthStore.createOwner(context, username, password) -> {
                                    AuthStore.current(context)?.let(onAuthenticated)
                                    ""
                                }
                                setup -> "ไม่สามารถเริ่มต้นบัญชีได้ กรุณาลองอีกครั้ง"
                                else -> {
                                    val session = AuthStore.login(context, username, password)
                                    if (session == null) "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"
                                    else { onAuthenticated(session); "" }
                                }
                            }
                        },
                        enabled = username.isNotBlank() && password.length >= 8,
                        modifier = Modifier.fillMaxWidth().height(76.dp),
                        shape = RoundedCornerShape(buttonRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonColor,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF31588E),
                            disabledContentColor = Color(0xFFB7CBE5)
                        )
                    ) {
                        Text(
                            "เข้าสู่ระบบ",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 21.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                            ),
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        "ระบบล็อกอินแบบออฟไลน์ • ไม่ต้องใช้อีเมล",
                        color = Color(0xFFD9F4FF),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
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
