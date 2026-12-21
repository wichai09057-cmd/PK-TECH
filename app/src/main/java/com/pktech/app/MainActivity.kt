package com.pktech.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

private enum class Page(val label: String) {
    HOME("ภาพรวม"), JOBS("งานติดตั้ง"), CUSTOMERS("ลูกค้า/หน้างาน"),
    TEAM("ทีมช่าง"), PAYROLL("เงินรายวันพนักงาน"), FINANCE("รายรับ–รายจ่าย"), REPORTS("รายงาน"),
    OFFLINE("ข้อมูลออฟไลน์"), SETTINGS("ตั้งค่า")
}
data class Job(val customer: String, val site: String, val detail: String, val team: String, val status: String)
data class Customer(val name: String, val phone: String, val address: String, val lineId: String = "", val otherContact: String = "", val mapUrl: String = "")
data class Member(val name: String, val role: String, val phone: String, val lineId: String = "")
data class Money(val title: String, val amount: Double, val type: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                typography = Typography().let { t ->
                    t.copy(
                        displayLarge = t.displayLarge.copy(fontSize = t.displayLarge.fontSize * 1.12f),
                        displayMedium = t.displayMedium.copy(fontSize = t.displayMedium.fontSize * 1.12f),
                        displaySmall = t.displaySmall.copy(fontSize = t.displaySmall.fontSize * 1.12f),
                        headlineLarge = t.headlineLarge.copy(fontSize = t.headlineLarge.fontSize * 1.12f),
                        headlineMedium = t.headlineMedium.copy(fontSize = t.headlineMedium.fontSize * 1.12f),
                        headlineSmall = t.headlineSmall.copy(fontSize = t.headlineSmall.fontSize * 1.12f),
                        titleLarge = t.titleLarge.copy(fontSize = t.titleLarge.fontSize * 1.12f),
                        titleMedium = t.titleMedium.copy(fontSize = t.titleMedium.fontSize * 1.12f),
                        titleSmall = t.titleSmall.copy(fontSize = t.titleSmall.fontSize * 1.12f),
                        bodyLarge = t.bodyLarge.copy(fontSize = t.bodyLarge.fontSize * 1.12f),
                        bodyMedium = t.bodyMedium.copy(fontSize = t.bodyMedium.fontSize * 1.12f),
                        bodySmall = t.bodySmall.copy(fontSize = t.bodySmall.fontSize * 1.12f),
                        labelLarge = t.labelLarge.copy(fontSize = t.labelLarge.fontSize * 1.12f),
                        labelMedium = t.labelMedium.copy(fontSize = t.labelMedium.fontSize * 1.12f),
                        labelSmall = t.labelSmall.copy(fontSize = t.labelSmall.fontSize * 1.12f)
                    )
                },
                colorScheme = darkColorScheme(
                    primary = Color(0xFF35C8FF),
                    secondary = Color(0xFF75E34A),
                    tertiary = Color(0xFFFFD447),
                    background = Color(0xFF071426),
                    surface = Color(0xFF10233D),
                    onPrimary = Color(0xFF03111F),
                    onBackground = Color(0xFFF4F8FF),
                    onSurface = Color(0xFFF4F8FF)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent, contentColor = Color.White) {
                    PkTechApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PkTechApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var page by remember { mutableStateOf(Page.HOME) }
    var role by remember { mutableStateOf("เจ้าของกิจการ") }
    val jobs = remember { mutableStateListOf<Job>().apply { addAll(LocalStore.loadJobs(context)) } }
    val customers = remember { mutableStateListOf<Customer>().apply { addAll(LocalStore.loadCustomers(context)) } }
    val members = remember { mutableStateListOf<Member>().apply { addAll(LocalStore.loadMembers(context)) } }
    val money = remember { mutableStateListOf<Money>().apply { addAll(LocalStore.loadMoney(context)) } }

    BackHandler(enabled = page != Page.HOME) { page = Page.HOME }
    Box(Modifier.fillMaxSize()) {
        // Use a bundled VectorDrawable background: no bitmap decoding and no network dependency.
        Image(
            painter = painterResource(id = R.drawable.pk_tech_bg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(Modifier.fillMaxSize().background(Color(0x2205162D)))
        Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("☀ PK TECH  •  ${page.label}", color = Color(0xFFF7FBFF), style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xE6071730)),
                navigationIcon = {
                    if (page != Page.HOME) TextButton(colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0757A8), contentColor = Color.White), onClick = { page = Page.HOME }) { Text("กลับ") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (page) {
                Page.HOME -> {
                    // หน้าหลักใช้รูปแบบภาพที่ 1 เป็นเมนูหลักของแอป
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xB9062345)), border = BorderStroke(1.5.dp, Color(0xFF35C8FF))) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("☀ PK TECH", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                            Text("SOLAR ENERGY & ELECTRICAL", color = Color(0xFF8DE7FF), style = MaterialTheme.typography.labelLarge)
                            Text("พลังงานสะอาด เพื่ออนาคตที่ยั่งยืน", color = Color(0xFFFFD447), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text("สิทธิ์ผู้ใช้งาน", color = Color.White)
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expanded = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.dp, Color(0xFF39BFFF))) { Text(role + "  ▾") }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            listOf("เจ้าของกิจการ", "หัวหน้าช่าง", "ช่างติดตั้ง").forEach {
                                DropdownMenuItem(text = { Text(it) }, onClick = { role = it; expanded = false })
                            }
                        }
                    }
                    val income = money.filter { it.type == "รายรับ" }.sumOf { it.amount }
                    val expense = money.filter { it.type == "รายจ่าย" }.sumOf { it.amount }
                    MenuSummaryCard("📋", "งานทั้งหมด", jobs.size.toString(), Color(0xFF20BFFF))
                    MenuSummaryCard("👥", "ลูกค้า", customers.size.toString(), Color(0xFF62DF57))
                    MenuSummaryCard("🛠", "ทีมช่าง", members.size.toString(), Color(0xFFB78BFF))
                    MenuSummaryCard("฿", "รายรับ / รายจ่าย / คงเหลือ", "${income.moneyText()} / ${expense.moneyText()} / ${(income-expense).moneyText()} บาท", Color(0xFFFFD447))
                    Text("เมนูหลัก", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    MenuCard("🔧", "งานติดตั้ง", "สร้างใบงานและติดตามสถานะ", Color(0xFF20BFFF)) { page = Page.JOBS }
                    MenuCard("👥", "ลูกค้า/หน้างาน", "จัดเก็บข้อมูลลูกค้าและสถานที่", Color(0xFF62DF57)) { page = Page.CUSTOMERS }
                    MenuCard("🛠", "ทีมช่าง", "จัดการสมาชิกและผู้รับผิดชอบ", Color(0xFFB78BFF)) { page = Page.TEAM }
                    MenuCard("🗓", "เงินรายวันพนักงาน", "ตั้งค่าแรง ลงวันทำงานและวันหยุด", Color(0xFF75E34A)) { page = Page.PAYROLL }
                    MenuCard("💰", "รายรับ–รายจ่าย", "บันทึกและตรวจสอบการเงิน", Color(0xFFFFD447)) { page = Page.FINANCE }
                    MenuCard("📊", "รายงาน", "ดูสรุปผลการดำเนินงาน", Color(0xFF20BFFF)) { page = Page.REPORTS }
                    MenuCard("📱", "ข้อมูลออฟไลน์", "ตรวจสอบข้อมูลในเครื่อง", Color(0xFF62DF57)) { page = Page.OFFLINE }
                    MenuCard("⚙", "ตั้งค่า", "ข้อมูลแอปและสิทธิ์ผู้ใช้งาน", Color(0xFFFFD447)) { page = Page.SETTINGS }
                }
                Page.JOBS -> JobsPage(context, jobs, customers, members, role)
                Page.CUSTOMERS -> CustomersPage(context, customers, role)
                Page.TEAM -> TeamPage(context, members, role)
                Page.PAYROLL -> PayrollPage(context, members, role)
                Page.FINANCE -> FinancePage(context, money, role)
                Page.REPORTS -> {
                    val income = money.filter { it.type == "รายรับ" }.sumOf { it.amount }
                    val expense = money.filter { it.type == "รายจ่าย" }.sumOf { it.amount }
                    Text("สรุปผลประกอบการ", style = MaterialTheme.typography.headlineSmall)
                    SummaryCard("รายรับรวม", "${income.moneyText()} บาท")
                    SummaryCard("รายจ่ายรวม", "${expense.moneyText()} บาท")
                    SummaryCard("ยอดคงเหลือ", "${(income-expense).moneyText()} บาท")
                    SummaryCard("จำนวนงาน", jobs.size.toString())
                    SummaryCard("งานที่เสร็จแล้ว", jobs.count { it.status == "เสร็จแล้ว" }.toString())
                }
                Page.OFFLINE -> {
                    Text("การจัดเก็บข้อมูล", style = MaterialTheme.typography.headlineSmall)
                    Text("ข้อมูลถูกบันทึกไว้ในเครื่องและโหลดกลับเมื่อเปิดแอปใหม่")
                    Text("งาน: ${jobs.size}  •  ลูกค้า: ${customers.size}  •  ทีมช่าง: ${members.size}  •  รายการเงิน: ${money.size}")
                    Text("สถานะการซิงก์: ยังไม่ได้เชื่อมต่อเซิร์ฟเวอร์")
                    Text("หมายเหตุ: ข้อมูลในเครื่องยังไม่ได้เข้ารหัส และยังไม่ซิงก์ข้ามอุปกรณ์")
                }
                Page.SETTINGS -> {
                    Text("ตั้งค่าแอป", style = MaterialTheme.typography.headlineSmall)
                    Text("บทบาทปัจจุบัน: $role")
                    Text("ชื่อแอป: PK TECH")
                    Text("เวอร์ชัน: รุ่นพัฒนาทดสอบ")
                    Text("ระบบบัญชีและสิทธิ์จริงต้องเชื่อมบริการยืนยันตัวตนก่อนใช้งานจริง")
                }
            }
        }
        }
    }
}

