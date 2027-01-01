package com.pktech.solar

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pktech.solar.data.*

private val Navy = Color(0xFF081426)
private val NavyCard = Color(0xFF11243B)
private val Teal = Color(0xFF20C7A3)
private val Gold = Color(0xFFFFC857)
private val Muted = Color(0xFF9EB1C8)
private val White = Color(0xFFF5F8FC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 20, 38)
        window.navigationBarColor = android.graphics.Color.rgb(8, 20, 38)
        setContent { PkTechTheme { PkTechApp(this) } }
    }
}

@Composable
private fun PkTechTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Teal, secondary = Gold, background = Navy,
            surface = NavyCard, onPrimary = Navy, onBackground = White,
            onSurface = White, error = Color(0xFFFF7777)
        ),
        content = content
    )
}

private class LocalAuth(context: Context) {
    private val prefs = context.getSharedPreferences("pktech_auth_v1", Context.MODE_PRIVATE)
    fun isConfigured(): Boolean = prefs.getBoolean("configured", false)
    fun username(): String = prefs.getString("username", "") ?: ""

    fun createOwner(name: String, password: CharArray): Boolean {
        if (name.isBlank() || password.size < 8 || isConfigured()) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(password, salt)
        return prefs.edit()
            .putString("username", name.trim())
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .putBoolean("configured", true)
            .apply().let { true }
    }

    fun verify(name: String, password: CharArray): Boolean {
        if (!isConfigured() || !name.trim().equals(username(), ignoreCase = true)) return false
        return try {
            val salt = Base64.decode(prefs.getString("salt", "") ?: "", Base64.NO_WRAP)
            val expected = Base64.decode(prefs.getString("hash", "") ?: "", Base64.NO_WRAP)
            val actual = derive(password, salt)
            java.security.MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) { false }
    }

    private fun derive(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
    }
}

@Composable
private fun PkTechApp(context: Context) {
    val sessionStore = remember(context) { AuthSessionStore(context) }
    var session by remember { mutableStateOf<AuthSession?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val refreshToken = withContext(Dispatchers.IO) { sessionStore.readRefreshToken() }
        if (!refreshToken.isNullOrBlank()) {
            val restored = runCatching {
                withContext(Dispatchers.IO) { SupabaseAuth.refreshSession(refreshToken) }
            }.getOrNull()
            if (restored != null) {
                withContext(Dispatchers.IO) {
                    if (sessionStore.readUserId() != restored.userId) {
                        val dao = PkTechDatabase.get(context).dao()
                        dao.clearSyncOutbox()
                        dao.clearSyncMetadata()
                        dao.clearWorkLogs()
                        dao.clearFinanceEntries()
                        dao.clearJobs()
                        dao.clearTechnicians()
                        dao.clearCustomers()
                    }
                    sessionStore.save(restored)
                }
                session = restored
            } else {
                withContext(Dispatchers.IO) { sessionStore.clear() }
            }
        }
        restoring = false
    }

    when {
        restoring -> AuthBackdrop {
            BrandMark()
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = Teal)
            Text("กำลังตรวจสอบเซสชันที่ปลอดภัย...", color = Muted, fontSize = 13.sp)
        }
        session == null -> LoginScreen(
            onLogin = { identifier, password, useEmail ->
                val result = withContext(Dispatchers.IO) {
                    if (useEmail) SupabaseAuth.signInWithEmail(identifier, password)
                    else SupabaseAuth.signInWithPhone(identifier, password)
                }
                withContext(Dispatchers.IO) {
                    if (sessionStore.readUserId() != result.userId) {
                        val dao = PkTechDatabase.get(context).dao()
                        dao.clearSyncOutbox()
                        dao.clearSyncMetadata()
                        dao.clearWorkLogs()
                        dao.clearFinanceEntries()
                        dao.clearJobs()
                        dao.clearTechnicians()
                        dao.clearCustomers()
                    }
                    sessionStore.save(result)
                }
                session = result
            },
            onRegister = { identifier, password, useEmail, fullName, inviteCode ->
                withContext(Dispatchers.IO) {
                    if (useEmail) SupabaseAuth.registerWithEmail(identifier, password, fullName, inviteCode)
                    else SupabaseAuth.registerWithPhone(identifier, password, fullName, inviteCode)
                }
            }
        )
        selected != null -> DetailScreen(selected!!, context, session!!, onBack = { selected = null })
        else -> DashboardScreen(
            context = context,
            username = session!!.displayName,
            role = session!!.role,
            onOpen = { selected = it },
            onLogout = {
                session = null
                selected = null
                sessionStore.clear()
            }
        )
    }
}

@Composable
private fun BrandMark() {
    Box(
        Modifier.size(82.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF25D6B0), Color(0xFF087E89), Color(0xFF123B59))))
            .border(1.dp, Color(0xFF65E6D0), RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Default.WbSunny, null, tint = Gold, modifier = Modifier.size(18.dp))
                Text("PK", color = White, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            }
            Text("TECH", color = White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
        }
    }
}

