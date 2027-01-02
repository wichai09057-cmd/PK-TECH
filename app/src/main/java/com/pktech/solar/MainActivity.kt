package com.pktech.solar

import android.os.Bundle
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Navy = Color(0xFF081522)
private val Panel = Color(0xFF122638)
private val Cyan = Color(0xFF35BBD3)
private val Green = Color(0xFF55D6A4)
private val Gold = Color(0xFFF3C969)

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
            onRegister = { fullName, phone, username, password ->
                SupabaseApi.registerOwner(fullName, phone, username, password)
            },
            onSuccess = { session = it }
        )
    } else if (selected != null) {
        ModuleScreen(session!!, selected!!) { selected = null }
    } else {
        HomeScreen(session!!.displayName, session!!.role, { selected = it }) { session = null }
    }
}

@Composable
private fun LoginScreen(
    onLogin: suspend (String, String) -> AuthSession,
    onRegister: suspend (String, String, String, String) -> AuthSession,
    onSuccess: (AuthSession) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var isRegister by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showThemeManager by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pktech_login_theme", android.content.Context.MODE_PRIVATE) }
    var rememberLogin by remember { mutableStateOf(prefs.getBoolean("remember_login", false)) }
    LaunchedEffect(Unit) {
        if (rememberLogin) name = prefs.getString("remembered_username", "") ?: ""
    }
    var selectedBackground by remember { mutableStateOf(prefs.getString("selected_background", "pk_tech_bg") ?: "pk_tech_bg") }
    val themeAccent = when (selectedBackground) {
        "gold" -> Color(0xFFFFC857)
        "green" -> Color(0xFF55D6A4)
        "blue" -> Color(0xFF35BBD3)
        "violet" -> Color(0xFFB58CFF)
        else -> Cyan
    }
    val customBackgrounds = remember { mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet("custom_backgrounds", emptySet()) ?: emptySet())
    } }
    var customBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val value = uri.toString()
            if (!customBackgrounds.contains(value)) customBackgrounds.add(value)
            prefs.edit().putStringSet("custom_backgrounds", customBackgrounds.toSet()).putString("selected_background", value).apply()
            selectedBackground = value
        }
    }
    LaunchedEffect(selectedBackground) {
        customBitmap = if (selectedBackground.startsWith("content://")) {
            withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(Uri.parse(selectedBackground))?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
            }
        } else null
    }
    Box(Modifier.fillMaxSize()) {
        // Built-in themes retain the supplied PK TECH solar/earth composition.
        when (selectedBackground) {
            "pk_tech_bg", "gold", "green", "blue", "violet" ->
                Image(painterResource(R.drawable.pk_tech_bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else -> if (customBitmap != null) Image(customBitmap!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Image(painterResource(R.drawable.pk_tech_bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Color(0x88041425)))
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // PK TECH branded header and introduction, based on the supplied reference.
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(58.dp).clip(RoundedCornerShape(18.dp))
                        .background(Color(0xCC071A2B))
                        .border(1.5.dp, themeAccent, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null,
                        Modifier.fillMaxSize().padding(5.dp), contentScale = ContentScale.Fit)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("PK TECH", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Text("SOLAR • ELECTRICAL • SERVICE", color = Color(0xFF69DCE8),
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                }
                TextButton(onClick = { showThemeManager = true }) {
                    Icon(Icons.Default.Palette, null, tint = themeAccent)
                    Text("ธีม", color = Color.White)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ระบบบริหารงานช่างและจัดการกิจการ", color = Color(0xFF72E0BC),
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("PK TECH โซล่าเซลล์และไฟฟ้า", color = Color.White,
                    fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Text("รวมงานติดตั้ง จัดการทีมช่าง ลงเวลา สรุปค่าแรง และบัญชีรายรับรายจ่าย ไว้ในแอปเดียว",
                    color = Color(0xFFE1EDF4), fontSize = 14.sp, textAlign = TextAlign.Center,
                    lineHeight = 22.sp)
                Text("บริการของเรา", color = Color(0xFFD5E4EC), fontSize = 13.sp)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "☀" to "ติดตั้ง\nโซล่า",
                    "ϟ" to "ไฟฟ้า\nอาคาร",
                    "♧" to "ล้างแผง\nโซล่า",
                    "⚒" to "ซ่อมอิน\nเวอร์เตอร์",
                    "⌖" to "สำรวจ\nออกแบบ"
                ).forEachIndexed { index, item ->
                    Column(
                        Modifier.width(94.dp).clip(RoundedCornerShape(18.dp))
                            .background(Color(0xB9081728))
                            .border(1.dp, listOf(Color(0xFFFFD45C), Color(0xFF54DCEB),
                                Color(0xFF62D9B0), Color(0xFFB69AFF), Color(0xFF72C8F0))[index].copy(alpha = 0.65f),
                                RoundedCornerShape(18.dp))
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(item.first, color = listOf(Color(0xFFFFD45C), Color(0xFF54DCEB),
                            Color(0xFF62D9B0), Color(0xFFB69AFF), Color(0xFF72C8F0))[index],
                            fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text(item.second, color = Color.White, fontSize = 12.sp,
                            textAlign = TextAlign.Center, lineHeight = 17.sp)
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xF20A1C27), Color(0xF20A1721))))
                    .border(1.5.dp, themeAccent.copy(alpha = 0.75f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF050F1D)).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("เข้าสู่ระบบ", "สมัครสมาชิก").forEachIndexed { index, label ->
                        val active = isRegister == (index == 1)
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                                .background(if (active) Color(0xFF3B3219) else Color.Transparent)
                                .border(if (active) 1.dp else 0.dp,
                                    if (active) Gold else Color.Transparent, RoundedCornerShape(15.dp))
                                .clickable(enabled = !loading) {
                                    isRegister = index == 1
                                    error = null
                                    confirmPass = ""
                                }.padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (active) Gold else Color(0xFFD4DFE8),
                                fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(Color(0xCC06182B))
                        .border(1.dp, themeAccent.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                Text(
                    if (isRegister) "สมัครสมาชิกเจ้าของกิจการ" else "เข้าสู่ระบบ",
                    color = Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
                if (isRegister) {
                    OutlinedTextField(
                        fullName, { fullName = it; error = null },
                        label = { Text("ชื่อเจ้าของกิจการ / ชื่อกิจการ") },
                        leadingIcon = { Icon(Icons.Default.Business, null) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        phone, { phone = it; error = null },
                        label = { Text("เบอร์โทรศัพท์ (ไม่บังคับ)") },
                        leadingIcon = { Icon(Icons.Default.Phone, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    name, { name = it.trimStart(); error = null },
                    label = { Text("ชื่อผู้ใช้งาน") },
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    pass, { pass = it; error = null },
                    label = { Text(if (isRegister) "รหัสผ่าน (อย่างน้อย 6 ตัว)" else "รหัสผ่าน") },
                    leadingIcon = { Icon(Icons.Default.Lock, null) },
                    trailingIcon = { IconButton(onClick = { visible = !visible }) {
                        Icon(if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null)
                    } },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (isRegister) {
                    OutlinedTextField(
                        confirmPass, { confirmPass = it; error = null },
                        label = { Text("ยืนยันรหัสผ่าน") },
                        leadingIcon = { Icon(Icons.Default.LockReset, null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!isRegister) {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            rememberLogin = !rememberLogin
                            prefs.edit().putBoolean("remember_login", rememberLogin)
                                .putString("remembered_username", if (rememberLogin) name.trim() else "")
                                .apply()
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rememberLogin,
                            onCheckedChange = {
                                rememberLogin = it
                                prefs.edit().putBoolean("remember_login", it)
                                    .putString("remembered_username", if (it) name.trim() else "")
                                    .apply()
                            },
                            colors = CheckboxDefaults.colors(checkedColor = themeAccent, uncheckedColor = Color(0xFFB8DDF2))
                        )
                        Text("จดจำชื่อผู้ใช้", color = Color(0xFFEAF6FF), fontSize = 13.sp)
                    }
                }
                if (error != null) Text(error!!, color = Color(0xFFFF8A80), fontSize = 13.sp)
                Button(
                    onClick = {
                        val validUsername = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{3,29}$").matches(name.trim())
                        if (!validUsername) error = "ชื่อผู้ใช้ต้องเป็นภาษาอังกฤษ/ตัวเลข 4–30 ตัว"
                        else if (pass.length < 6 || pass.length > 128) error = "รหัสผ่านต้องมี 6–128 ตัวอักษร"
                        else if (isRegister && fullName.isBlank()) error = "กรุณากรอกชื่อเจ้าของกิจการหรือชื่อกิจการ"
                        else if (isRegister && pass != confirmPass) error = "รหัสผ่านยืนยันไม่ตรงกัน"
                        else scope.launch {
                            loading = true
                            error = null
                            try {
                                val session = if (isRegister) {
                                    onRegister(fullName.trim(), phone.trim(), name.trim().lowercase(), pass)
                                } else {
                                    onLogin(name.trim().lowercase(), pass)
                                }
                                if (!isRegister && rememberLogin) {
                                    prefs.edit().putBoolean("remember_login", true)
                                        .putString("remembered_username", name.trim()).apply()
                                }
                                onSuccess(session)
                            } catch (e: Exception) {
                                error = e.message ?: if (isRegister) "สมัครสมาชิกไม่สำเร็จ" else "เข้าสู่ระบบไม่สำเร็จ"
                            } finally { loading = false }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE8B936),
                        contentColor = Color(0xFF101923)
                    ),
                    border = BorderStroke(1.5.dp, Color(0xFFFFDF70))
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else {
                        Icon(if (isRegister) Icons.Default.PersonAdd else Icons.AutoMirrored.Filled.Login, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRegister) "สร้างบัญชีเจ้าของกิจการ" else "เข้าสู่ระบบ", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(
                    onClick = {
                        isRegister = !isRegister
                        error = null
                        confirmPass = ""
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isRegister) "มีบัญชีอยู่แล้ว? กลับไปเข้าสู่ระบบ" else "ยังไม่เคยใช้งาน? สมัครสมาชิกเจ้าของกิจการ",
                        color = themeAccent, textAlign = TextAlign.Center
                    )
                }
                if (isRegister) {
                    Text(
                        "บัญชีที่สมัครจะเป็นเจ้าของกิจการและมีพื้นที่ข้อมูลแยกจากกิจการอื่น ลูกทีมให้เจ้าของกิจการสร้างบัญชีภายหลัง",
                        color = Color(0xFFB9D8EE), fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        "PK TECH • ระบบบริหารงานช่างและกิจการ",
                        color = Color(0xFFB8DDF2), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (showThemeManager) {
            LoginThemeManager(
                selected = selectedBackground,
                customBackgrounds = customBackgrounds.toList(),
                onSelect = { value ->
                    selectedBackground = value
                    prefs.edit().putString("selected_background", value).apply()
                },
                onAddPhoto = { imagePicker.launch(arrayOf("image/*")) },
                onDelete = { value ->
                    customBackgrounds.remove(value)
                    prefs.edit().putStringSet("custom_backgrounds", customBackgrounds.toSet()).apply()
                    if (selectedBackground == value) {
                        selectedBackground = "pk_tech_bg"
                        prefs.edit().putString("selected_background", selectedBackground).apply()
                    }
                    runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                },
                onClose = { showThemeManager = false }
            )
        }
    }
    }
}

@Composable
private fun LoginThemeManager(
    selected: String,
    customBackgrounds: List<String>,
    onSelect: (String) -> Unit,
    onAddPhoto: () -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("เลือกธีมล็อกอิน PK TECH") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("ทุกธีมยึดภาพต้นแบบ PK TECH: โลโก้ พลังงานสะอาด โลก และแสงไฟฟ้า", fontSize = 12.sp, color = Color.Gray)
                val themes = listOf(
                    Triple("pk_tech_bg", "Original • ต้นแบบ", Color(0xFFF3C969)),
                    Triple("gold", "Gold • ขอบทองเรืองแสง", Color(0xFFFFC857)),
                    Triple("green", "Green Energy • เขียวพลังงาน", Color(0xFF55D6A4)),
                    Triple("blue", "Blue Galaxy • น้ำเงินไฟฟ้า", Color(0xFF35BBD3)),
                    Triple("violet", "Violet • ม่วงประกายแสง", Color(0xFFB58CFF))
                )
                themes.forEach { (id, label, accent) ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected == id) accent.copy(alpha = 0.13f) else Color.Transparent)
                            .border(if (selected == id) 1.dp else 0.dp, accent.copy(alpha = if (selected == id) 0.9f else 0f), RoundedCornerShape(14.dp))
                            .clickable { onSelect(id) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(accent))
                        Spacer(Modifier.width(10.dp))
                        Text(label, modifier = Modifier.weight(1f), fontWeight = if (selected == id) FontWeight.Bold else FontWeight.Normal)
                        RadioButton(selected == id, onClick = { onSelect(id) })
                    }
                }
                Text("เพิ่มธีมใหม่จากภาพที่ออกแบบตามต้นแบบ PK TECH", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                if (customBackgrounds.isEmpty()) Text("ยังไม่มีภาพธีมเพิ่มเติม", color = Color.Gray, fontSize = 12.sp)
                customBackgrounds.forEachIndexed { index, uri ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == uri, onClick = { onSelect(uri) })
                        Text("ธีมภาพเพิ่มเติม ${index + 1}", modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDelete(uri) }) { Icon(Icons.Default.Delete, "ลบธีม", tint = Color(0xFFE57373)) }
                    }
                }
                OutlinedButton(onClick = onAddPhoto, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.AddPhotoAlternate, null)
                    Spacer(Modifier.width(8.dp))
                    Text("เพิ่มภาพธีม PK TECH จากโทรศัพท์")
                }
                Text("ธีมที่เลือกจะบันทึกไว้ในเครื่องนี้ และไม่เปลี่ยนหน้าหลักหรือเมนูด้านใน", fontSize = 11.sp, color = Color.Gray)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("เสร็จสิ้น") } }
    )
}

@Composable
private fun HomeScreen(user: String, role: String, onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val items = when (role.lowercase()) {
        "owner" -> listOf(
            Triple("ใบงานติดตั้ง", Icons.Default.Assignment, "ติดตามงานและมอบหมายทีม"),
            Triple("ทีมช่าง", Icons.Default.Groups, "จัดการสมาชิกและข้อมูลติดต่อ"),
            Triple("เวลาทำงานและค่าแรงช่าง", Icons.Default.Schedule, "ลงเวลา เบิก และสรุปค่าแรง"),
            Triple("รายรับรายจ่าย", Icons.Default.AccountBalanceWallet, "ดูภาพรวมบัญชีของกิจการ")
        )
        "supervisor", "lead" -> listOf(
            Triple("ใบงานติดตั้ง", Icons.Default.Assignment, "ติดตามงานและมอบหมายทีม"),
            Triple("ทีมช่าง", Icons.Default.Groups, "ดูรายชื่อและข้อมูลติดต่อ"),
            Triple("เวลาทำงานและค่าแรงช่าง", Icons.Default.Schedule, "ลงเวลาและสรุปค่าแรง")
        )
        else -> listOf(Triple("ใบงานติดตั้ง", Icons.Default.Assignment, "ดูงานที่ได้รับมอบหมาย"))
    }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, Color(0xFF102B3D))))
            .systemBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PK TECH", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        Text("SOLAR • ELECTRICAL • SERVICE", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, "ออกจากระบบ", tint = Color.White)
                    }
                }
                Divider(color = Color(0xFF315064))
                Text("ยินดีต้อนรับ", color = Color.LightGray, fontSize = 13.sp)
                Text(user, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Surface(color = Color(0xFF174B4A), shape = RoundedCornerShape(50)) {
                    Text("สิทธิ์ผู้ใช้งาน: $role", color = Green, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ระบบจัดการกิจการ", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${items.size} เมนู", color = Color.LightGray, fontSize = 12.sp)
        }
        items.forEach { (label, icon, description) ->
            Card(
                onClick = { onOpen(label) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Panel),
                border = BorderStroke(1.dp, Color(0xFF28485D))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = Color(0xFF1A4051), shape = RoundedCornerShape(14.dp), modifier = Modifier.size(52.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = Cyan, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(description, color = Color(0xFFB7C9D5), fontSize = 12.sp)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Green)
                }
            }
        }
        Text("PK TECH • ระบบบริหารงานช่าง", color = Color(0xFF7893A5), fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

private data class Tech(
    val id: String, val name: String, val code: String, val phone: String,
    val lineId: String, val role: String, val wageSatang: Long, val profileId: String?
)
private data class WorkDay(val tech: Tech, var present: Boolean, var advance: Long = 0, var extra: Long = 0)

private fun JSONArray.toTechs(): List<Tech> = (0 until length()).map { i ->
    val o = getJSONObject(i)
    Tech(o.getString("id"), o.optString("full_name"), o.optString("technician_code"),
        o.optString("phone"), o.optString("line_id"), o.optString("role"),
        o.optLong("daily_wage_satang"), if (o.isNull("profile_id")) null else o.optString("profile_id"))
}
private fun money(satang: Long): String = String.format(Locale("th", "TH"), "%,.2f", satang / 100.0)
private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
private fun defaultPayrollPeriod(): String {
    val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
    return if (day <= 5 || day > 20) "5" else "20"
}
private fun payrollBounds(date: String, payDay: String): Pair<String, String> {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val selected = runCatching { parser.parse(date) }.getOrNull() ?: Date()
    val selectedCalendar = java.util.Calendar.getInstance().apply { time = selected }
    val day = selectedCalendar.get(java.util.Calendar.DAY_OF_MONTH)
    val start = java.util.Calendar.getInstance().apply { time = selected }
    val end = java.util.Calendar.getInstance().apply { time = selected }

    if (payDay == "20") {
        if (day > 20) {
            start.add(java.util.Calendar.MONTH, 1)
            end.add(java.util.Calendar.MONTH, 1)
        }
        start.set(java.util.Calendar.DAY_OF_MONTH, 5)
        end.set(java.util.Calendar.DAY_OF_MONTH, 20)
    } else {
        if (day > 5) {
            start.add(java.util.Calendar.MONTH, 1)
            end.add(java.util.Calendar.MONTH, 1)
        }
        end.set(java.util.Calendar.DAY_OF_MONTH, 5)
        start.set(java.util.Calendar.DAY_OF_MONTH, 21)
        start.add(java.util.Calendar.MONTH, -1)
    }
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(start.time) to fmt.format(end.time)
}
private fun q(s: String): String = s.replace("'", "''")

@Composable
private fun ModuleScreen(session: AuthSession, module: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var techs by remember { mutableStateOf<List<Tech>>(emptyList()) }
    var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var periodRows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var date by remember { mutableStateOf(today()) }
    var showAdd by remember { mutableStateOf(false) }
    var editTech by remember { mutableStateOf<Tech?>(null) }
    var editRow by remember { mutableStateOf<JSONObject?>(null) }
    var kind by remember { mutableStateOf("INCOME") }
    var period by remember { mutableStateOf(defaultPayrollPeriod()) }
    val owner = session.role.equals("owner", true)
    val manager = owner || session.role.equals("supervisor", true) || session.role.equals("lead", true)
    val canAccess = when (module) {
        "ใบงานติดตั้ง" -> true
        "ทีมช่าง", "เวลาทำงานและค่าแรงช่าง" -> manager
        "รายรับรายจ่าย" -> owner
        else -> false
    }

    fun reload() {
        scope.launch {
            loading = true; error = null
            try {
                when (module) {
                    "ทีมช่าง" -> {
                        val a = SupabaseApi.rows("technicians",
                            "select=id,full_name,technician_code,phone,line_id,role,daily_wage_satang,is_active,profile_id&organization_id=eq.${session.organizationId}&is_active=eq.true&order=created_at.desc", session.accessToken)
                        techs = a.toTechs()
                    }
                    "เวลาทำงานและค่าแรงช่าง" -> {
                        val a = SupabaseApi.rows("technicians",
                            "select=id,full_name,technician_code,phone,line_id,role,daily_wage_satang,is_active,profile_id&organization_id=eq.${session.organizationId}&is_active=eq.true&order=full_name.asc", session.accessToken)
                        techs = a.toTechs()
                        val logs = SupabaseApi.rows("work_logs",
                            "select=*&organization_id=eq.${session.organizationId}&work_date=eq.$date", session.accessToken)
                        rows = (0 until logs.length()).map { logs.getJSONObject(it) }
                        val bounds = payrollBounds(date, period)
                        val payroll = SupabaseApi.rows("work_logs",
                            "select=*&organization_id=eq.${session.organizationId}&work_date=gte.${bounds.first}&work_date=lte.${bounds.second}", session.accessToken)
                        periodRows = (0 until payroll.length()).map { payroll.getJSONObject(it) }
                    }
                    "รายรับรายจ่าย" -> {
                        val a = SupabaseApi.rows("finance_entries",
                            "select=*&organization_id=eq.${session.organizationId}&order=entry_date.desc&limit=100", session.accessToken)
                        rows = (0 until a.length()).map { a.getJSONObject(it) }
                    }
                    else -> {
                        if (manager) {
                            val team = SupabaseApi.rows("technicians",
                                "select=id,full_name,technician_code,phone,line_id,role,daily_wage_satang,is_active,profile_id&organization_id=eq.${session.organizationId}&is_active=eq.true&order=full_name.asc", session.accessToken)
                            techs = team.toTechs()
                        }
                        val a = SupabaseApi.rows("jobs",
                            "select=*&organization_id=eq.${session.organizationId}&order=created_at.desc&limit=100", session.accessToken)
                        rows = (0 until a.length()).map { a.getJSONObject(it) }
                    }
                }
            } catch (e: Exception) { error = e.message ?: "โหลดข้อมูลไม่สำเร็จ" }
            finally { loading = false }
        }
    }
    LaunchedEffect(module, date, period) { reload() }

    Column(Modifier.fillMaxSize().background(Navy).systemBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(module, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { reload() }) { Icon(Icons.Default.Refresh, null, tint = Cyan) }
        }
        if (!canAccess) {
            Text("บัญชีนี้ไม่มีสิทธิ์เปิดส่วนนี้", color = Color(0xFFFF8A80))
        } else {
            if (error != null) Text(error!!, color = Color(0xFFFF8A80), modifier = Modifier.padding(vertical = 6.dp))
            if (notice != null) Text(notice!!, color = Green, modifier = Modifier.padding(vertical = 6.dp))
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            when (module) {
                "ทีมช่าง" -> TeamContent(techs, canManage = owner, onAdd = { showAdd = true }, onEdit = { editTech = it },
                    onDeactivate = { t -> scope.launch {
                        try {
                            if (t.profileId != null) {
                            SupabaseApi.update("profiles", "id=eq.${t.profileId}", JSONObject().put("is_active", false), session.accessToken)
                        }
                        SupabaseApi.update("technicians", "id=eq.${t.id}", JSONObject().put("is_active", false), session.accessToken)
                        notice = "ปิดใช้งานบัญชี ${t.name} แล้ว"; reload()
                        } catch (e: Exception) { error = e.message }
                    } })
                "เวลาทำงานและค่าแรงช่าง" -> AttendanceContent(
                    date, { date = it }, techs, rows, periodRows, period, { period = it },
                    onPay = { t, start, end -> scope.launch {
                        try {
                            SupabaseApi.update("work_logs",
                                "organization_id=eq.${session.organizationId}&technician_id=eq.${t.id}&work_date=gte.$start&work_date=lte.$end",
                                JSONObject().put("paid", true), session.accessToken)
                            notice = "บันทึกการจ่ายค่าแรงของ ${t.name} แล้ว"; reload()
                        } catch (e: Exception) { error = e.message ?: "บันทึกการจ่ายเงินไม่สำเร็จ" }
                    } },
                    onToggle = { t, workDate, present -> scope.launch {
                        try {
                            val existing = periodRows.firstOrNull { it.optString("technician_id") == t.id && it.optString("work_date").take(10) == workDate }
                            val body = JSONObject().put("organization_id", session.organizationId)
                                .put("technician_id", t.id).put("work_date", workDate)
                                .put("normal_days", if (present) 1 else 0).put("holiday_days", 0)
                                .put("wage_per_day_satang", t.wageSatang)
                                .put("additional_pay_satang", existing?.optLong("additional_pay_satang") ?: 0)
                                .put("advance_satang", existing?.optLong("advance_satang") ?: 0)
                                .put("is_present", present).put("paid", existing?.optBoolean("paid") ?: false)
                                .put("created_by", session.userId)
                            SupabaseApi.upsert("work_logs", "technician_id,work_date", body, session.accessToken)
                            notice = "บันทึก ${t.name} แล้ว"; reload()
                        } catch (e: Exception) { error = e.message ?: "บันทึกเวลาไม่สำเร็จ" }
                    } },
                    onAdjust = { t, workDate, advance, extra -> scope.launch {
                        try {
                            val existing = periodRows.firstOrNull { it.optString("technician_id") == t.id && it.optString("work_date").take(10) == workDate }
                            val body = JSONObject().put("organization_id", session.organizationId)
                                .put("technician_id", t.id).put("work_date", workDate)
                                .put("normal_days", if (existing?.optBoolean("is_present") == true) 1 else 0)
                                .put("holiday_days", 0).put("wage_per_day_satang", t.wageSatang)
                                .put("additional_pay_satang", extra).put("advance_satang", advance)
                                .put("is_present", existing?.optBoolean("is_present") ?: false)
                                .put("paid", false).put("created_by", session.userId)
                            SupabaseApi.upsert("work_logs", "technician_id,work_date", body, session.accessToken)
                            notice = "บันทึกรายการเบิก/เพิ่มเติมแล้ว"; reload()
                        } catch (e: Exception) { error = e.message }
                    } })
                "รายรับรายจ่าย" -> FinanceContent(rows, onAdd = { showAdd = true }, onEdit = { editRow = it },
                    onDelete = { row -> scope.launch {
                        try { SupabaseApi.delete("finance_entries", "id=eq.${row.optString("id")}", session.accessToken); notice = "ลบรายการแล้ว"; reload() }
                        catch (e: Exception) { error = e.message }
                    } })
                else -> JobsContent(rows, techs, canManage = manager, onAdd = { showAdd = true }, onEdit = { editRow = it },
                    onDelete = { row -> scope.launch {
                        try { SupabaseApi.delete("jobs", "id=eq.${row.optString("id")}", session.accessToken); notice = "ลบใบงานแล้ว"; reload() }
                        catch (e: Exception) { error = e.message }
                    } }, onStatusChange = { row, status -> scope.launch {
                        try {
                            SupabaseApi.rpc("update_assigned_job_status",
                                JSONObject().put("p_job_id", row.optString("id")).put("p_status", status), session.accessToken)
                            notice = "อัปเดตสถานะงานแล้ว"; reload()
                        } catch (e: Exception) { error = e.message ?: "อัปเดตสถานะงานไม่สำเร็จ" }
                    } })
            }
        }
    }

    if (showAdd && module == "ทีมช่าง") TeamDialog(null, onDismiss = { showAdd = false }) { name, username, password, phone, line, role, wage ->
        scope.launch {
            try {
                SupabaseApi.createTeam(session.accessToken, name, username, password, phone, line, role, (wage * 100).toLong())
                notice = "สร้างบัญชีทีมช่างสำเร็จ"; showAdd = false; reload()
            } catch (e: Exception) { error = e.message ?: "สร้างบัญชีไม่สำเร็จ" }
        }
    }
    if (editTech != null) TeamDialog(editTech, onDismiss = { editTech = null }) { name, _, _, phone, line, role, wage ->
        val t = editTech!!
        scope.launch {
            try {
                val profileRole = if (role == "lead") "supervisor" else "technician"
                if (t.profileId != null) {
                    SupabaseApi.update("profiles", "id=eq.${t.profileId}",
                        JSONObject().put("display_name", name).put("phone", phone).put("line_id", line)
                            .put("role", profileRole), session.accessToken)
                }
                SupabaseApi.update("technicians", "id=eq.${t.id}",
                    JSONObject().put("full_name", name).put("phone", phone).put("line_id", line)
                        .put("role", if (role == "lead") "SUPERVISOR" else "TECHNICIAN")
                        .put("daily_wage_satang", (wage * 100).toLong()), session.accessToken)
                notice = "แก้ไขข้อมูลทีมช่างแล้ว"; editTech = null; reload()
            } catch (e: Exception) { error = e.message }
        }
    }
    if (showAdd && module == "รายรับรายจ่าย") FinanceDialog(null, onDismiss = { showAdd = false }) { k, category, desc, amount, dateValue ->
        scope.launch {
            try {
                SupabaseApi.insert("finance_entries", JSONObject().put("organization_id", session.organizationId)
                    .put("kind", k).put("category", category).put("description", desc)
                    .put("amount_satang", (amount * 100).toLong()).put("entry_date", dateValue + "T12:00:00+07:00")
                    .put("created_by", session.userId), session.accessToken)
                notice = "บันทึกรายรับรายจ่ายแล้ว"; showAdd = false; reload()
            } catch (e: Exception) { error = e.message }
        }
    }
    if (editRow != null && module == "รายรับรายจ่าย") FinanceDialog(editRow, onDismiss = { editRow = null }) { k, category, desc, amount, dateValue ->
        val row = editRow!!
        scope.launch {
            try {
                SupabaseApi.update("finance_entries", "id=eq.${row.optString("id")}",
                    JSONObject().put("kind", k).put("category", category).put("description", desc)
                        .put("amount_satang", (amount * 100).toLong()).put("entry_date", dateValue + "T12:00:00+07:00"), session.accessToken)
                notice = "แก้ไขรายการแล้ว"; editRow = null; reload()
            } catch (e: Exception) { error = e.message }
        }
    }
    if (showAdd && module == "ใบงานติดตั้ง" && manager) JobDialog(null, techs, onDismiss = { showAdd = false }) { customer, phone, address, type, desc, amount, status, assignedId ->
        scope.launch {
            try {
                SupabaseApi.insert("jobs", JSONObject().put("organization_id", session.organizationId)
                    .put("job_code", "PK-${UUID.randomUUID().toString().take(8).uppercase()}")
                    .put("customer_name", customer).put("customer_phone", phone).put("site_address", address)
                    .put("job_type", type).put("description", desc).put("quoted_amount_satang", (amount * 100).toLong())
                    .put("assigned_technician_id", if (assignedId.isBlank()) JSONObject.NULL else assignedId)
                    .put("status", status).put("created_by", session.userId), session.accessToken)
                notice = "สร้างใบงานและมอบหมายงานแล้ว"; showAdd = false; reload()
            } catch (e: Exception) { error = e.message }
        }
    }
    if (editRow != null && module == "ใบงานติดตั้ง" && manager) JobDialog(editRow, techs, onDismiss = { editRow = null }) { customer, phone, address, type, desc, amount, status, assignedId ->
        val row = editRow!!
        scope.launch {
            try {
                SupabaseApi.update("jobs", "id=eq.${row.optString("id")}",
                    JSONObject().put("customer_name", customer).put("customer_phone", phone).put("site_address", address)
                        .put("job_type", type).put("description", desc).put("quoted_amount_satang", (amount * 100).toLong())
                        .put("assigned_technician_id", if (assignedId.isBlank()) JSONObject.NULL else assignedId)
                        .put("status", status), session.accessToken)
                notice = "แก้ไขใบงานและผู้รับผิดชอบแล้ว"; editRow = null; reload()
            } catch (e: Exception) { error = e.message }
        }
    }
}

@Composable
private fun ColumnScope.TeamContent(techs: List<Tech>, canManage: Boolean, onAdd: () -> Unit, onEdit: (Tech) -> Unit, onDeactivate: (Tech) -> Unit) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("สมาชิกทีมช่าง", color = Color.LightGray, fontSize = 12.sp)
                Text("${techs.size} คน", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            if (canManage) Button(onClick = onAdd) { Icon(Icons.Default.PersonAdd, null); Spacer(Modifier.width(6.dp)); Text("เพิ่มทีม") }
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        techs.forEach { t ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF28485D))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = Color(0xFF1A4051), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Engineering, null, tint = Cyan, modifier = Modifier.size(24.dp)) }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("${t.code} • ${if (t.role.contains("SUPERVISOR", true) || t.role == "lead") "หัวหน้าช่าง" else "ช่างติดตั้ง"}",
                                color = Cyan, fontSize = 12.sp)
                        }
                        Surface(color = Color(0xFF174B3E), shape = RoundedCornerShape(50)) {
                            Text("ใช้งาน", color = Green, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                        }
                    }
                    Divider(color = Color(0xFF315064))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("ค่าแรงต่อวัน", color = Color.LightGray, fontSize = 11.sp)
                            Text("${money(t.wageSatang)} บาท", color = Gold, fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (t.phone.isNotBlank()) IconButton(onClick = {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${t.phone}")))
                            }) { Icon(Icons.Default.Call, "โทร", tint = Green) }
                            if (t.lineId.isNotBlank()) IconButton(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://line.me/R/ti/p/~${Uri.encode(t.lineId)}")))
                            }) { Icon(Icons.Default.Chat, "LINE", tint = Cyan) }
                        }
                    }
                    if (canManage) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onEdit(t) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Edit, null); Spacer(Modifier.width(5.dp)); Text("แก้ไข")
                        }
                        TextButton(onClick = { onDeactivate(t) }, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF8A80))) {
                            Icon(Icons.Default.PersonOff, null); Spacer(Modifier.width(5.dp)); Text("ปิดใช้งาน")
                        }
                    }
                }
            }
        }
        if (techs.isEmpty()) {
            Card(Modifier.fillMaxWidth().padding(vertical = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Groups, null, tint = Cyan, modifier = Modifier.size(38.dp))
                    Text("ยังไม่มีสมาชิกทีมช่าง", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("เพิ่มสมาชิกเพื่อเริ่มมอบหมายงานและบันทึกค่าแรง", color = Color.LightGray, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun TeamDialog(initial: Tech?, onDismiss: () -> Unit,
                       onSave: (String, String, String, String, String, String, Double) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var line by remember { mutableStateOf(initial?.lineId ?: "") }
    var role by remember { mutableStateOf(if (initial?.role?.contains("SUPERVISOR") == true) "lead" else "technician") }
    var wage by remember { mutableStateOf(if (initial != null) (initial.wageSatang / 100.0).toString() else "0") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "เพิ่มทีมช่าง" else "แก้ไขทีมช่าง") },
        text = { Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Field("ชื่อ-นามสกุล", name) { name = it }
            if (initial == null) {
                Field("ชื่อผู้ใช้ (อังกฤษ/ตัวเลข 4-30 ตัว)", username) { username = it }
                Field("รหัสผ่านตัวเลข 4-8 หลัก", password, KeyboardType.NumberPassword) { password = it.filter { ch -> ch.isDigit() }.take(8) }
            }
            Field("เบอร์โทรศัพท์", phone) { phone = it }
            Field("LINE ID", line) { line = it }
            Field("ค่าแรงต่อวัน (บาท)", wage, KeyboardType.Decimal) { wage = it }
            Text("ตำแหน่ง", fontWeight = FontWeight.Bold)
            Row {
                FilterChip(selected = role == "technician", onClick = { role = "technician" }, label = { Text("ช่างติดตั้ง") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = role == "lead", onClick = { role = "lead" }, label = { Text("หัวหน้าช่าง") })
            }
            if (error != null) Text(error!!, color = Color.Red)
        } },
        confirmButton = { TextButton(onClick = {
            val amount = wage.toDoubleOrNull()
            error = when {
                name.isBlank() -> "กรุณากรอกชื่อ"
                initial == null && !Regex("^[a-zA-Z0-9._-]{4,30}$").matches(username) -> "ชื่อผู้ใช้ต้องเป็นภาษาอังกฤษ/ตัวเลข 4-30 ตัว"
                initial == null && !Regex("^\\d{4,8}$").matches(password) -> "รหัสผ่านต้องเป็นตัวเลข 4-8 หลัก"
                amount == null || amount < 0 -> "กรุณาตรวจสอบค่าแรง"
                else -> null
            }
            if (error == null) onSave(name, username, password, phone, line, role, amount!!)
        }) { Text("บันทึก") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } })
}

@Composable
private fun ColumnScope.AttendanceContent(date: String, onDate: (String) -> Unit, techs: List<Tech>, logs: List<JSONObject>,
                              payrollRows: List<JSONObject>, period: String, onPeriod: (String) -> Unit,
                              onPay: (Tech, String, String) -> Unit,
                              onToggle: (Tech, String, Boolean) -> Unit,
                              onAdjust: (Tech, String, Long, Long) -> Unit) {
    var adjustment by remember { mutableStateOf<Pair<Tech, String>?>(null) }
    var advance by remember { mutableStateOf("0") }
    var extra by remember { mutableStateOf("0") }
    val bounds = payrollBounds(date, period)
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val moveCycle: (Int) -> Unit = { offset ->
        val calendar = java.util.Calendar.getInstance()
        calendar.time = formatter.parse(date) ?: Date()
        calendar.add(java.util.Calendar.MONTH, offset)
        onDate(formatter.format(calendar.time))
    }
    val days = remember(bounds.first, bounds.second) {
        val result = mutableListOf<String>()
        val cal = java.util.Calendar.getInstance()
        cal.time = formatter.parse(bounds.first) ?: Date()
        val last = formatter.parse(bounds.second) ?: Date()
        while (!cal.time.after(last)) {
            result.add(formatter.format(cal.time))
            cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        result
    }
    Text("ตารางลงเวลาทำงานและค่าแรง", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = period == "20", onClick = { onPeriod("20") }, label = { Text("รอบ 5–20 • จ่ายวันที่ 20") })
        FilterChip(selected = period == "5", onClick = { onPeriod("5") }, label = { Text("รอบ 21–5 • จ่ายวันที่ 5") })
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { moveCycle(-1) }) { Icon(Icons.Default.KeyboardArrowLeft, "งวดก่อนหน้า", tint = Cyan) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("รอบจ่ายวันที่ $period", color = Gold, fontWeight = FontWeight.Bold)
                Text("${bounds.first} ถึง ${bounds.second}", color = Color.White, fontSize = 13.sp)
            }
            IconButton(onClick = { moveCycle(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "งวดถัดไป", tint = Cyan) }
        }
    }
    Text("ไม่มีคูณ 1.5 เท่า • วันหยุดคิดค่าแรงปกติ", color = Gold, fontWeight = FontWeight.Bold)
    Text("แตะช่องวันที่เพื่อสลับ ✓ ทำงาน / X หยุด • แตะเบิกเพื่อบันทึกรายการของวันนั้น", color = Color.LightGray, fontSize = 12.sp)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp)) {
            Column(Modifier.width(116.dp).padding(end = 4.dp)) {
                Text("รายชื่อช่าง", color = Cyan, fontWeight = FontWeight.Bold, modifier = Modifier.height(42.dp).wrapContentHeight(Alignment.CenterVertically))
                techs.forEach { t ->
                    Column(Modifier.height(90.dp).fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.Center) {
                        Text(t.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${money(t.wageSatang)}/วัน", color = Color.LightGray, fontSize = 11.sp)
                    }
                }
            }
            Column {
                Row {
                    days.forEach { day ->
                        val d = day.takeLast(2).toIntOrNull() ?: 0
                        Column(Modifier.width(48.dp).height(42.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(d.toString(), color = Color.White, fontWeight = FontWeight.Bold)
                            Text(day.substring(5, 7), color = Color.LightGray, fontSize = 9.sp)
                        }
                    }
                }
                techs.forEach { t ->
                    Row(Modifier.height(90.dp), verticalAlignment = Alignment.CenterVertically) {
                        days.forEach { day ->
                            val log = payrollRows.firstOrNull {
                                it.optString("technician_id") == t.id && it.optString("work_date").take(10) == day
                            }
                            val present = log?.optBoolean("is_present") ?: false
                            val isPaid = log?.optBoolean("paid") ?: false
                            Column(Modifier.width(48.dp).padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    onClick = { if (!isPaid) onToggle(t, day, !present) },
                                    enabled = !isPaid,
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isPaid) Color(0xFF263746) else if (present) Color(0xFF145A3A) else Color(0xFF482B35),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (isPaid) "จ่าย" else if (present) "✓" else "X",
                                            color = if (present) Green else Color(0xFFFFA0A0), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        adjustment = t to day
                                        advance = ((log?.optLong("advance_satang") ?: 0L) / 100.0).toString()
                                        extra = ((log?.optLong("additional_pay_satang") ?: 0L) / 100.0).toString()
                                    },
                                    enabled = !isPaid,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) { Text("เบิก", fontSize = 10.sp, color = Gold) }
                            }
                        }
                    }
                }
            }
        }
        Divider(color = Color.DarkGray, thickness = 1.dp)
        techs.forEach { t ->
            val entries = payrollRows.filter { it.optString("technician_id") == t.id }
            val worked = entries.sumOf { it.optDouble("normal_days", 0.0) + it.optDouble("holiday_days", 0.0) }
            val earned = entries.sumOf {
                ((it.optDouble("normal_days") + it.optDouble("holiday_days")) * it.optLong("wage_per_day_satang")).toLong() +
                    it.optLong("additional_pay_satang") - it.optLong("advance_satang")
            }
            val advances = entries.sumOf { it.optLong("advance_satang") }
            val paid = entries.isNotEmpty() && entries.all { it.optBoolean("paid") }
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("ทำงาน $worked วัน • เบิกรวม ${money(advances)} บาท", color = Color.LightGray)
                    Text("ยอดสุทธิรอบนี้ ${money(earned)} บาท", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (paid) Text("✓ จ่ายครบแล้ว", color = Green)
                    else if (entries.isNotEmpty()) Button(onClick = { onPay(t, bounds.first, bounds.second) }) {
                        Text("ยืนยันจ่ายค่าแรง ${period} นี้")
                    }
                }
            }
        }
    }
    if (adjustment != null) {
        val target = adjustment!!
        AlertDialog(onDismissRequest = { adjustment = null }, title = { Text("เบิก/เพิ่มเติม • ${target.first.name}") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("วันที่ ${target.second}")
                Field("ยอดเบิก (บาท)", advance, KeyboardType.Decimal) { advance = it }
                Field("เงินเพิ่มเติม (บาท)", extra, KeyboardType.Decimal) { extra = it }
            } },
            confirmButton = { TextButton(onClick = {
                val a = advance.toDoubleOrNull() ?: 0.0
                val e = extra.toDoubleOrNull() ?: 0.0
                if (a >= 0 && e >= 0) {
                    onAdjust(target.first, target.second, (a * 100).toLong(), (e * 100).toLong())
                    adjustment = null
                }
            }) { Text("บันทึก") } },
            dismissButton = { TextButton(onClick = { adjustment = null }) { Text("ยกเลิก") } })
    }
}

