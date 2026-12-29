package com.pktech.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

private val navy = Color(0xFF071426)
private val pale = Color(0xFFD4E4F2)
private val blueCard = Color(0xED142A45)
private val moneyFormat = NumberFormat.getNumberInstance(Locale("th", "TH"))

private data class MenuItem(val title: String, val subtitle: String, val symbol: String)
private data class FieldSpec(val label: String, val numeric: Boolean = false)
private data class Entry(val id: String, val values: List<String>)

private val fieldSpecs = mapOf(
    "งานติดตั้ง" to listOf(FieldSpec("ชื่องาน / รายละเอียด"), FieldSpec("ชื่อลูกค้า"), FieldSpec("สถานที่ติดตั้ง"), FieldSpec("มูลค่างาน (บาท)", true), FieldSpec("สถานะงาน")),
    "ลูกค้าและหน้างาน" to listOf(FieldSpec("ชื่อลูกค้า / บริษัท"), FieldSpec("เบอร์โทรศัพท์"), FieldSpec("ที่อยู่ / สถานที่หน้างาน"), FieldSpec("LINE / ช่องทางติดต่อ")),
    "ทีมช่าง" to listOf(FieldSpec("ชื่อช่าง"), FieldSpec("เบอร์โทรศัพท์"), FieldSpec("LINE ID"), FieldSpec("ตำแหน่ง / หน้าที่")),
    "ค่าแรงช่าง" to listOf(FieldSpec("ชื่อช่าง"), FieldSpec("จำนวนวันทำงาน", true), FieldSpec("ค่าแรงต่อวัน (บาท)", true), FieldSpec("หมายเหตุ")),
    "รายรับ–รายจ่าย" to listOf(FieldSpec("ประเภท (รายรับ หรือ รายจ่าย)"), FieldSpec("รายละเอียด"), FieldSpec("จำนวนเงิน (บาท)", true), FieldSpec("วันที่ (เช่น 29/12/2569)"))
)

private fun parseAmount(value: String): Double = value.replace(",", "").trim().toDoubleOrNull() ?: 0.0
private fun displayAmount(value: Double): String = moneyFormat.format(value)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF38BDF8), secondary = Color(0xFFFACC15), background = navy, surface = Color(0xFF12243B))) {
                PkTechApp()
            }
        }
    }
}