@Composable
private fun OwnerSetupScreen(onCreate: (String, CharArray) -> Boolean) {
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AuthBackdrop {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Color(0xF2112035)).border(1.dp, Color(0xFF29435B), RoundedCornerShape(28.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BrandMark()
            Text("ตั้งค่าระบบครั้งแรก", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("สร้างบัญชีเจ้าของกิจการ", color = White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("บัญชีนี้ใช้ดูแลระบบและจัดการข้อมูล PK TECH บนอุปกรณ์นี้", color = Muted, fontSize = 14.sp)
            AuthField(name, { name = it }, "ชื่อผู้ใช้", Icons.Default.Person)
            AuthField(password, { password = it }, "รหัสผ่าน (อย่างน้อย 8 ตัว)", Icons.Default.Lock, visible) {
                visible = !visible
            }
            AuthField(confirm, { confirm = it }, "ยืนยันรหัสผ่าน", Icons.Default.VerifiedUser, visible)
            if (error.isNotBlank()) Text(error, color = Color(0xFFFF8585), fontSize = 13.sp)
            Button(
                onClick = {
                    error = when {
                        name.isBlank() -> "กรุณากำหนดชื่อผู้ใช้"
                        password.length < 8 -> "รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร"
                        password != confirm -> "รหัสผ่านทั้งสองช่องไม่ตรงกัน"
                        else -> if (onCreate(name, password.toCharArray())) "" else "ไม่สามารถสร้างบัญชีได้"
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(15.dp)
            ) { Text("สร้างบัญชีและเริ่มใช้งาน", fontWeight = FontWeight.Bold) }
            Text("ไม่ต้องใช้อีเมล • บัญชีเริ่มต้นมีสิทธิ์เจ้าของกิจการ", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun LoginScreen(
    onLogin: suspend (String, String, Boolean) -> Unit,
    onRegister: suspend (String, String, Boolean, String, String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    AuthBackdrop {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark()
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "PK TECH",
            color = White,
            fontSize = 29.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 3.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Text(
            "SOLAR ENERGY  •  ELECTRICAL  •  AFTERCARE",
            color = Teal,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF122A40),
            shape = RoundedCornerShape(26.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF31516A))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x3320C7A3)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = Teal,
                            modifier = Modifier.padding(10.dp).size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("เข้าสู่ระบบ", color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("ยินดีต้อนรับกลับสู่พื้นที่ทำงานของคุณ", color = Muted, fontSize = 11.sp)
                    }
                }

                AuthField(
                    username,
                    { username = it; error = "" },
                    "ชื่อผู้ใช้ (Username)",
                    Icons.Default.Person
                )
                AuthField(
                    password,
                    { password = it; error = "" },
                    "รหัสผ่าน",
                    Icons.Default.Lock,
                    visible
                ) { visible = !visible }

                if (error.isNotBlank()) {
                    Surface(
                        color = Color(0x332F111B),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF8D4654))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFFF8585), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(error, color = Color(0xFFFFA0A0), fontSize = 12.sp)
                        }
                    }
                }

                Button(
                    enabled = !loading,
                    onClick = {
                        when {
                            username.isBlank() -> error = "กรุณากรอกชื่อผู้ใช้"
                            password.isBlank() -> error = "กรุณากรอกรหัสผ่าน"
                            else -> {
                                loading = true
                                error = ""
                                scope.launch {
                                    try {
                                        onLogin(username.trim(), password, true)
                                    } catch (e: Exception) {
                                        error = e.message ?: "เข้าสู่ระบบไม่สำเร็จ กรุณาลองอีกครั้ง"
                                    } finally {
                                        loading = false
                                        password = ""
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(55.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Teal,
                        contentColor = Navy,
                        disabledContainerColor = Color(0xFF287E72)
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(21.dp), color = Navy, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Login, null)
                        Spacer(Modifier.width(9.dp))
                        Text("เข้าสู่ระบบอย่างปลอดภัย", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Shield, null, tint = Teal, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ระบบรักษาความปลอดภัยสำหรับสมาชิก PK TECH", color = Muted, fontSize = 10.sp)
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF0C1D30),
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF294158))
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SupportAgent, null, tint = Teal, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ต้องการความช่วยเหลือ?", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Text("บัญชีเข้าใช้งานสร้างและกำหนดโดยเจ้าของกิจการ", color = Muted, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Call, null, tint = Teal, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:0648451388")))
                    }) {
                        Text("064-845-1388", color = White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("LINE ID: 0648451388", color = Muted, fontSize = 11.sp)
                }
            }
        }

        Text(
            "PK TECH  •  PROFESSIONAL SERVICE",
            color = Color(0xFF66829A),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun AuthBackdrop(content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF071323), Color(0xFF0C2740), Color(0xFF071323)))
        ).padding(horizontal = 22.dp).systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    passwordVisible: Boolean = false,
    onVisibilityToggle: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = Muted) },
        trailingIcon = if (onVisibilityToggle != null) ({
            IconButton(onClick = onVisibilityToggle) {
                Icon(if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null)
            }
        }) else null,
        visualTransformation = if (label.contains("รหัสผ่าน") && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = if (label.contains("รหัสผ่าน") || label.contains("ยืนยัน")) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Teal, unfocusedBorderColor = Color(0xFF38516B),
            focusedLabelColor = Teal, cursorColor = Teal
        )
    )
}

