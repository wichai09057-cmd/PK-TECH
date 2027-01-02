package com.pktech.solar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { PkTechApp() } }
    }
}

@Composable
private fun PkTechApp() {
    var user by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authSuccess by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (user == null) {
        LoginScreen(
            busy = busy,
            serverError = authError,
            successMessage = authSuccess,
            onLogin = { email, pass ->
                busy = true
                authError = null
                authSuccess = null
                scope.launch {
                    try {
                        SupabaseProvider.client.auth.signInWith(Email) {
                            this.email = email.trim()
                            password = pass
                        }
                        user = email.trim()
                    } catch (_: Exception) {
                        authError = "เข้าสู่ระบบไม่สำเร็จ กรุณาตรวจสอบอีเมล รหัสผ่าน และอินเทอร์เน็ต"
                    } finally { busy = false }
                }
            },
            onRegister = { fullName, email, pass ->
                busy = true
                authError = null
                authSuccess = null
                scope.launch {
                    try {
                        SupabaseProvider.client.auth.signUpWith(Email) {
                            this.email = email.trim()
                            password = pass
                            data = kotlinx.serialization.json.buildJsonObject {
                                put("full_name", kotlinx.serialization.json.JsonPrimitive(fullName.trim()))
                            }
                        }
                        authSuccess = "ส่งคำขอสมัครสมาชิกแล้ว กรุณาตรวจสอบอีเมลเพื่อยืนยันบัญชี"
                    } catch (_: Exception) {
                        authError = "สมัครสมาชิกไม่สำเร็จ อีเมลอาจถูกใช้แล้วหรือข้อมูลไม่ถูกต้อง"
                    } finally { busy = false }
                }
            },
            onForgotPassword = { email ->
                busy = true
                authError = null
                authSuccess = null
                scope.launch {
                    try {
                        SupabaseProvider.client.auth.resetPasswordForEmail(email.trim())
                        authSuccess = "หากอีเมลนี้ลงทะเบียนไว้ ระบบจะส่งลิงก์รีเซ็ตรหัสผ่านให้"
                    } catch (_: Exception) {
                        authError = "ส่งคำขอรีเซ็ตรหัสผ่านไม่สำเร็จ กรุณาลองใหม่"
                    } finally { busy = false }
                }
            }
        )
    } else if (selected == "เวลาทำงานและค่าแรงช่าง") {
        PayrollScreen(onBack = { selected = null })
    } else if (selected != null) {
        Column(Modifier.fillMaxSize().background(Color(0xFF07162B)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                Text(selected!!, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
            Text("หน้านี้เป็นโครงสร้างเริ่มต้น ยังไม่ได้เชื่อมระบบบันทึกข้อมูลจริง", color = Color(0xFFB9D8EE))
        }
    } else {
        HomeScreen(user!!, onOpen = { selected = it }, onLogout = {
            scope.launch {
                try { SupabaseProvider.client.auth.signOut() } catch (_: Exception) { }
                user = null
                selected = null
            }
        })
    }
}

@Composable
private fun LoginScreen(
    busy: Boolean,
    serverError: String?,
    successMessage: String?,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onForgotPassword: (String) -> Unit
) {
    var registerTab by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val gold = Color(0xFFF59E0B)
    val cyan = Color(0xFF67E8F9)
    val card = Color(0xE80A1D2C)

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0F3A52), Color(0xFF061826), Color(0xFF030B12)))
        )
    ) {
        Box(Modifier.align(Alignment.TopCenter).size(300.dp).background(Color(0x22F59E0B), RoundedCornerShape(150.dp)))
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(26.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("PK", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, color = gold)
                Text(" ⚡ ", fontSize = 32.sp, color = gold)
                Text("Tech", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFE2E8F0))
            }
            Surface(color = Color(0xAA0F172A), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color(0x66F59E0B))) {
                Text("โซล่าเซลล์และไฟฟ้า", modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = Color.White, fontSize = 13.sp)
            }
            Text("พลังงานสะอาด เพื่ออนาคตที่ยั่งยืน", color = Color(0xFFBAE6FD), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(24.dp))

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(card).border(1.dp, Color(0x5538BDF8), RoundedCornerShape(24.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F172A)).padding(4.dp)) {
                    listOf("เข้าสู่ระบบ", "สมัครสมาชิก").forEachIndexed { index, label ->
                        val selectedTab = registerTab == (index == 1)
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                                .background(if (selectedTab) gold else Color.Transparent)
                                .clickable { registerTab = index == 1; localError = null }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (selectedTab) Color(0xFF0F172A) else Color(0xFFCBD5E1), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
                if (registerTab) {
                    AuthField(fullName, { fullName = it }, "ชื่อ-นามสกุล", Icons.Default.Person)
                }
                AuthField(email, { email = it }, "อีเมล", Icons.Default.Email, keyboardType = KeyboardType.Email)
                AuthField(password, { password = it }, if (registerTab) "รหัสผ่าน (อย่างน้อย 6 ตัว)" else "รหัสผ่าน", Icons.Default.Lock, password = true, showPassword = showPassword, onTogglePassword = { showPassword = !showPassword })
                if (localError != null) Text(localError!!, color = Color(0xFFFCA5A5), fontSize = 12.sp)
                if (serverError != null) Text(serverError, color = Color(0xFFFCA5A5), fontSize = 12.sp)
                if (successMessage != null) Text(successMessage, color = Color(0xFF6EE7B7), fontSize = 12.sp)
                if (!registerTab) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(enabled = !busy && email.contains("@"), onClick = { onForgotPassword(email) }) {
                            Text("ลืมรหัสผ่าน?", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        }
                    }
                }
                Button(
                    enabled = !busy,
                    onClick = {
                        localError = when {
                            !email.contains("@") -> "กรุณากรอกอีเมลให้ถูกต้อง"
                            password.length < 6 -> "รหัสผ่านต้องมีอย่างน้อย 6 ตัวอักษร"
                            registerTab && fullName.isBlank() -> "กรุณากรอกชื่อ-นามสกุล"
                            else -> null
                        }
                        if (localError == null) {
                            if (registerTab) onRegister(fullName, email, password) else onLogin(email, password)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF111827))
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color(0xFF111827), strokeWidth = 2.dp)
                    else Text(if (registerTab) "สร้างบัญชี PK Tech" else "เข้าสู่ระบบ PK Tech", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "ระบบบัญชีผู้ใช้เชื่อมต่อ Supabase Auth • ใช้อีเมลจริงในการสมัครและเข้าสู่ระบบ",
                    color = cyan.copy(alpha = 0.8f), fontSize = 10.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(22.dp))
            val services = listOf("☀️" to "โซล่าเซลล์", "⚡" to "ระบบไฟฟ้า", "🔋" to "แบตเตอรี่", "🏠" to "ครบวงจร", "🛡️" to "ดูแลหลังขาย")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                services.forEach { (symbol, title) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(Color(0xCC1E293B)).border(1.dp, Color(0x6638BDF8), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Text(symbol, fontSize = 17.sp)
                        }
                        Text(title, color = Color(0xFFCBD5E1), fontSize = 8.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    showPassword: Boolean = false,
    onTogglePassword: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label, fontSize = 12.sp) },
        leadingIcon = { Icon(icon, null, tint = Color(0xFF67E8F9)) },
        trailingIcon = if (password) ({
            IconButton(onClick = { onTogglePassword?.invoke() }) {
                Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility, null, tint = Color(0xFF67E8F9))
            }
        }) else null,
        visualTransformation = if (password && !showPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFFF59E0B),
            unfocusedBorderColor = Color(0xFF475569),
            focusedLabelColor = Color(0xFFFBBF24),
            unfocusedLabelColor = Color(0xFFCBD5E1),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = Color(0xFFF59E0B)
        )
    )
}