@Composable
private fun PkTechApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pktech_data", android.content.Context.MODE_PRIVATE) }
    var savedUsername by remember { mutableStateOf(prefs.getString("login_username", null)) }
    var savedPasswordHash by remember { mutableStateOf(prefs.getString("login_password_hash", null)) }
    var savedRole by remember { mutableStateOf(prefs.getString("login_role", "เจ้าของกิจการ") ?: "เจ้าของกิจการ") }
    var authenticated by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var currentRole by remember { mutableStateOf("เจ้าของกิจการ") }
    var page by remember { mutableStateOf<String?>(null) }
    val records = remember { mutableStateMapOf<String, SnapshotStateList<Entry>>() }
    val modules = listOf("งานติดตั้ง", "ลูกค้าและหน้างาน", "ทีมช่าง", "ค่าแรงช่าง", "รายรับ–รายจ่าย")
    LaunchedEffect(Unit) {
        modules.forEach { module ->
            val list = mutableStateListOf<Entry>()
            val raw = prefs.getString("data_$module", "[]") ?: "[]"
            runCatching {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val valuesJson = obj.getJSONArray("values")
                    val values = (0 until valuesJson.length()).map { valuesJson.optString(it, "") }
                    list.add(Entry(obj.optString("id"), values))
                }
            }
            records[module] = list
        }
    }
    fun persist(module: String) {
        val array = JSONArray()
        records[module]?.forEach { entry ->
            val obj = JSONObject().put("id", entry.id)
            val values = JSONArray()
            entry.values.forEach { values.put(it) }
            array.put(obj.put("values", values))
        }
        prefs.edit().putString("data_$module", array.toString()).apply()
    }

    Box(Modifier.fillMaxSize()) {
        Image(painter = painterResource(R.drawable.pk_tech_bg), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color(0x66071426)))
        if (!authenticated) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xE6123048)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(86.dp).background(Color(0xFF0E765D), RoundedCornerShape(26.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("PK", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                        }
                        Text("PK TECH", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                        Text("SOLAR • ELECTRICAL • SERVICE", color = Color(0xFFB9E7D5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (savedUsername == null) "สร้างบัญชีผู้ดูแลระบบ" else "ยินดีต้อนรับกลับ",
                            color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (savedUsername == null) "ตั้งค่าบัญชีเจ้าของกิจการเพื่อเริ่มใช้งาน PK TECH"
                            else "เข้าสู่ระบบจัดการงานช่าง โซลาร์เซลล์และไฟฟ้า",
                            color = pale, fontSize = 13.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it; error = "" },
                            label = { Text("ชื่อผู้ใช้งาน") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; error = "" },
                            label = { Text("รหัสผ่าน") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                TextButton(onClick = { showPassword = !showPassword }) {
                                    Text(if (showPassword) "ซ่อน" else "แสดง", color = Color(0xFF86EFAC))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        if (savedUsername == null) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it; error = "" },
                                label = { Text("ยืนยันรหัสผ่าน") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            )
                            Text("บัญชีแรกจะได้รับสิทธิ์เจ้าของกิจการ", color = Color(0xFFFDE68A), fontSize = 12.sp)
                        }
                        if (error.isNotBlank()) Text(error, color = Color(0xFFFFA3A3), fontSize = 13.sp)
                        Button(
                            onClick = {
                                val cleanUser = username.trim()
                                if (cleanUser.length < 3) error = "ชื่อผู้ใช้งานต้องมีอย่างน้อย 3 ตัวอักษร"
                                else if (password.length < 6) error = "รหัสผ่านต้องมีอย่างน้อย 6 ตัวอักษร"
                                else if (savedUsername == null && password != confirmPassword) error = "รหัสผ่านยืนยันไม่ตรงกัน"
                                else if (savedUsername == null) {
                                    val hash = password.toByteArray(Charsets.UTF_8).let { bytes ->
                                        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                                    }
                                    prefs.edit().putString("login_username", cleanUser).putString("login_password_hash", hash)
                                        .putString("login_role", "เจ้าของกิจการ").remove("pin").apply()
                                    savedUsername = cleanUser
                                    savedPasswordHash = hash
                                    savedRole = "เจ้าของกิจการ"
                                    currentRole = "เจ้าของกิจการ"
                                    authenticated = true
                                    password = ""; confirmPassword = ""
                                } else {
                                    val hash = password.toByteArray(Charsets.UTF_8).let { bytes ->
                                        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                                    }
                                    if (cleanUser.equals(savedUsername, ignoreCase = true) && hash == savedPasswordHash) {
                                        currentRole = savedRole
                                        authenticated = true
                                        error = ""
                                        password = ""
                                    } else error = "ชื่อผู้ใช้งานหรือรหัสผ่านไม่ถูกต้อง"
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16845F))
                        ) {
                            Text(if (savedUsername == null) "สร้างบัญชีและเริ่มใช้งาน" else "เข้าสู่ระบบ", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("ระบบบริหารงานช่าง • PK TECH", color = pale, fontSize = 11.sp)
                    }
                }
            }
        } else if (page == null) {
            Dashboard(onOpen = { page = it }, onLogout = { authenticated = false })
        } else if (page == "รายงาน") {
            val jobCount = records["งานติดตั้ง"]?.size ?: 0
            val income = records["รายรับ–รายจ่าย"]?.filter { it.values.getOrNull(0).equals("รายรับ", true) }?.sumOf { parseAmount(it.values.getOrNull(2).orEmpty()) } ?: 0.0
            val expense = records["รายรับ–รายจ่าย"]?.filter { it.values.getOrNull(0).equals("รายจ่าย", true) }?.sumOf { parseAmount(it.values.getOrNull(2).orEmpty()) } ?: 0.0
            val payroll = records["ค่าแรงช่าง"]?.sumOf { parseAmount(it.values.getOrNull(1).orEmpty()) * parseAmount(it.values.getOrNull(2).orEmpty()) } ?: 0.0
            ReportPage(jobCount, records["ลูกค้าและหน้างาน"]?.size ?: 0, records["ทีมช่าง"]?.size ?: 0, income, expense, payroll) { page = null }
        } else {
            val module = page!!
            val list = records[module] ?: remember { mutableStateListOf<Entry>() }
            ModulePage(module, list, onBack = { page = null }, onSave = { entry ->
                val index = list.indexOfFirst { it.id == entry.id }
                if (index >= 0) list[index] = entry else list.add(entry)
                persist(module)
            }, onDelete = { entry -> list.removeAll { it.id == entry.id }; persist(module) })
        }
    }
}