private data class MenuItem(val title: String, val subtitle: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
private fun DashboardScreen(
    context: Context,
    username: String,
    role: String,
    onOpen: (String) -> Unit,
    onLogout: () -> Unit
) {
    var menuQuery by remember { mutableStateOf("") }
    val allItems = listOf(
        MenuItem("งานติดตั้ง", "สร้างและติดตามใบงาน", Icons.Default.Assignment),
        MenuItem("ประเมินราคา", "คำนวณราคาโครงการ", Icons.Default.Calculate),
        MenuItem("ลูกค้า", "ข้อมูลและช่องทางติดต่อ", Icons.Default.People),
        MenuItem("ทีมช่าง", "จัดการสมาชิกและสิทธิ์", Icons.Default.Groups),
        MenuItem("รายรับ–รายจ่าย", "บัญชีและกระแสเงินสด", Icons.Default.AccountBalanceWallet),
        MenuItem("ค่าแรงและเวลาทำงาน", "วันทำงาน วันหยุด และการจ่าย", Icons.Default.Schedule),
        MenuItem("รายงาน", "สรุปผลการดำเนินงาน", Icons.Default.Analytics),
        MenuItem("ตั้งค่าระบบ", "ความปลอดภัยและข้อมูล", Icons.Default.Settings)
    )
    val roleItems = when (role) {
        "OWNER" -> allItems
        "LEAD" -> allItems.filter { it.title != "รายรับ–รายจ่าย" && it.title != "ตั้งค่าระบบ" && it.title != "ทีมช่าง" && it.title != "ค่าแรงและเวลาทำงาน" }
        else -> allItems.filter { it.title == "งานติดตั้ง" }
    }
    val items = roleItems.filter {
        menuQuery.isBlank() || it.title.contains(menuQuery.trim(), ignoreCase = true) ||
            it.subtitle.contains(menuQuery.trim(), ignoreCase = true)
    }
    val roleLabel = when (role) {
        "OWNER" -> "เจ้าของกิจการ"
        "LEAD" -> "หัวหน้าช่าง"
        else -> "ช่างติดตั้ง"
    }

    Column(
        Modifier.fillMaxSize().background(Navy).systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BrandMark()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("PK TECH", color = White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text("SOLAR & ELECTRICAL WORKSPACE", color = Muted, fontSize = 8.sp, letterSpacing = 1.2.sp)
            }
            IconButton(onClick = { UpdateManager.check(context) }, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(NavyCard)) {
                Icon(Icons.Default.SystemUpdate, "ตรวจสอบอัปเดต", tint = Teal)
            }
            Spacer(Modifier.width(5.dp))
            IconButton(onClick = onLogout, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(NavyCard)) {
                Icon(Icons.Default.Logout, "ออกจากระบบ", tint = White)
            }
        }

        Spacer(Modifier.height(20.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF126D68), Color(0xFF123B5A), Color(0xFF172C49))))
                .border(1.dp, Color(0xFF286B70), RoundedCornerShape(26.dp)).padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0x3320C7A3), shape = RoundedCornerShape(50)) {
                    Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, null, tint = Color(0xFF8FF0D9), modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(roleLabel, color = Color(0xFF8FF0D9), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.WbSunny, null, tint = Gold, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(17.dp))
            Text("สวัสดี", color = Color(0xFFD1E8E8), fontSize = 13.sp)
            Text(username.ifBlank { "ผู้ใช้งาน PK TECH" }, color = White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Spacer(Modifier.height(7.dp))
            Text("พร้อมจัดการงานของคุณแล้ว", color = Color(0xFFD1E8E8), fontSize = 13.sp)
            Spacer(Modifier.height(17.dp))
            Divider(color = Color(0x5575CFC3))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Workspaces, null, tint = Teal, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("พื้นที่ทำงาน PK TECH", color = White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text("${roleItems.size} เมนูที่เข้าถึงได้", color = Color(0xFFB5D7D8), fontSize = 10.sp)
            }
        }

        Spacer(Modifier.height(23.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("เมนูหลัก", color = White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("เลือกฟังก์ชันที่ต้องการใช้งาน", color = Muted, fontSize = 11.sp)
            }
            Surface(color = Color(0x2620C7A3), shape = RoundedCornerShape(50)) {
                Text("${items.size} / ${roleItems.size}", color = Teal, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = menuQuery,
            onValueChange = { menuQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("ค้นหาเมนู เช่น ลูกค้า, ใบงาน, ค่าแรง", color = Muted, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Teal) },
            trailingIcon = {
                if (menuQuery.isNotBlank()) IconButton(onClick = { menuQuery = "" }) {
                    Icon(Icons.Default.Close, "ล้างคำค้น", tint = Muted)
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Teal, unfocusedBorderColor = Color(0xFF29445D),
                focusedTextColor = White, unfocusedTextColor = White, cursorColor = Teal
            )
        )
        Spacer(Modifier.height(14.dp))
        if (items.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(NavyCard).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.SearchOff, null, tint = Muted, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(8.dp))
                Text("ไม่พบเมนูที่ค้นหา", color = White, fontWeight = FontWeight.Bold)
                Text("ลองค้นหาด้วยคำอื่น", color = Muted, fontSize = 11.sp)
            }
        } else {
            items.chunked(2).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    rowItems.forEach { item ->
                        Column(
                            Modifier.weight(1f).padding(bottom = 11.dp).heightIn(min = 142.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF172F49), Color(0xFF102238))))
                                .border(1.dp, Color(0xFF2B465F), RoundedCornerShape(20.dp))
                                .clickable { onOpen(item.title) }.padding(15.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x2620C7A3)), contentAlignment = Alignment.Center) {
                                    Icon(item.icon, null, tint = Teal, modifier = Modifier.size(24.dp))
                                }
                                Icon(Icons.Default.ArrowOutward, null, tint = Color(0xFF7893A9), modifier = Modifier.size(17.dp))
                            }
                            Column {
                                Text(item.title, color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2)
                                Spacer(Modifier.height(5.dp))
                                Text(item.subtitle, color = Muted, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2)
                            }
                        }
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Shield, null, tint = Teal, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("PK TECH • PROFESSIONAL WORKSPACE", color = Color(0xFF71869D), fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun DetailScreen(title: String, context: Context, session: AuthSession, onBack: () -> Unit) {
    val dao = remember { PkTechDatabase.get(context).dao() }
    val syncEngine = remember(session) { OfflineSyncEngine(dao, session) }
    val scope = rememberCoroutineScope()
    val pendingSync by dao.observePendingSyncCount().collectAsState(initial = 0)
    val customers by dao.observeCustomers().collectAsState(initial = emptyList())
    val techs by dao.observeTechnicians().collectAsState(initial = emptyList())
    val jobs by dao.observeJobs().collectAsState(initial = emptyList())
    val entries by dao.observeFinanceEntries().collectAsState(initial = emptyList())
    val logs by dao.observeWorkLogs().collectAsState(initial = emptyList())
    var form by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var editingTech by remember { mutableStateOf<TechnicianEntity?>(null) }
    var editingJob by remember { mutableStateOf<JobEntity?>(null) }
    var editingFinance by remember { mutableStateOf<FinanceEntryEntity?>(null) }
    var editingLog by remember { mutableStateOf<WorkLogEntity?>(null) }
    var values by remember { mutableStateOf(List(6) { "" }) }
    var message by remember { mutableStateOf("") }
    var inviteNotice by remember { mutableStateOf("") }
    var teamUsername by remember { mutableStateOf("") }
    var teamPassword by remember { mutableStateOf("") }
    var normalDayChecked by remember { mutableStateOf(true) }
    var holidayDayChecked by remember { mutableStateOf(false) }
    val customerMode = title == "ลูกค้า"
    val techMode = title == "ทีมช่าง"
    val jobMode = title == "งานติดตั้ง"
    val financeMode = title == "รายรับ–รายจ่าย"
    val wageMode = title == "ค่าแรงและเวลาทำงาน"
    val pricingMode = title == "ประเมินราคา"
    val reportMode = title == "รายงาน"
    val settingsMode = title == "ตั้งค่าระบบ"
    var technicianMenuExpanded by remember { mutableStateOf(false) }
    val supported = customerMode || techMode || jobMode || financeMode || wageMode || pricingMode || reportMode || settingsMode
    val labels = when {
        customerMode -> listOf("ชื่อลูกค้า","เบอร์โทร","ที่อยู่หน้างาน","หมายเหตุ")
        techMode -> listOf("ชื่อช่าง","เบอร์โทร","LINE ID","ตำแหน่ง","ค่าแรงต่อวัน (บาท)")
        jobMode -> listOf("ชื่อลูกค้า/ชื่องาน","เบอร์โทร","สถานที่ติดตั้ง","รายละเอียด","ราคาประเมิน (บาท)")
        financeMode -> listOf("หมวดรายการ","จำนวนเงิน (บาท)","ประเภทรายการ: รายรับ/รายจ่าย","รายละเอียด")
        wageMode -> listOf("เลือกทีมช่างจากรายชื่อ","ค่าแรงต่อวัน (บาท)","วันที่ทำงาน (YYYY-MM-DD)","จำนวนวันปกติ","จำนวนวันหยุด","เงินเพิ่ม (บาท)","เบิกเงินวันนี้ (บาท)","เวลาเข้า (HH:mm)","เวลาออก (HH:mm)")
        pricingMode -> listOf("จำนวนแผง (แผง)","ราคาต่อแผง (บาท)","อินเวอร์เตอร์และอุปกรณ์ (บาท)","ค่าแรงติดตั้ง (บาท)","ค่าเดินทาง/อื่น ๆ (บาท)")
        else -> emptyList()
    }
    fun amount(v: String) = ((v.toDoubleOrNull() ?: 0.0) * 100).toLong()
    LaunchedEffect(session.userId, title) {
        if (techMode || wageMode) {
            val result = withContext(Dispatchers.IO) { runCatching { syncEngine.pullRemote() } }
            result.exceptionOrNull()?.let { message = it.message ?: "ดึงข้อมูลทีมช่างไม่สำเร็จ" }
        }
    }
    Column(Modifier.fillMaxSize().background(Navy).systemBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick=onBack, modifier=Modifier.clip(RoundedCornerShape(13.dp)).background(NavyCard)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=White)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title,color=White,fontSize=20.sp,fontWeight=FontWeight.ExtraBold)
                Text("PK TECH WORKSPACE",color=Muted,fontSize=8.sp,letterSpacing=1.2.sp)
            }
            Surface(color=Color(0x2620C7A3),shape=RoundedCornerShape(13.dp),onClick={
                scope.launch(Dispatchers.IO) {
                    val result = syncEngine.pushPending()
                    val pull = runCatching { syncEngine.pullRemote() }
                    withContext(Dispatchers.Main) {
                        message = result.lastError
                            ?: pull.exceptionOrNull()?.message
                            ?: "ซิงก์สำเร็จ ส่ง ${result.uploaded} • รับ ${pull.getOrDefault(0)} รายการ • ค้าง ${result.remaining}"
                    }
                }
            }) {
                Row(Modifier.padding(horizontal=11.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Default.Sync,null,tint=Teal,modifier=Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("$pendingSync",color=Teal,fontWeight=FontWeight.Bold,fontSize=12.sp)
                }
            }
        }
        if (!supported) {
            Text("เมนูนี้ยังไม่เปิดใช้งาน",color=Muted)
        } else {
            if(customerMode || (techMode && session.role == "OWNER") || jobMode || financeMode || (wageMode && session.role == "OWNER")) {
                Button(onClick={ editingCustomer=null; editingTech=null; editingJob=null; editingFinance=null; editingLog=null; values=List(9){""}; normalDayChecked=true; holidayDayChecked=false; message=""; form=true },modifier=Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add,null); Spacer(Modifier.width(8.dp)); Text("เพิ่มข้อมูล")
                }
            }
            if (inviteNotice.isNotBlank()) Text(inviteNotice, color=Gold, fontSize=12.sp)
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(customerMode) customers.forEach { x ->
                    DataCard(x.name,"โทร "+x.phone+"\n"+x.address,{ editingCustomer=x; editingTech=null; editingJob=null; editingFinance=null; values=listOf(x.name,x.phone,x.address,x.notes,"","");form=true }, phone=x.phone, context=context) { scope.launch { syncEngine.enqueueDelete("customers",x.id); dao.deleteCustomer(x) } }
                }
                if(techMode && session.role == "OWNER") techs.forEach { x ->
                    DataCard(x.name,"รหัส "+x.technicianCode+" • โทร "+x.phone+" • LINE "+x.lineId+" • ค่าแรง "+(x.dailyWageSatang/100)+" บาท/วัน",{ editingTech=x; editingCustomer=null; editingJob=null; editingFinance=null; values=listOf(x.name,x.phone,x.lineId,x.role,(x.dailyWageSatang/100).toString(),"","","","");form=true }, phone=x.phone, lineId=x.lineId, context=context) { scope.launch { dao.deactivateTechnician(x.id); syncEngine.enqueueUpsert("technicians",x.id,org.json.JSONObject().put("full_name",x.name).put("phone",x.phone).put("line_id",x.lineId).put("role",if(x.role.uppercase().contains("LEAD") || x.role.uppercase().contains("SUPERVISOR")) "SUPERVISOR" else "TECHNICIAN").put("daily_wage_satang",x.dailyWageSatang).put("is_active",false)) } }
                }
                if(jobMode) jobs.forEach { x ->
                    DataCard(x.customerName,x.siteAddress+"\n"+x.description+" • "+x.status,{ editingJob=x; editingCustomer=null; editingTech=null; editingFinance=null; values=listOf(x.customerName,x.customerPhone,x.siteAddress,x.description,(x.quotedAmountSatang/100).toString(),"");form=true }, phone=x.customerPhone, context=context) { scope.launch { if(session.role=="TECHNICIAN") { message="ช่างติดตั้งไม่สามารถยกเลิกใบงานได้" } else { dao.updateJobStatus(x.id,"CANCELLED"); syncEngine.enqueueUpsert("jobs",x.id,org.json.JSONObject().put("job_code",x.jobCode.ifBlank{"JOB-"+x.id}).put("customer_name",x.customerName).put("customer_phone",x.customerPhone).put("site_address",x.siteAddress).put("job_type",x.jobType).put("description",x.description).put("quoted_amount_satang",x.quotedAmountSatang).put("status","CANCELLED")) } } }
                }
                if(financeMode) entries.forEach { x ->
                    DataCard((if(x.kind=="INCOME") "รายรับ " else "รายจ่าย ")+x.category,x.description+" • "+(x.amountSatang/100)+" บาท",{ editingFinance=x; editingCustomer=null; editingTech=null; editingJob=null; values=listOf(x.category,(x.amountSatang/100).toString(),if(x.kind=="EXPENSE") "รายจ่าย" else "รายรับ",x.description,"","");form=true }) { scope.launch { syncEngine.enqueueDelete("finance_entries",x.id); dao.deleteFinanceEntry(x) } }
                }
                if(wageMode) {
                    WageCalendar(
                        logs=logs, technicians=techs,
                        onAddDate={ date, tech ->
                            editingCustomer=null; editingTech=null; editingJob=null; editingFinance=null; editingLog=null
                            values=List(9){""}.toMutableList().also { it[0]=tech.technicianCode; it[1]=(tech.dailyWageSatang/100.0).toString(); it[2]=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(java.util.Date(date)) }
                            normalDayChecked=true; holidayDayChecked=false; message=""; form=true
                        },
                        onEditLog={ x ->
                            editingLog=x
                            values=listOf(techs.firstOrNull { it.id==x.technicianId }?.technicianCode ?: "",(x.wagePerDaySatang/100.0).toString(),java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(java.util.Date(x.workDate)),x.normalDays.toString(),x.holidayDays.toString(),(x.additionalPaySatang/100.0).toString(),(x.advanceSatang/100.0).toString(),x.clockIn,x.clockOut)
                            normalDayChecked=x.normalDays>0; holidayDayChecked=x.holidayDays>0; form=true
                        },
                        onDeleteLog={ x -> scope.launch {
                            syncEngine.enqueueDelete("work_logs", x.id)
                            dao.deleteWorkLog(x)
                        } },
                        onTogglePaid={ x -> scope.launch {
                            dao.setWorkLogPaid(x.id,!x.paid)
                            val techMap=dao.findSyncMetadata("technicians",x.technicianId)
                            if(techMap?.cloudId!=null) syncEngine.enqueueUpsert("work_logs",x.id,org.json.JSONObject().put("technician_id",techMap.cloudId).put("work_date",java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(java.util.Date(x.workDate))).put("normal_days",x.normalDays).put("holiday_days",x.holidayDays).put("wage_per_day_satang",x.wagePerDaySatang).put("additional_pay_satang",x.additionalPaySatang).put("advance_satang",x.advanceSatang).put("is_present",x.isPresent).put("clock_in",x.clockIn).put("clock_out",x.clockOut).put("paid",!x.paid).put("notes",x.notes).put("created_by",session.userId))
                        } }
                    )
                }
            }
            if(financeMode) {
                val inc=entries.filter{it.kind=="INCOME"}.sumOf{it.amountSatang}/100
                val exp=entries.filter{it.kind=="EXPENSE"}.sumOf{it.amountSatang}/100
                Text("รายรับ "+inc+" บาท | รายจ่าย "+exp+" บาท | คงเหลือ "+(inc-exp)+" บาท",color=Teal)
            }
            if(reportMode) {
                val income=entries.filter{it.kind=="INCOME"}.sumOf{it.amountSatang}
                val expense=entries.filter{it.kind=="EXPENSE"}.sumOf{it.amountSatang}
                val unpaid=logs.filter{!it.paid}.sumOf{maxOf(0L,(it.normalDays*it.wagePerDaySatang).toLong()+(it.holidayDays*it.wagePerDaySatang).toLong()+it.additionalPaySatang-it.advanceSatang)}
                ReportLine("จำนวนลูกค้า",customers.size.toString()+" ราย")
                ReportLine("ทีมช่างที่ใช้งาน",techs.size.toString()+" คน")
                ReportLine("ใบงานทั้งหมด",jobs.size.toString()+" งาน")
                ReportLine("รายรับสะสม",money(income)+" บาท")
                ReportLine("รายจ่ายสะสม",money(expense)+" บาท")
                ReportLine("ยอดคงเหลือ",money(income-expense)+" บาท")
                ReportLine("ค่าแรงค้างจ่าย",money(unpaid)+" บาท")
            }
            if(settingsMode) {
                ReportLine("ฐานข้อมูล","จัดเก็บในเครื่อง (Room)")
                ReportLine("การทำงาน","ออฟไลน์")
                ReportLine("บัญชีผู้ใช้","เจ้าของกิจการ")
                Text("ระบบบันทึกออฟไลน์และคิวส่งข้อมูลขึ้นคลาวด์เปิดใช้แล้ว • การดึงข้อมูลจากอุปกรณ์อื่นยังอยู่ระหว่างพัฒนา",color=Gold,fontSize=12.sp)
            }
            if(pricingMode) {
                Text("คำนวณจากจำนวนแผง ต้นทุนอุปกรณ์ ค่าแรง และค่าใช้จ่ายอื่น",color=Muted)
                Button(onClick={ editingCustomer=null; editingTech=null; editingJob=null; editingFinance=null; editingLog=null; values=List(6){""}; message=""; form=true },modifier=Modifier.fillMaxWidth()) { Text("เปิดเครื่องคำนวณราคา") }
            }
        }
    }
    if(form) AlertDialog(
        onDismissRequest={form=false},
        title={Text((if(editingCustomer!=null || editingTech!=null || editingJob!=null || editingFinance!=null || editingLog!=null) "แก้ไขข้อมูล" else "เพิ่มข้อมูล")+title)},
        text={ Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            labels.forEachIndexed { i,label ->
                if (wageMode && i == 0) {
                    Box {
                        OutlinedTextField(
                            value = values.getOrElse(0) { "" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(label) },
                            placeholder = { Text("แตะเพื่อเลือกช่าง") },
                            trailingIcon = {
                                IconButton(onClick = { technicianMenuExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().clickable { technicianMenuExpanded = true },
                            singleLine = true
                        )
                        DropdownMenu(
                            expanded = technicianMenuExpanded,
                            onDismissRequest = { technicianMenuExpanded = false }
                        ) {
                            techs.filter { it.isActive }.sortedBy { it.name }.forEach { tech ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(tech.name, fontWeight = FontWeight.SemiBold)
                                            Text("รหัส " + tech.technicianCode + " • " + money(tech.dailyWageSatang) + " บาท/วัน", color = Muted, fontSize = 11.sp)
                                        }
                                    },
                                    onClick = {
                                        values = values.toMutableList().also {
                                            it[0] = tech.technicianCode
                                            it[1] = (tech.dailyWageSatang / 100.0).toString()
                                        }
                                        technicianMenuExpanded = false
                                        message = ""
                                    }
                                )
                            }
                            if (techs.none { it.isActive }) {
                                DropdownMenuItem(text = { Text("ยังไม่มีทีมช่าง กรุณาซิงก์หรือเพิ่มทีมช่างก่อน") }, onClick = { technicianMenuExpanded = false }, enabled = false)
                            }
                        }
                    }
                } else if (wageMode && (i == 3 || i == 4)) {
                    if (i == 3) {
                        Text("เลือกประเภทวัน",color=White,fontSize=13.sp)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Checkbox(checked=normalDayChecked,onCheckedChange={ checked ->
                                normalDayChecked=checked
                                if(checked) holidayDayChecked=false
                            })
                            Text("วันทำงาน",color=White,fontSize=13.sp)
                            Spacer(Modifier.width(18.dp))
                            Checkbox(checked=holidayDayChecked,onCheckedChange={ checked ->
                                holidayDayChecked=checked
                                if(checked) normalDayChecked=false
                            })
                            Text("วันหยุด",color=White,fontSize=13.sp)
                        }
                    }
                } else {
                    OutlinedTextField(value=values.getOrElse(i){""},onValueChange={v->values=values.toMutableList().also{it[i]=v}},label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true)
                }
            }
            if (techMode && editingTech == null) {
                OutlinedTextField(
                    value = teamUsername,
                    onValueChange = { teamUsername = it.trim().lowercase() },
                    label = { Text("Username สำหรับเข้าระบบ") },
                    supportingText = { Text("4–30 ตัวอักษร: a-z, 0-9, จุด, _ หรือ -") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = teamPassword,
                    onValueChange = { teamPassword = it.filter { ch -> ch in '0'..'9' }.take(8) },
                    label = { Text("Password สำหรับเข้าระบบ (ตัวเลข 6-8 หลัก)") },
                    supportingText = { Text("ใช้ตัวเลข 0-9 เท่านั้น จำนวน 6-8 หลัก") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            }
            if(message.isNotBlank()) Text(message,color=Color(0xFFFF7777))
        }},
        confirmButton={ TextButton(onClick={
            scope.launch {
                try {
                    when {
                        customerMode -> { if(values[0].isBlank()) { message="กรุณากรอกชื่อลูกค้า"; return@launch }; val old=editingCustomer; val item=CustomerEntity(id=old?.id?:0,name=values[0],phone=values[1],address=values[2],notes=values[3],createdAt=old?.createdAt?:System.currentTimeMillis()); val id=dao.saveCustomer(item); syncEngine.enqueueUpsert("customers",id,org.json.JSONObject().put("name",item.name).put("phone",item.phone).put("address",item.address).put("notes",item.notes)) }
                        techMode -> { if(session.role!="OWNER") { message="เฉพาะเจ้าของกิจการเท่านั้นที่เพิ่มทีมงานได้"; return@launch }; if(values[0].isBlank()) { message="กรุณากรอกชื่อช่าง"; return@launch }; val old=editingTech; if(old==null) { if(!teamUsername.matches(Regex("^[a-z0-9][a-z0-9._-]{3,29}$")) || !teamPassword.matches(Regex("^[0-9]{6,8}$"))) { message="Username ต้องมี 4-30 ตัว และ Password ตัวเลข 6-8 หลัก"; return@launch }; val invite=withContext(Dispatchers.IO) { SupabaseAuth.createTeamAccount(values[0],values[1],values[2],if(values[3].uppercase().contains("LEAD") || values[3].uppercase().contains("SUPERVISOR")) "lead" else "technician",amount(values[4]),teamUsername,teamPassword,session.accessToken) }; inviteNotice="สร้างบัญชี ${teamUsername.trim()} สำเร็จ • รหัสทีม ${invite.optString("technician_code")}"; teamUsername=""; teamPassword=""; runCatching { withContext(Dispatchers.IO) { syncEngine.pullRemote() } } } else { val item=old.copy(name=values[0],phone=values[1],lineId=values[2],role=values[3],dailyWageSatang=amount(values[4]),isActive=true); dao.updateTechnician(item); syncEngine.enqueueUpsert("technicians",item.id,org.json.JSONObject().put("full_name",item.name).put("technician_code",item.technicianCode).put("phone",item.phone).put("line_id",item.lineId).put("role",if(item.role.uppercase().contains("LEAD") || item.role.uppercase().contains("SUPERVISOR")) "SUPERVISOR" else "TECHNICIAN").put("daily_wage_satang",item.dailyWageSatang).put("is_active",true)) } }
                        jobMode -> { if(values[0].isBlank()) { message="กรุณากรอกชื่องาน"; return@launch }; val old=editingJob; val item=JobEntity(id=old?.id?:0,jobCode=old?.jobCode?:"",customerName=values[0],customerPhone=values[1],siteAddress=values[2],description=values[3],quotedAmountSatang=amount(values[4]),status=old?.status?:"PENDING",createdAt=old?.createdAt?:System.currentTimeMillis()); val id=dao.saveJob(item); syncEngine.enqueueUpsert("jobs",id,org.json.JSONObject().put("job_code",item.jobCode.ifBlank{"JOB-"+id}).put("customer_name",item.customerName).put("customer_phone",item.customerPhone).put("site_address",item.siteAddress).put("job_type",item.jobType).put("description",item.description).put("quoted_amount_satang",item.quotedAmountSatang).put("status",item.status)) }
                        financeMode -> { if(values[0].isBlank() || amount(values[1])<=0) { message="กรอกหมวดและยอดเงินให้ถูกต้อง"; return@launch }; val old=editingFinance; val item=FinanceEntryEntity(id=old?.id?:0,kind=if(values[2].contains("รายจ่าย")) "EXPENSE" else "INCOME",category=values[0],description=values[3],amountSatang=amount(values[1]),entryDate=old?.entryDate?:System.currentTimeMillis(),createdAt=old?.createdAt?:System.currentTimeMillis()); val id=if(old==null) dao.addFinanceEntry(item) else { dao.updateFinanceEntry(item); old.id }; syncEngine.enqueueUpsert("finance_entries",id,org.json.JSONObject().put("kind",item.kind).put("category",item.category).put("description",item.description).put("amount_satang",item.amountSatang).put("entry_date",java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX",java.util.Locale.US).format(java.util.Date(item.entryDate)))) }
                        wageMode -> { val tech=techs.firstOrNull{it.technicianCode.equals(values[0].trim(),true)}; if(tech==null || amount(values[1])<=0) { message="กรอกรหัสทีมงานช่างที่มีอยู่และค่าแรงให้ถูกต้อง"; return@launch }; val id=tech.id; val old=editingLog; val parsedDate=runCatching{java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).apply{isLenient=false}.parse(values[2])?.time}.getOrNull(); if(parsedDate==null){message="วันที่ต้องอยู่ในรูปแบบ YYYY-MM-DD";return@launch}; val item=WorkLogEntity(id=old?.id?:0,technicianId=id,workDate=parsedDate,isPresent=normalDayChecked || holidayDayChecked,clockIn=values[7],clockOut=values[8],advanceSatang=amount(values[6]),wagePerDaySatang=amount(values[1]),normalDays=if(normalDayChecked) 1.0 else 0.0,holidayDays=if(holidayDayChecked) 1.0 else 0.0,additionalPaySatang=amount(values[5]),paid=old?.paid?:false); val techMap=dao.findSyncMetadata("technicians",id); if(techMap?.cloudId==null) { if(old==null) dao.addWorkLog(item) else dao.updateWorkLog(item); message="บันทึกในเครื่องแล้ว แต่ต้องซิงก์ทีมช่างก่อนส่งค่าแรงออนไลน์"; return@launch }; val logId=if(old==null) dao.addWorkLog(item) else { dao.updateWorkLog(item); old.id }; syncEngine.enqueueUpsert("work_logs",logId,org.json.JSONObject().put("technician_id",techMap.cloudId).put("work_date",java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(java.util.Date(item.workDate))).put("normal_days",item.normalDays).put("holiday_days",item.holidayDays).put("wage_per_day_satang",item.wagePerDaySatang).put("additional_pay_satang",item.additionalPaySatang).put("advance_satang",item.advanceSatang).put("is_present",item.isPresent).put("clock_in",item.clockIn).put("clock_out",item.clockOut).put("paid",item.paid).put("notes",item.notes).put("created_by",session.userId)) }
                        pricingMode -> { val panels=values[0].toDoubleOrNull()?:0.0; val perPanel=amount(values[1]); val extras=amount(values[2])+amount(values[3])+amount(values[4]); if(panels<=0 || perPanel<0) { message="กรอกจำนวนแผงและราคาให้ถูกต้อง"; return@launch }; message="ราคารวมประมาณ "+money((panels*perPanel).toLong()+extras)+" บาท"; return@launch }
                    }
                    form=false
                } catch(e:Exception) { message=e.message ?: "บันทึกไม่สำเร็จ" }
            }
        }) { Text("บันทึก") } },
        dismissButton={ TextButton(onClick={form=false}) { Text("ยกเลิก") } }
    )
}


@Composable
private fun WageCalendar(
    logs: List<WorkLogEntity>,
    technicians: List<TechnicianEntity>,
    onAddDate: (Long, TechnicianEntity) -> Unit,
    onEditLog: (WorkLogEntity) -> Unit,
    onDeleteLog: (WorkLogEntity) -> Unit,
    onTogglePaid: (WorkLogEntity) -> Unit
) {
    val locale = java.util.Locale("th", "TH")
    var monthOffset by remember { mutableIntStateOf(0) }
    val month = remember(monthOffset) {
        java.util.Calendar.getInstance().apply { set(java.util.Calendar.DAY_OF_MONTH,1); add(java.util.Calendar.MONTH,monthOffset) }
    }
    val year=month.get(java.util.Calendar.YEAR)
    val monthIndex=month.get(java.util.Calendar.MONTH)
    val daysInMonth=month.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    fun dateAt(day:Int)=java.util.Calendar.getInstance().apply {
        set(year,monthIndex,day,0,0,0); set(java.util.Calendar.MILLISECOND,0)
    }.timeInMillis
    fun sameMonthDay(time:Long, day:Int):Boolean {
        val cal=java.util.Calendar.getInstance().apply { timeInMillis=time }
        return cal.get(java.util.Calendar.YEAR)==year && cal.get(java.util.Calendar.MONTH)==monthIndex && cal.get(java.util.Calendar.DAY_OF_MONTH)==day
    }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton(onClick={monthOffset--}) { Icon(Icons.Default.ChevronLeft,null,tint=Teal) }
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Text(java.text.SimpleDateFormat("MMMM yyyy",locale).format(month.time),color=White,fontWeight=FontWeight.Bold,fontSize=21.sp)
                Text("ทำงานวันที่ 6–20 จ่ายวันที่ 20 • ทำงานวันที่ 21–5 จ่ายวันที่ 5",color=Muted,fontSize=13.sp)
            }
            IconButton(onClick={monthOffset++}) { Icon(Icons.Default.ChevronRight,null,tint=Teal) }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("✓ ทำงาน",color=Teal,fontSize=13.sp)
            Text("X หยุด",color=Color(0xFFFF8585),fontSize=13.sp)
            Text("· ยังไม่บันทึก",color=Muted,fontSize=13.sp)
        }
        Text("แตะวันที่เพื่อเพิ่มหรือแก้ไขวันทำงาน วันหยุด และยอดเบิก",color=Muted,fontSize=13.sp)
        if(technicians.isEmpty()) {
            Text("ยังไม่พบรายชื่อทีมช่าง กรุณาซิงก์ข้อมูลก่อน",color=Gold,fontSize=12.sp)
        } else technicians.filter { it.isActive }.sortedBy { it.name }.forEach { tech ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NavyCard).border(1.dp,Color(0xFF263F58),RoundedCornerShape(14.dp)).padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tech.name,color=White,fontWeight=FontWeight.Bold,fontSize=17.sp)
                        Text("รหัส ${tech.technicianCode} • ค่าแรง ${money(tech.dailyWageSatang)} บาท/วัน",color=Muted,fontSize=12.sp)
                    }
                    Text("วันที่ 1–${daysInMonth}",color=Muted,fontSize=12.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    (1..daysInMonth).forEach { day ->
                        val log=logs.firstOrNull { it.technicianId==tech.id && sameMonthDay(it.workDate,day) }
                        val mark=when {
                            log==null -> "·"
                            log.holidayDays>0 -> "X"
                            log.normalDays>0 -> "✓"
                            else -> "·"
                        }
                        val tint=when(mark) { "✓" -> Teal; "X" -> Color(0xFFFF8585); else -> Muted }
                        Column(
                            Modifier.width(42.dp).clip(RoundedCornerShape(8.dp))
                                .background(if((log?.advanceSatang ?: 0L) > 0L) Color(0xFF554323) else Color(0xFF0B1B2D))
                                .border(1.dp,if(log?.advanceSatang ?: 0L > 0L) Gold else Color(0xFF294158),RoundedCornerShape(8.dp))
                                .clickable { if(log!=null) onEditLog(log) else onAddDate(dateAt(day),tech) }
                                .padding(vertical=5.dp),
                            horizontalAlignment=Alignment.CenterHorizontally
                        ) {
                            Text(day.toString(),color=Muted,fontSize=11.sp)
                            Text(mark,color=tint,fontWeight=FontWeight.ExtraBold,fontSize=19.sp)
                            if((log?.advanceSatang ?: 0L) > 0L) Text("฿",color=Gold,fontSize=10.sp)
                        }
                    }
                }
                val monthLogs=logs.filter { it.technicianId==tech.id && sameMonthDay(it.workDate,1) ||
                    it.technicianId==tech.id && (1..daysInMonth).any { d -> sameMonthDay(it.workDate,d) } }
                val advance=monthLogs.sumOf { it.advanceSatang }
                val gross=monthLogs.sumOf { (it.normalDays*it.wagePerDaySatang).toLong() + (it.holidayDays*it.wagePerDaySatang).toLong() + it.additionalPaySatang }
                val net=monthLogs.sumOf { maxOf(0L,(it.normalDays*it.wagePerDaySatang).toLong() + (it.holidayDays*it.wagePerDaySatang).toLong() + it.additionalPaySatang - it.advanceSatang) }
                // รอบจ่ายวันที่ 20: ทำงานวันที่ 5–20 ของเดือนที่เลือก
                val period20=monthLogs.filter {
                    java.util.Calendar.getInstance().apply { timeInMillis=it.workDate }.get(java.util.Calendar.DAY_OF_MONTH) in 6..20
                }
                // รอบจ่ายวันที่ 5: ทำงานวันที่ 21 ของเดือนก่อน ถึงวันที่ 4 ของเดือนที่เลือก
                val period5Start=(month.clone() as java.util.Calendar).apply {
                    add(java.util.Calendar.MONTH,-1)
                    set(java.util.Calendar.DAY_OF_MONTH,21)
                    set(java.util.Calendar.HOUR_OF_DAY,0); set(java.util.Calendar.MINUTE,0)
                    set(java.util.Calendar.SECOND,0); set(java.util.Calendar.MILLISECOND,0)
                }.timeInMillis
                val period5End=(month.clone() as java.util.Calendar).apply {
                    set(java.util.Calendar.DAY_OF_MONTH,5)
                    set(java.util.Calendar.HOUR_OF_DAY,23); set(java.util.Calendar.MINUTE,59)
                    set(java.util.Calendar.SECOND,59); set(java.util.Calendar.MILLISECOND,999)
                }.timeInMillis
                val period5=logs.filter { it.technicianId==tech.id && it.workDate in period5Start..period5End }
                val due20=period20.sumOf { maxOf(0L,(it.normalDays*it.wagePerDaySatang).toLong()+(it.holidayDays*it.wagePerDaySatang).toLong()+it.additionalPaySatang-it.advanceSatang) }
                val due5=period5.sumOf { maxOf(0L,(it.normalDays*it.wagePerDaySatang).toLong()+(it.holidayDays*it.wagePerDaySatang).toLong()+it.additionalPaySatang-it.advanceSatang) }
                val unpaid=monthLogs.filter { !it.paid }.sumOf { maxOf(0L,(it.normalDays*it.wagePerDaySatang).toLong()+(it.holidayDays*it.wagePerDaySatang).toLong()+it.additionalPaySatang-it.advanceSatang) }
                Text("ค่าแรงรวม ${money(gross)} • เบิก ${money(advance)} บาท",color=White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                Text("สุทธิต้องจ่าย ${money(net)} บาท • ค้างจ่าย ${money(unpaid)} บาท",color=if(unpaid>0) Gold else Teal,fontSize=13.sp,fontWeight=FontWeight.Bold)
                Text("รอบจ่ายวันที่ 20 (ทำงานวันที่ 6–20): ${money(due20)} บาท",color=Muted,fontSize=12.sp)
                Text("รอบจ่ายวันที่ 5 (ทำงานวันที่ 21 เดือนก่อน–วันที่ 5): ${money(due5)} บาท",color=Muted,fontSize=12.sp)
            }
        }
        // ซ่อนรายการวันที่มีการบันทึกตามความต้องการของผู้ใช้
    }
}