@Composable
private fun HomeScreen(user: String, onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val items = listOf(
        "บริการติดตั้ง" to Icons.Default.SolarPower, "ประเมินราคา" to Icons.Default.Calculate,
        "ติดตามงาน" to Icons.Default.Assignment, "ดูแลหลังการติดตั้ง" to Icons.Default.VerifiedUser,
        "ทีมช่าง" to Icons.Default.Groups, "รายรับรายจ่าย" to Icons.Default.AccountBalanceWallet,
        "เวลาทำงานและค่าแรงช่าง" to Icons.Default.Schedule
    )
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07162B), Color(0xFF0B253A)))).systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("PKtech", color = Color(0xFFFFD54F), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold); Text("โซล่าเซลล์และไฟฟ้า", color = Color(0xFF4ADE80)) }
            IconButton(onClick = onLogout) { Icon(Icons.Default.Logout, "ออกจากระบบ") }
        }
        Spacer(Modifier.height(18.dp))
        Text("ยินดีต้อนรับ $user", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (label, icon) ->
                    Column(Modifier.weight(1f).padding(bottom = 12.dp).height(132.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xCC0F2944)).border(1.dp, Color(0xFF40C4FF), RoundedCornerShape(18.dp)).clickable { onOpen(label) }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                        Icon(icon, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(32.dp))
                        Text(label, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("แตะเพื่อเปิด", color = Color(0xFF40C4FF), fontSize = 11.sp); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color(0xFF40C4FF)) }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
