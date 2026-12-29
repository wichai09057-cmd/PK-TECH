package com.pktech.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class MenuItem(val title: String, val subtitle: String, val symbol: String)
private val navy = Color(0xFF071426)
private val cardBlue = Color(0xE6153553)
private val pale = Color(0xFFD4E4F2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF38BDF8), secondary = Color(0xFFFACC15),
                background = navy, surface = Color(0xFF12243B)
            )) { PkTechApp() }
        }
    }
}

@Composable
private fun PkTechApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pktech_login", android.content.Context.MODE_PRIVATE) }
    var savedPin by remember { mutableStateOf(prefs.getString("pin", null)) }
    var authenticated by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var page by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = com.pktech.app.R.drawable.pk_tech_bg),
            contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Color(0xB8071426)))
        if (!authenticated) {
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("PK TECH", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Text("ระบบบริหารงานช่าง โซลาร์เซลล์และไฟฟ้า", color = pale, fontSize = 14.sp)
                Spacer(Modifier.height(28.dp))
                Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xED102D48)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(if (savedPin == null) "ตั้งรหัสผ่านเข้าใช้งานครั้งแรก" else "เข้าสู่ระบบ", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text(if (savedPin == null) "กำหนด PIN 4–8 หลักสำหรับเข้าแอป" else "กรอกรหัส PIN เพื่อเข้าใช้งาน PK TECH", color = pale, fontSize = 14.sp)
                        OutlinedTextField(
                            value = pin, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { pin = it; error = "" } },
                            label = { Text("รหัส PIN") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (savedPin == null) {
                            OutlinedTextField(
                                value = confirmPin, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                                label = { Text("ยืนยันรหัส PIN") }, singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (error.isNotBlank()) Text(error, color = Color(0xFFFF9A9A), fontSize = 13.sp)
                        Button(
                            onClick = {
                                if (savedPin == null) {
                                    if (pin.length < 4) error = "กรุณาตั้ง PIN อย่างน้อย 4 หลัก"
                                    else if (pin != confirmPin) error = "รหัส PIN ไม่ตรงกัน"
                                    else { prefs.edit().putString("pin", pin).apply(); savedPin = pin; authenticated = true; pin = ""; confirmPin = "" }
                                } else if (pin == savedPin) { authenticated = true; error = ""; pin = "" }
                                else error = "รหัส PIN ไม่ถูกต้อง"
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(if (savedPin == null) "บันทึก PIN และเข้าใช้งาน" else "เข้าสู่ระบบ", fontSize = 16.sp) }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("PK TECH • ระบบบริหารงานช่าง", color = pale, fontSize = 12.sp)
            }
        } else if (page == null) {
            Dashboard(onOpen = { page = it }, onLogout = { authenticated = false })
        } else {
            DetailPage(title = page!!, onBack = { page = null })
        }
    }
}

@Composable
private fun Dashboard(onOpen: (String) -> Unit, onLogout: () -> Unit) {
    val menus = listOf(
        MenuItem("งานติดตั้ง", "สร้างและติดตามใบงาน", "🔧"),
        MenuItem("ลูกค้าและหน้างาน", "ข้อมูลติดต่อและสถานที่", "🏠"),
        MenuItem("ทีมช่าง", "รายชื่อและข้อมูลทีม", "👷"),
        MenuItem("ค่าแรงช่าง", "บันทึกวันทำงานและค่าแรง", "💰"),
        MenuItem("รายรับ–รายจ่าย", "บันทึกการเงินของกิจการ", "📒"),
        MenuItem("รายงาน", "สรุปงานและยอดการเงิน", "📊")
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("PK TECH", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("ระบบบริหารงานช่าง โซลาร์เซลล์และไฟฟ้า", color = pale, fontSize = 13.sp)
            }
            TextButton(onClick = onLogout) { Text("ออกจากระบบ", color = Color(0xFFFFD166), fontSize = 12.sp) }
        }
        Spacer(Modifier.height(16.dp))
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cardBlue), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("ยินดีต้อนรับ", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("PK TECH พร้อมเริ่มจัดการงานของคุณ", color = pale, fontSize = 15.sp)
                Text("เลือกเมนูด้านล่างเพื่อเปิดหน้าระบบ", color = pale, fontSize = 12.sp)
            }
        }
        Text("เมนูหลัก", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(menus) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 145.dp).clickable { onOpen(item.title) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xED142A45))
                ) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(item.symbol, fontSize = 28.sp)
                        Text(item.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, color = pale, fontSize = 12.sp)
                        Text("แตะเพื่อเปิด  ›", color = Color(0xFF7DD3FC), fontSize = 11.sp)
                    }
                }
            }
        }
        Text("PK TECH • เวอร์ชันปรับปรุง", color = pale, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun DetailPage(title: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        TextButton(onClick = onBack) { Text("‹ กลับหน้าเมนูหลัก", color = Color(0xFF7DD3FC), fontSize = 15.sp) }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xED102D48)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("เปิดหน้าเมนูสำเร็จ", color = Color(0xFF7DD3FC), fontSize = 17.sp)
                Text("หน้านี้เตรียมไว้สำหรับระบบ$title โดยจะเพิ่มแบบฟอร์มบันทึก แก้ไข และจัดเก็บข้อมูลในขั้นตอนพัฒนาถัดไป", color = pale, fontSize = 14.sp)
            }
        }
    }
}