@Composable
private fun Dashboard(onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val menus = listOf(
        MenuItem("งานติดตั้ง", "สร้างและติดตามใบงาน", "🔧"),
        MenuItem("ลูกค้าและหน้างาน", "ข้อมูลติดต่อและสถานที่", "🏠"),
        MenuItem("ทีมช่าง", "รายชื่อและข้อมูลทีม", "👷"),
        MenuItem("ค่าแรงช่าง", "วันทำงานและค่าแรง", "💰"),
        MenuItem("รายรับ–รายจ่าย", "บันทึกการเงินกิจการ", "📒"),
        MenuItem("รายงาน", "สรุปยอดและจำนวนงาน", "📊")
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PK TECH", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("ระบบบริหารงานช่าง โซลาร์เซลล์และไฟฟ้า", color = pale, fontSize = 13.sp)
            }
            TextButton(onClick = onLogout) { Text("ออกจากระบบ", color = Color(0xFFFFD166), fontSize = 12.sp) }
        }
        Card(Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xE6153553))) {
            Column(Modifier.padding(18.dp)) {
                Text("ยินดีต้อนรับ", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("บันทึกและจัดการข้อมูลกิจการ PK TECH", color = pale, fontSize = 14.sp)
            }
        }
        Text("เมนูหลัก", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(menus) { item ->
                Card(Modifier.fillMaxWidth().heightIn(min = 145.dp).clickable { onOpen(item.title) }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = blueCard)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(item.symbol, fontSize = 28.sp)
                        Text(item.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, color = pale, fontSize = 12.sp)
                        Text("แตะเพื่อเปิด ›", color = Color(0xFF7DD3FC), fontSize = 11.sp)
                    }
                }
            }
        }
        Text("ข้อมูลจัดเก็บในเครื่องนี้ • PK TECH", color = pale, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun ModulePage(module: String, entries: List<Entry>, onBack: () -> Unit, onSave: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    var editing by remember { mutableStateOf<Entry?>(null) }
    var adding by remember { mutableStateOf(false) }
    val specs = fieldSpecs[module].orEmpty()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        TextButton(onClick = onBack) { Text("‹ กลับเมนูหลัก", color = Color(0xFF7DD3FC)) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(module, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(onClick = { adding = true }) { Text("+ เพิ่มข้อมูล") }
        }
        Text("ทั้งหมด ${entries.size} รายการ", color = pale, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
        if (entries.isEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = blueCard), shape = RoundedCornerShape(16.dp)) {
                Text("ยังไม่มีข้อมูล กด “+ เพิ่มข้อมูล” เพื่อเริ่มบันทึก", color = pale, modifier = Modifier.padding(20.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(entries.size) { index ->
                    val entry = entries[index]
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = blueCard)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.values.firstOrNull().orEmpty().ifBlank { "รายการ ${index + 1}" }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            entry.values.drop(1).forEachIndexed { fieldIndex, value ->
                                if (value.isNotBlank()) Text("${specs.getOrNull(fieldIndex + 1)?.label ?: "ข้อมูล"}: $value", color = pale, fontSize = 13.sp)
                            }
                            if (module == "ค่าแรงช่าง") {
                                val total = parseAmount(entry.values.getOrNull(1).orEmpty()) * parseAmount(entry.values.getOrNull(2).orEmpty())
                                Text("รวมค่าแรง: ${displayAmount(total)} บาท", color = Color(0xFFFACC15), fontWeight = FontWeight.Bold)
                            }
                            if (module == "ลูกค้าและหน้างาน" || module == "ทีมช่าง") {
                                ContactActions(
                                    phone = entry.values.getOrNull(1).orEmpty(),
                                    lineId = entry.values.getOrNull(if (module == "ทีมช่าง") 2 else 3).orEmpty()
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { editing = entry }) { Text("แก้ไข") }
                                TextButton(onClick = { onDelete(entry) }) { Text("ลบ", color = Color(0xFFFF9292)) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding || editing != null) {
        EntryDialog(module, specs, editing, onDismiss = { adding = false; editing = null }, onConfirm = { onSave(it); adding = false; editing = null })
    }
}

@Composable
private fun ContactActions(phone: String, lineId: String) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (phone.isNotBlank()) {
            OutlinedButton(onClick = {
                val number = phone.trim()
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
                runCatching { context.startActivity(intent) }
            }) { Text("โทรออก", color = Color(0xFF86EFAC)) }
        }
        if (lineId.isNotBlank()) {
            OutlinedButton(onClick = {
                val id = lineId.trim().removePrefix("@")
                val lineUri = Uri.parse("https://line.me/R/ti/p/~" + Uri.encode(id))
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, lineUri)) }
            }) { Text("เปิด LINE", color = Color(0xFF86EFAC)) }
        }
    }
}

@Composable
private fun EntryDialog(module: String, specs: List<FieldSpec>, existing: Entry?, onDismiss: () -> Unit, onConfirm: (Entry) -> Unit) {
    val values = remember(existing?.id, module) { mutableStateListOf<String>().apply { repeat(specs.size) { add(existing?.values?.getOrNull(it).orEmpty()) } } }
    var error by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "เพิ่ม$module" else "แก้ไข$module") }, text = {
        Column(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            specs.forEachIndexed { index, spec ->
                OutlinedTextField(value = values[index], onValueChange = { values[index] = if (spec.numeric) it.filter { c -> c.isDigit() || c == '.' || c == ',' } else it }, label = { Text(spec.label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = if (spec.numeric) KeyboardType.Decimal else KeyboardType.Text), modifier = Modifier.fillMaxWidth())
            }
            if (error.isNotBlank()) Text(error, color = Color(0xFFFF8888))
        }
    }, confirmButton = {
        Button(onClick = {
            if (values.firstOrNull().orEmpty().isBlank()) error = "กรุณากรอกข้อมูลช่องแรก"
            else if (module == "รายรับ–รายจ่าย" && !values[0].contains("รายรับ", true) && !values[0].contains("รายจ่าย", true)) error = "ประเภทต้องระบุว่า รายรับ หรือ รายจ่าย"
            else onConfirm(Entry(existing?.id ?: UUID.randomUUID().toString(), values.toList()))
        }) { Text("บันทึก") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("ยกเลิก") } })
}

