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
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { PkTechApp() } }
    }
}

@Composable
private fun PkTechApp() {
    var session by remember { mutableStateOf<AuthSession?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    if (session == null) {
        LoginScreen(
            onLogin = { name, pass -> SupabaseApi.signIn(name, pass) },
            onSuccess = { session = it }
        )
    } else if (selected != null) {
        Column(Modifier.fillMaxSize().background(Color(0xFF07162B)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                Text(selected!!, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
            Text("หน้านี้อยู่ระหว่างเชื่อมต่อระบบบันทึกข้อมูล", color = Color(0xFFB9D8EE))
        }
    } else {
        HomeScreen(
            user = session!!.displayName,
            role = session!!.role,
            onOpen = { selected = it },
            onLogout = { session = null }
        )
    }
}

@Composable
private fun LoginScreen(
    onLogin: suspend (String, String) -> AuthSession,
    onSuccess: (AuthSession) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.bg_login_pktech), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.55f))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Color(0xE6051A38))
                    .border(2.dp, Color(0xFF29B6F6), RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("PK TECH", color = Color(0xFFFFD54F), fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                OutlinedTextField(name, { name = it; error = null }, label = { Text("ชื่อผู้ใช้") }, leadingIcon = { Icon(Icons.Default.Person, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    pass, { pass = it; error = null },
                    label = { Text("รหัสผ่าน") },
                    leadingIcon = { Icon(Icons.Default.Lock, null) },
                    trailingIcon = { IconButton(onClick = { visible = !visible }) { Icon(if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null) } },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, color = Color(0xFFFF8A80))
                Button(
                    onClick = {
                        if (name.isBlank() || pass.isBlank()) {
                            error = "กรุณากรอกชื่อผู้ใช้และรหัสผ่าน"
                        } else {
                            scope.launch {
                                loading = true
                                error = null
                                try {
                                    onSuccess(onLogin(name.trim(), pass))
                                } catch (e: Exception) {
                                    error = e.message ?: "เข้าสู่ระบบไม่สำเร็จ กรุณาลองอีกครั้ง"
                                } finally {
                                    loading = false
                                }
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF269B20))
                ) {
                    if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.AutoMirrored.Filled.Login, null)
                        Spacer(Modifier.width(8.dp))
                        Text("เข้าสู่ระบบ", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.weight(0.25f))
        }
    }
}

@Composable
private fun HomeScreen(user: String, role: String, onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val items = listOf(
        "บริการติดตั้ง" to Icons.Default.SolarPower, "ประเมินราคา" to Icons.Default.Calculate,
        "ติดตามงาน" to Icons.Default.Assignment, "ดูแลหลังการติดตั้ง" to Icons.Default.VerifiedUser,
        "ทีมช่าง" to Icons.Default.Groups, "รายรับรายจ่าย" to Icons.Default.AccountBalanceWallet,
        "เวลาทำงานและค่าแรงช่าง" to Icons.Default.Schedule
    )
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07162B), Color(0xFF0B253A)))).systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("PKtech", color = Color(0xFFFFD54F), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text("โซล่าเซลล์และไฟฟ้า", color = Color(0xFF4ADE80))
            }
            IconButton(onClick = onLogout) { Icon(Icons.Default.Logout, "ออกจากระบบ") }
        }
        Spacer(Modifier.height(18.dp))
        Text("ยินดีต้อนรับ $user", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("สิทธิ์: $role", color = Color(0xFFB9D8EE), fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (label, icon) ->
                    Column(
                        Modifier.weight(1f).padding(bottom = 12.dp).height(132.dp)
                            .clip(RoundedCornerShape(18.dp)).background(Color(0xCC0F2944))
                            .border(1.dp, Color(0xFF40C4FF), RoundedCornerShape(18.dp))
                            .clickable { onOpen(label) }.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Icon(icon, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(32.dp))
                        Text(label, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("แตะเพื่อเปิด", color = Color(0xFF40C4FF), fontSize = 11.sp)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color(0xFF40C4FF))
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