@Composable
private fun ColumnScope.FinanceContent(rows: List<JSONObject>, onAdd: () -> Unit, onEdit: (JSONObject) -> Unit, onDelete: (JSONObject) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("รายการบัญชี", color = Color.White, fontWeight = FontWeight.Bold)
        Button(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("เพิ่มรายการ") }
    }
    val income = rows.filter { it.optString("kind") == "INCOME" }.sumOf { it.optLong("amount_satang") }
    val expense = rows.filter { it.optString("kind") == "EXPENSE" }.sumOf { it.optLong("amount_satang") }
    Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("สรุปบัญชีจากรายการล่าสุด ${rows.size} รายการ", color = Color.LightGray, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("รายรับ", color = Green, fontSize = 12.sp); Text("${money(income)} ฿", color = Color.White, fontWeight = FontWeight.Bold) }
                Column { Text("รายจ่าย", color = Color(0xFFFF8A80), fontSize = 12.sp); Text("${money(expense)} ฿", color = Color.White, fontWeight = FontWeight.Bold) }
            }
            Divider(color = Color(0xFF315064))
            Text("ยอดคงเหลือ ${money(income-expense)} บาท", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        rows.forEach { r ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(12.dp)) {
                    Text(if (r.optString("kind") == "INCOME") "รายรับ" else "รายจ่าย", color = if (r.optString("kind") == "INCOME") Green else Color(0xFFFF8A80))
                    Text(r.optString("category"), color = Color.White, fontWeight = FontWeight.Bold)
                    Text(r.optString("description"), color = Color.LightGray)
                    Text("${money(r.optLong("amount_satang"))} บาท", color = Gold, fontSize = 18.sp)
                    Row {
                        TextButton(onClick = { onEdit(r) }) { Text("แก้ไข") }
                        TextButton(onClick = { onDelete(r) }) { Text("ลบ", color = Color(0xFFFF8A80)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceDialog(initial: JSONObject?, onDismiss: () -> Unit,
                          onSave: (String, String, String, Double, String) -> Unit) {
    var k by remember { mutableStateOf(initial?.optString("kind") ?: "INCOME") }
    var category by remember { mutableStateOf(initial?.optString("category") ?: "") }
    var desc by remember { mutableStateOf(initial?.optString("description") ?: "") }
    var amount by remember { mutableStateOf(if (initial != null) (initial.optLong("amount_satang") / 100.0).toString() else "") }
    var date by remember { mutableStateOf(initial?.optString("entry_date")?.take(10) ?: today()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "เพิ่มบัญชี" else "แก้ไขบัญชี") },
        text = { Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                FilterChip(selected = k == "INCOME", onClick = { k = "INCOME" }, label = { Text("รายรับ") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = k == "EXPENSE", onClick = { k = "EXPENSE" }, label = { Text("รายจ่าย") })
            }
            Field("หมวดหมู่", category) { category = it }
            Field("รายละเอียด", desc) { desc = it }
            Field("จำนวนเงิน (บาท)", amount, KeyboardType.Decimal) { amount = it }
            Field("วันที่ YYYY-MM-DD", date) { date = it }
        } },
        confirmButton = { TextButton(onClick = { val a = amount.toDoubleOrNull(); if (category.isNotBlank() && a != null && a >= 0 && Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(date)) onSave(k, category, desc, a, date) }) { Text("บันทึก") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } })
}

@Composable
private fun ColumnScope.JobsContent(
    rows: List<JSONObject>, techs: List<Tech>, canManage: Boolean,
    onAdd: () -> Unit, onEdit: (JSONObject) -> Unit, onDelete: (JSONObject) -> Unit,
    onStatusChange: (JSONObject, String) -> Unit
) {
    val context = LocalContext.current
    val pending = rows.count { it.optString("status") == "PENDING" }
    val active = rows.count { it.optString("status") == "IN_PROGRESS" }
    val completed = rows.count { it.optString("status") == "COMPLETED" }
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("งานทั้งหมด", color = Color.LightGray, fontSize = 12.sp)
                    Text("${rows.size} งาน", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                if (canManage) Button(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("สร้างใบงาน") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("รอเริ่ม $pending", color = Gold, fontSize = 11.sp)
                Text("กำลังทำ $active", color = Cyan, fontSize = 11.sp)
                Text("เสร็จ $completed", color = Green, fontSize = 11.sp)
            }
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        rows.forEach { r ->
            val assigneeId = r.optString("assigned_technician_id")
            val assignee = techs.firstOrNull { it.profileId == assigneeId }?.name
            val status = r.optString("status")
            val statusColor = when (status) {
                "COMPLETED" -> Green
                "IN_PROGRESS" -> Cyan
                else -> Gold
            }
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF28485D))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.optString("job_code"), color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
                            Text(when (status) { "COMPLETED" -> "เสร็จแล้ว"; "IN_PROGRESS" -> "กำลังดำเนินการ"; else -> "รอดำเนินการ" },
                                color = statusColor, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                    Text(r.optString("customer_name"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(r.optString("job_type"), color = Cyan, fontSize = 12.sp)
                    if (r.optString("customer_phone").isNotBlank()) {
                        TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${r.optString("customer_phone")}"))) },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                            Icon(Icons.Default.Call, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(r.optString("customer_phone"))
                        }
                    }
                    if (r.optString("site_address").isNotBlank()) Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.LocationOn, null, tint = Color.LightGray, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(r.optString("site_address"), color = Color.LightGray, fontSize = 12.sp)
                    }
                    Text("ผู้รับผิดชอบ: ${assignee ?: if (assigneeId.isBlank() || assigneeId == "null") "ยังไม่มอบหมาย" else "สมาชิกทีม"}",
                        color = Color(0xFFB7C9D5), fontSize = 12.sp)
                    Text("ราคาประเมิน ${money(r.optLong("quoted_amount_satang"))} บาท", color = Gold, fontWeight = FontWeight.Bold)
                    if (canManage) Row {
                        TextButton(onClick = { onEdit(r) }) { Text("แก้ไข") }
                        TextButton(onClick = { onDelete(r) }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF8A80))) { Text("ลบ") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (status == "PENDING") Button(onClick = { onStatusChange(r, "IN_PROGRESS") }) { Text("รับงาน / เริ่มงาน") }
                            if (status == "IN_PROGRESS") Button(onClick = { onStatusChange(r, "COMPLETED") }) { Text("ทำงานเสร็จแล้ว") }
                        }
                    }
                }
            }
        }
        if (rows.isEmpty()) Text("ยังไม่มีใบงานที่มอบหมายให้บัญชีนี้", color = Color.LightGray,
            modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun JobDialog(initial: JSONObject?, techs: List<Tech>, onDismiss: () -> Unit,
                      onSave: (String, String, String, String, String, Double, String, String) -> Unit) {
    var customer by remember { mutableStateOf(initial?.optString("customer_name") ?: "") }
    var phone by remember { mutableStateOf(initial?.optString("customer_phone") ?: "") }
    var address by remember { mutableStateOf(initial?.optString("site_address") ?: "") }
    var type by remember { mutableStateOf(initial?.optString("job_type") ?: "ติดตั้งโซลาร์เซลล์") }
    var desc by remember { mutableStateOf(initial?.optString("description") ?: "") }
    var amount by remember { mutableStateOf(if (initial != null) (initial.optLong("quoted_amount_satang") / 100.0).toString() else "0") }
    var status by remember { mutableStateOf(initial?.optString("status") ?: "PENDING") }
    var assigneeId by remember { mutableStateOf(initial?.optString("assigned_technician_id")?.takeIf { it.isNotBlank() && it != "null" } ?: "") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "สร้างใบงาน" else "แก้ไขใบงาน") },
        text = { Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Field("ชื่อลูกค้า", customer) { customer = it }
            Field("เบอร์โทรลูกค้า", phone) { phone = it }
            Field("สถานที่ติดตั้ง", address) { address = it }
            Field("ประเภทงาน", type) { type = it }
            Field("รายละเอียด", desc) { desc = it }
            Field("ราคาประเมิน (บาท)", amount, KeyboardType.Decimal) { amount = it }
            Text("มอบหมายงานให้ทีมช่าง", fontWeight = FontWeight.Bold)
            FilterChip(selected = assigneeId.isBlank(), onClick = { assigneeId = "" }, label = { Text("ยังไม่มอบหมาย") })
            techs.filter { it.profileId != null }.forEach { t ->
                FilterChip(selected = assigneeId == t.profileId, onClick = { assigneeId = t.profileId!! }, label = { Text(t.name) })
            }
            Text("สถานะงาน")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("PENDING" to "รอดำเนินการ", "IN_PROGRESS" to "กำลังทำ", "COMPLETED" to "เสร็จแล้ว").forEach { (v, label) ->
                    FilterChip(selected = status == v, onClick = { status = v }, label = { Text(label) })
                }
            }
        } },
        confirmButton = { TextButton(onClick = { val a = amount.toDoubleOrNull(); if (customer.isNotBlank() && a != null && a >= 0) onSave(customer, phone, address, type, desc, a, status, assigneeId) }) { Text("บันทึก") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } })
}

@Composable
private fun Field(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        singleLine = true, modifier = Modifier.fillMaxWidth())
}