@Composable
private fun ReportPage(jobs: Int, customers: Int, technicians: Int, income: Double, expense: Double, payroll: Double, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ กลับเมนูหลัก", color = Color(0xFF7DD3FC)) }
        Text("รายงานภาพรวม", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        ReportCard("งานติดตั้ง", "$jobs งาน")
        ReportCard("ลูกค้าและหน้างาน", "$customers ราย")
        ReportCard("ทีมช่าง", "$technicians คน")
        ReportCard("รายรับรวม", "${displayAmount(income)} บาท", Color(0xFF86EFAC))
        ReportCard("รายจ่ายรวม", "${displayAmount(expense)} บาท", Color(0xFFFCA5A5))
        ReportCard("ค่าแรงช่างรวม", "${displayAmount(payroll)} บาท", Color(0xFFFACC15))
        ReportCard("คงเหลือ (รายรับ - รายจ่าย)", "${displayAmount(income - expense)} บาท")
        Text("ยอดรายงานคำนวณจากข้อมูลที่บันทึกไว้ในเครื่องนี้", color = pale, fontSize = 12.sp)
    }
}

@Composable
private fun ReportCard(label: String, value: String, valueColor: Color = Color.White) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = blueCard)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = pale, modifier = Modifier.weight(1f), fontSize = 14.sp)
            Text(value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