@Composable
private fun MenuSummaryCard(icon: String, title: String, value: String, accent: Color) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xD9082B50)), border = BorderStroke(1.dp, accent)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(icon, color = accent, style = MaterialTheme.typography.headlineMedium)
            Column(Modifier.weight(1f)) {
                Text(title, color = Color(0xFFEAF7FF), style = MaterialTheme.typography.titleMedium)
                Text(value, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun MenuCard(icon: String, title: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xD9082444)), border = BorderStroke(1.5.dp, accent)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
            Text(icon, color = accent, style = MaterialTheme.typography.headlineLarge)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, color = Color(0xFFBBD4E8), style = MaterialTheme.typography.bodySmall)
            }
            Text("›", color = accent, style = MaterialTheme.typography.headlineLarge)
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xDD092747)), border = BorderStroke(1.dp, Color(0xFF35BFFF))) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun JobsPage(context: android.content.Context, jobs: MutableList<Job>, customers: List<Customer>, members: List<Member>, role: String) {
    var customer by remember { mutableStateOf("") }
    var site by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var team by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("รอดำเนินการ") }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var deleteIndex by remember { mutableStateOf<Int?>(null) }
    var statusMenu by remember { mutableStateOf(false) }
    var teamMenu by remember { mutableStateOf(false) }
    val statusOptions = listOf("รอดำเนินการ", "มอบหมายแล้ว", "กำลังดำเนินงาน", "รออุปกรณ์", "เสร็จแล้ว", "ยกเลิก")
    Text("☀ ใบงานติดตั้ง", color = Color(0xFFFFD447), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(customer, { customer = it }, label = { Text("ชื่อลูกค้า") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(site, { site = it }, label = { Text("สถานที่ติดตั้ง") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(detail, { detail = it }, label = { Text("รายละเอียดงาน / ขนาดระบบ") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    OutlinedTextField(team, { team = it }, label = { Text("ทีมช่างผู้รับผิดชอบ") }, modifier = Modifier.fillMaxWidth())
    Box {
        OutlinedButton(onClick = { statusMenu = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.dp, Color(0xFF39BFFF))) { Text("สถานะ: $status") }
        DropdownMenu(statusMenu, { statusMenu = false }) {
            statusOptions.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { status = option; statusMenu = false }) }
        }
    }
    Button(onClick = {
        if (customer.isNotBlank() && site.isNotBlank()) {
            jobs.add(0, Job(customer.trim(), site.trim(), detail.trim(), team.trim(), status))
            LocalStore.saveJobs(context, jobs)
            customer = ""; site = ""; detail = ""; team = ""; status = "รอดำเนินการ"
        }
    }, enabled = customer.isNotBlank() && site.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("บันทึกใบงาน") }
    Text("รายการงาน (${jobs.size})", style = MaterialTheme.typography.titleLarge)
    if (jobs.isEmpty()) Text("ยังไม่มีใบงาน")
    jobs.forEachIndexed { index, job ->
        Card(Modifier.fillMaxWidth().clickable { selectedIndex = index }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B)), border = BorderStroke(1.dp, if (selectedIndex == index) Color(0xFFFFD447) else Color(0xFF258FD0))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${index + 1}. ${job.customer}", style = MaterialTheme.typography.titleMedium)
                Text("สถานที่: ${job.site}")
                Text("ทีมช่าง: ${job.team.ifBlank { "ยังไม่มอบหมาย" }}")
                Text("สถานะ: ${job.status}", color = if (job.status == "เสร็จแล้ว") Color(0xFF75E34A) else Color(0xFFFFD447))
                Text("แตะเพื่อเปิดใบงานและดำเนินการ  ›", color = Color(0xFF8DE7FF), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val activeIndex = selectedIndex
    if (activeIndex != null && activeIndex in jobs.indices) {
        val job = jobs[activeIndex]
        AlertDialog(onDismissRequest = { selectedIndex = null }, title = { Text("ใบงาน: ${job.customer}") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("สถานที่ติดตั้ง: ${job.site}")
                Text("รายละเอียด: ${job.detail.ifBlank { "-" }}")
                Text("ทีมช่าง: ${job.team.ifBlank { "ยังไม่มอบหมาย" }}")
                Text("สถานะปัจจุบัน: ${job.status}")
                if (role != "ช่างติดตั้ง") {
                    Box {
                        OutlinedButton(onClick = { statusMenu = true }) { Text("เปลี่ยนสถานะ") }
                        DropdownMenu(statusMenu, { statusMenu = false }) {
                            statusOptions.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = {
                                jobs[activeIndex] = job.copy(status = option); LocalStore.saveJobs(context, jobs); statusMenu = false
                            }) }
                        }
                    }
                    if (members.isNotEmpty()) Box {
                        OutlinedButton(onClick = { teamMenu = true }) { Text("มอบหมายทีมช่าง") }
                        DropdownMenu(teamMenu, { teamMenu = false }) {
                            members.forEach { member -> DropdownMenuItem(text = { Text(member.name) }, onClick = {
                                jobs[activeIndex] = job.copy(team = member.name, status = if (job.status == "รอดำเนินการ") "มอบหมายแล้ว" else job.status)
                                LocalStore.saveJobs(context, jobs); teamMenu = false
                            }) }
                        }
                    }
                }
                if (role != "เจ้าของกิจการ") Text("การลบใบงานทำได้โดยเจ้าของกิจการเท่านั้น")
            }
        }, confirmButton = { TextButton(onClick = { selectedIndex = null }) { Text("ปิด") } }, dismissButton = {
            if (role == "เจ้าของกิจการ") TextButton(onClick = { deleteIndex = activeIndex; selectedIndex = null }) { Text("ลบใบงาน", color = Color(0xFFFF8A80)) }
        })
    }
    val pendingDelete = deleteIndex
    if (pendingDelete != null && pendingDelete in jobs.indices) AlertDialog(onDismissRequest = { deleteIndex = null }, title = { Text("ยืนยันการลบใบงาน") }, text = { Text("ต้องการลบใบงานของ ${jobs[pendingDelete].customer} หรือไม่?") }, confirmButton = {
        TextButton(onClick = { jobs.removeAt(pendingDelete); LocalStore.saveJobs(context, jobs); deleteIndex = null }) { Text("ยืนยันลบ", color = Color(0xFFFF8A80)) }
    }, dismissButton = { TextButton(onClick = { deleteIndex = null }) { Text("ยกเลิก") } })
}

@Composable
private fun CustomersPage(context: android.content.Context, customers: MutableList<Customer>, role: String) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var lineId by remember { mutableStateOf("") }
    var otherContact by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var mapUrl by remember { mutableStateOf("") }
    Text("👥 ทะเบียนลูกค้าและหน้างาน", color = Color(0xFF75E34A), style = MaterialTheme.typography.headlineSmall)
    Text("บันทึกที่อยู่และลิงก์พิกัด Google Maps ของบ้านลูกค้าหรือจุดติดตั้ง", color = Color(0xFFBBD4E8))
    OutlinedTextField(name, { name = it }, label = { Text("ชื่อลูกค้า") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(phone, { phone = it }, label = { Text("เบอร์โทรศัพท์") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(lineId, { lineId = it }, label = { Text("LINE ID / ลิงก์ LINE") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(otherContact, { otherContact = it }, label = { Text("ช่องทางติดต่ออื่น เช่น Facebook / อีเมล") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(address, { address = it }, label = { Text("ที่อยู่บ้านลูกค้า / สถานที่ติดตั้ง") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    OutlinedTextField(mapUrl, { mapUrl = it }, label = { Text("ลิงก์พิกัด Google Maps (วางลิงก์แชร์)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    Text("วิธีใช้: เปิด Google Maps ที่หน้างาน → แตะหมุด → แชร์ → คัดลอกลิงก์ แล้วนำมาวางในช่องพิกัด", color = Color(0xFFBBD4E8), style = MaterialTheme.typography.bodySmall)
    Button(onClick = {
        if (name.isNotBlank()) {
            customers.add(0, Customer(name.trim(), phone.trim(), address.trim(), lineId.trim(), otherContact.trim(), mapUrl.trim()))
            LocalStore.saveCustomers(context, customers)
            name = ""; phone = ""; lineId = ""; otherContact = ""; address = ""; mapUrl = ""
        }
    }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("บันทึกลูกค้า / หน้างาน") }
    Text("ลูกค้าทั้งหมด: ${customers.size}", style = MaterialTheme.typography.titleLarge)
    if (customers.isEmpty()) Text("ยังไม่มีข้อมูลลูกค้า")
    customers.forEach { c ->
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B)), border = BorderStroke(1.dp, Color(0xFF258FD0))) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(c.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("ที่อยู่: ${c.address.ifBlank { "-" }}", color = Color(0xFFBBD4E8))
                if (c.mapUrl.isNotBlank() || c.address.isNotBlank()) {
                    TextButton(onClick = {
                        val destination = c.mapUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                            ?: "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(c.address)
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(destination)))
                    }) { Text("📍 เปิดพิกัด / นำทาง Google Maps", color = Color(0xFF75E34A)) }
                }
                if (c.phone.isNotBlank()) TextButton(onClick = { dialPhone(context, c.phone) }) { Text("☎ โทร ${c.phone}") }
                if (c.lineId.isNotBlank()) TextButton(onClick = { openLine(context, c.lineId) }) { Text("LINE: ${c.lineId}", color = Color(0xFF75E34A)) }
                if (c.otherContact.isNotBlank()) Text("ช่องทางอื่น: ${c.otherContact}")
            }
        }
    }
}

@Composable
private fun TeamPage(context: android.content.Context, members: MutableList<Member>, role: String) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var lineId by remember { mutableStateOf("") }
    var memberRole by remember { mutableStateOf("ช่างติดตั้ง") }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var deleteIndex by remember { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    val canManage = role == "เจ้าของกิจการ"

    Text("🛠 จัดการทีมช่าง", color = Color(0xFFB78BFF), style = MaterialTheme.typography.headlineSmall)

    if (editingIndex == null) {
        OutlinedTextField(name, { name = it }, label = { Text("ชื่อ-นามสกุล") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text("เบอร์โทรศัพท์") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(lineId, { lineId = it }, label = { Text("LINE ID / ลิงก์ LINE") }, modifier = Modifier.fillMaxWidth())
        Box {
            OutlinedButton(onClick = { menu = true }, enabled = canManage, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.dp, Color(0xFF39BFFF))) { Text("ตำแหน่ง: $memberRole") }
            DropdownMenu(menu, { menu = false }) {
                listOf("เจ้าของกิจการ", "หัวหน้าช่าง", "ช่างติดตั้ง").forEach {
                    DropdownMenuItem(text = { Text(it) }, onClick = { memberRole = it; menu = false })
                }
            }
        }
        Button(
            onClick = {
                if (name.isNotBlank() && canManage) {
                    members.add(0, Member(name.trim(), memberRole, phone.trim(), lineId.trim()))
                    LocalStore.saveMembers(context, members)
                    name = ""; phone = ""; lineId = ""; memberRole = "ช่างติดตั้ง"
                }
            },
            enabled = canManage && name.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("เพิ่มสมาชิกทีม") }
    }

    if (!canManage) Text("เฉพาะเจ้าของกิจการเท่านั้นที่เพิ่ม แก้ไข หรือลบสมาชิกทีมได้")
    Text("สมาชิกทีมทั้งหมด: ${members.size}", style = MaterialTheme.typography.titleLarge)
    if (members.isEmpty()) Text("ยังไม่มีสมาชิกทีมช่าง")

    members.forEachIndexed { index, member ->
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B)), border = BorderStroke(1.dp, Color(0xFF258FD0))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(member.name, style = MaterialTheme.typography.titleMedium, color = Color(0xFF75D8FF),
                    modifier = Modifier.clickable(enabled = member.phone.isNotBlank()) { dialPhone(context, member.phone) })
                Text("ตำแหน่ง: ${member.role}")
                if (member.phone.isNotBlank()) {
                    TextButton(onClick = { dialPhone(context, member.phone) }) { Text("☎ ${member.phone}  •  แตะเพื่อโทร", color = Color(0xFF75D8FF)) }
                } else Text("โทรศัพท์: -")
                if (member.lineId.isNotBlank()) TextButton(onClick = { openLine(context, member.lineId) }) { Text("LINE: ${member.lineId}", color = Color(0xFF75E34A)) }
                if (canManage) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            editingIndex = index
                            name = member.name
                            phone = member.phone
                            lineId = member.lineId
                            memberRole = member.role
                        }) { Text("แก้ไข") }
                        OutlinedButton(onClick = { deleteIndex = index }) { Text("ลบ", color = Color(0xFFFF8A80)) }
                    }
                }
            }
        }
    }

    val activeEdit = editingIndex
    if (activeEdit != null && activeEdit in members.indices && canManage) {
        AlertDialog(
            onDismissRequest = { editingIndex = null },
            title = { Text("แก้ไขข้อมูลทีมช่าง") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("ชื่อ-นามสกุล") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(phone, { phone = it }, label = { Text("เบอร์โทรศัพท์") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(lineId, { lineId = it }, label = { Text("LINE ID / ลิงก์ LINE") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Box {
                        OutlinedButton(onClick = { menu = true }) { Text("ตำแหน่ง: $memberRole") }
                        DropdownMenu(menu, { menu = false }) {
                            listOf("เจ้าของกิจการ", "หัวหน้าช่าง", "ช่างติดตั้ง").forEach {
                                DropdownMenuItem(text = { Text(it) }, onClick = { memberRole = it; menu = false })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && activeEdit in members.indices) {
                        members[activeEdit] = Member(name.trim(), memberRole, phone.trim(), lineId.trim())
                        LocalStore.saveMembers(context, members)
                        editingIndex = null
                        name = ""; phone = ""; lineId = ""; memberRole = "ช่างติดตั้ง"; menu = false
                    }
                }, enabled = name.isNotBlank()) { Text("บันทึก") }
            },
            dismissButton = {
                TextButton(onClick = { editingIndex = null; name = ""; phone = ""; lineId = ""; memberRole = "ช่างติดตั้ง"; menu = false }) { Text("ยกเลิก") }
            }
        )
    }

    val pendingDelete = deleteIndex
    if (pendingDelete != null && pendingDelete in members.indices) {
        AlertDialog(
            onDismissRequest = { deleteIndex = null },
            title = { Text("ยืนยันการลบสมาชิก") },
            text = { Text("ต้องการลบ ${members[pendingDelete].name} ออกจากทีมช่างหรือไม่?") },
            confirmButton = {
                TextButton(onClick = {
                    members.removeAt(pendingDelete)
                    LocalStore.saveMembers(context, members)
                    if (editingIndex == pendingDelete) {
                        editingIndex = null; name = ""; phone = ""; lineId = ""; memberRole = "ช่างติดตั้ง"
                    } else if (editingIndex != null && editingIndex!! > pendingDelete) {
                        editingIndex = editingIndex!! - 1
                    }
                    deleteIndex = null
                }) { Text("ยืนยันลบ", color = Color(0xFFFF8A80)) }
            },
            dismissButton = { TextButton(onClick = { deleteIndex = null }) { Text("ยกเลิก") } }
        )
    }
}
@Composable
private fun FinancePage(context: android.content.Context, items: MutableList<Money>, role: String) {
    var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }; var type by remember { mutableStateOf("รายรับ") }
    Text("฿ รายรับ–รายจ่าย", color = Color(0xFFFFD447), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(title, { title=it }, label={Text("รายการ เช่น รับมัดจำ / ค่าอุปกรณ์")}, modifier=Modifier.fillMaxWidth())
    OutlinedTextField(amount, { amount=it.filter { ch -> ch.isDigit() || ch == '.' } }, label={Text("จำนวนเงิน (บาท)")}, modifier=Modifier.fillMaxWidth())
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(selected=type=="รายรับ", onClick={type="รายรับ"}, label={Text("รายรับ")})
        FilterChip(selected=type=="รายจ่าย", onClick={type="รายจ่าย"}, label={Text("รายจ่าย")})
    }
    Button(onClick = { val value = amount.trim().replace(",", "").toDoubleOrNull(); if (title.isNotBlank() && value != null && value > 0.0 && role == "เจ้าของกิจการ") { items.add(0, Money(title.trim(), value, type)); LocalStore.saveMoney(context, items); title = ""; amount = "" } }, enabled = title.isNotBlank() && (amount.trim().replace(",", "").toDoubleOrNull() ?: 0.0) > 0.0 && role == "เจ้าของกิจการ", modifier = Modifier.fillMaxWidth()) { Text("บันทึกรายการ") }
    if (role != "เจ้าของกิจการ") Text("เฉพาะเจ้าของกิจการเท่านั้นที่บันทึกบัญชีได้")
    items.forEach { m -> Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement=Arrangement.SpaceBetween) { Column { Text(m.title, style=MaterialTheme.typography.titleMedium); Text(m.type) }; Text("${m.amount.moneyText()} บาท") } } }
}

private fun Double.moneyText(): String = "%,.2f".format(this)


private fun dialPhone(context: android.content.Context, phone: String) {
    val number = phone.trim()
    if (number.isNotBlank()) {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
    }
}

private fun openLine(context: android.content.Context, lineId: String) {
    val id = lineId.trim().removePrefix("@")
    if (id.isNotBlank()) {
        val url = if (id.startsWith("http://") || id.startsWith("https://")) id else "https://line.me/R/ti/p/~" + Uri.encode(id)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