@Composable
private fun ReportLine(label:String,value:String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NavyCard).padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween) {
        Text(label,color=Muted)
        Text(value,color=White,fontWeight=FontWeight.Bold)
    }
}
private fun money(satang:Long):String = String.format(java.util.Locale.US,"%,.2f",satang/100.0)

private fun dialNumber(context: Context, phone: String) {
    val clean = phone.trim()
    if (clean.isBlank()) return
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(clean)))) }
}

private fun openLine(context: Context, lineId: String) {
    val clean = lineId.trim().removePrefix("@")
    if (clean.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://line.me/R/ti/p/~" + Uri.encode(clean))))
    }
}

@Composable
private fun DataCard(
    title:String,
    subtitle:String,
    onEdit:(()->Unit)?,
    phone:String? = null,
    lineId:String? = null,
    context:Context? = null,
    onDelete:()->Unit
) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
        .background(Brush.horizontalGradient(listOf(Color(0xFF152D46),Color(0xFF102238))))
        .border(1.dp,Color(0xFF263F58),RoundedCornerShape(17.dp)).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,color=White,fontWeight=FontWeight.Bold,fontSize=14.sp)
            Spacer(Modifier.height(3.dp))
            Text(subtitle,color=Muted,fontSize=11.sp,lineHeight=16.sp)
            if (context != null && ((!phone.isNullOrBlank()) || (!lineId.isNullOrBlank()))) {
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp), modifier=Modifier.padding(top=7.dp)) {
                    if (!phone.isNullOrBlank()) {
                        TextButton(onClick={ dialNumber(context, phone) }, contentPadding=PaddingValues(horizontal=8.dp, vertical=0.dp)) {
                            Icon(Icons.Default.Call,null,tint=Teal,modifier=Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("โทร",fontSize=11.sp)
                        }
                    }
                    if (!lineId.isNullOrBlank()) {
                        TextButton(onClick={ openLine(context, lineId) }, contentPadding=PaddingValues(horizontal=8.dp, vertical=0.dp)) {
                            Icon(Icons.Default.Chat,null,tint=Color(0xFF42D66B),modifier=Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("เปิด LINE",fontSize=11.sp)
                        }
                    }
                }
            }
        }
        if(onEdit!=null) IconButton(onClick=onEdit) { Icon(Icons.Default.Edit,null,tint=Teal) }
        IconButton(onClick=onDelete) { Icon(Icons.Default.Delete,null,tint=Color(0xFFFF7777)) }
    }
}

