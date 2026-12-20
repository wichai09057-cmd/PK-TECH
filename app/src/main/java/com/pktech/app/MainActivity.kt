package com.pktech.app

import android.os.Bundle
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
    TEAM("ทีมช่าง"), FINANCE("รายรับ–รายจ่าย"), REPORTS("รายงาน"),
    OFFLINE("ข้อมูลออฟไลน์"), SETTINGS("ตั้งค่า")
}
private data class Job(val customer: String, val site: String, val detail: String, val team: String, val status: String)
private data class Customer(val name: String, val phone: String, val address: String)
private data class Member(val name: String, val role: String, val phone: String)
private data class Money(val title: String, val amount: Double, val type: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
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
    var page by remember { mutableStateOf(Page.HOME) }
    var role by remember { mutableStateOf("เจ้าของกิจการ") }
    val jobs = remember { mutableStateListOf<Job>() }
    val customers = remember { mutableStateListOf<Customer>() }
    val members = remember { mutableStateListOf<Member>() }
    val money = remember { mutableStateListOf<Money>() }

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
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xCC062B50)),
                        border = BorderStroke(1.5.dp, Color(0xFF36C8FF))
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("พลังงานสะอาด เพื่ออนาคตที่ยั่งยืน", color = Color(0xFFFFD447), style = MaterialTheme.typography.titleMedium)
                            Text("ระบบบริหารงานโซลาร์เซลล์และไฟฟ้า", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text("SOLAR ENERGY & ELECTRICAL", color = Color(0xFF9CEBFF), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text("สิทธิ์ผู้ใช้งาน")
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expanded = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.dp, Color(0xFF39BFFF))) { Text(role + "  ▾") }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            listOf("เจ้าของกิจการ", "หัวหน้าช่าง", "ช่างติดตั้ง").forEach {
                                DropdownMenuItem(text = { Text(it) }, onClick = { role = it; expanded = false })
                            }
                        }
                    }
                    SummaryCard("งานทั้งหมด", jobs.size.toString())
                    SummaryCard("ลูกค้า", customers.size.toString())
                    SummaryCard("ทีมช่าง", members.size.toString())
                    val income = money.filter { it.type == "รายรับ" }.sumOf { it.amount }
                    val expense = money.filter { it.type == "รายจ่าย" }.sumOf { it.amount }
                    SummaryCard("รายรับ / รายจ่าย / คงเหลือ", "${income.moneyText()} / ${expense.moneyText()} / ${(income-expense).moneyText()} บาท")
                    Page.entries.filter { it != Page.HOME }.forEach { p ->
                        OutlinedButton(onClick = { page = p }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.5.dp, Color(0xFF39BFFF))) { Text(p.label) }
                    }
                }
                Page.JOBS -> JobsPage(jobs, customers, members, role)
                Page.CUSTOMERS -> CustomersPage(customers, role)
                Page.TEAM -> TeamPage(members, role)
                Page.FINANCE -> FinancePage(money, role)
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
                    Text("หน้านี้แสดงข้อมูลที่อยู่ในหน่วยความจำของแอประหว่างเปิดใช้งาน")
                    Text("งาน: ${jobs.size}  •  ลูกค้า: ${customers.size}  •  ทีมช่าง: ${members.size}  •  รายการเงิน: ${money.size}")
                    Text("สถานะการซิงก์: ยังไม่ได้เชื่อมต่อเซิร์ฟเวอร์")
                    Text("หมายเหตุ: รุ่นนี้ยังไม่เก็บข้อมูลถาวรหลังปิดแอป และยังไม่ซิงก์ข้ามอุปกรณ์")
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
private fun SummaryCard(title: String, value: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xDD092747)), border = BorderStroke(1.dp, Color(0xFF35BFFF))) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun JobsPage(jobs: MutableList<Job>, customers: List<Customer>, members: List<Member>, role: String) {
    var customer by remember { mutableStateOf("") }
    var site by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var team by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("รอดำเนินการ") }
    Text("☀ ใบงานติดตั้ง", color = Color(0xFFFFD447), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(customer, { customer = it }, label = { Text("ชื่อลูกค้า") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(site, { site = it }, label = { Text("สถานที่ติดตั้ง") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(detail, { detail = it }, label = { Text("รายละเอียดงาน / ขนาดระบบ") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    OutlinedTextField(team, { team = it }, label = { Text("ทีมช่างผู้รับผิดชอบ") }, modifier = Modifier.fillMaxWidth())
    var statusMenu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { statusMenu = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.dp, Color(0xFF39BFFF))) { Text("สถานะ: $status") }
        DropdownMenu(statusMenu, { statusMenu = false }) {
            listOf("รอดำเนินการ", "มอบหมายแล้ว", "กำลังดำเนินงาน", "รออุปกรณ์", "เสร็จแล้ว", "ยกเลิก").forEach {
                DropdownMenuItem(text = { Text(it) }, onClick = { status = it; statusMenu = false })
            }
        }
    }
    Button(onClick = {
        if (customer.isNotBlank() && site.isNotBlank()) {
            jobs.add(0, Job(customer.trim(), site.trim(), detail.trim(), team.trim(), status))
            customer = ""; site = ""; detail = ""; team = ""; status = "รอดำเนินการ"
        }
    }, enabled = customer.isNotBlank() && site.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("บันทึกใบงาน") }
    Text("รายการงาน (${jobs.size})", style = MaterialTheme.typography.titleLarge)
    if (jobs.isEmpty()) Text("ยังไม่มีใบงาน")
    jobs.forEachIndexed { index, job ->
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B)), border = BorderStroke(1.dp, Color(0xFF258FD0))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${index+1}. ${job.customer}", style = MaterialTheme.typography.titleMedium)
                Text("สถานที่: ${job.site}")
                Text("รายละเอียด: ${job.detail.ifBlank { "-" }}")
                Text("ทีมช่าง: ${job.team.ifBlank { "ยังไม่มอบหมาย" }}")
                Text("สถานะ: ${job.status}")
                if (role != "ช่างติดตั้ง") TextButton(onClick = { jobs.removeAt(index) }) { Text("ลบรายการ") }
            }
        }
    }
}

@Composable
private fun CustomersPage(customers: MutableList<Customer>, role: String) {
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var address by remember { mutableStateOf("") }
    Text("👥 ทะเบียนลูกค้าและหน้างาน", color = Color(0xFF75E34A), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(name, { name = it }, label = { Text("ชื่อลูกค้า") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(phone, { phone = it }, label = { Text("เบอร์โทรศัพท์") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(address, { address = it }, label = { Text("ที่อยู่ / พิกัดหน้างาน") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    Button(onClick = { if (name.isNotBlank()) { customers.add(0, Customer(name.trim(), phone.trim(), address.trim())); name=""; phone=""; address="" } }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("บันทึกลูกค้า") }
    Text("ลูกค้าทั้งหมด: ${customers.size}", style = MaterialTheme.typography.titleLarge)
    customers.forEach { c -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(c.name, style = MaterialTheme.typography.titleMedium); Text("โทร: ${c.phone.ifBlank { "-" }}"); Text("ที่อยู่: ${c.address.ifBlank { "-" }}") } } }
}

@Composable
private fun TeamPage(members: MutableList<Member>, role: String) {
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var memberRole by remember { mutableStateOf("ช่างติดตั้ง") }
    Text("🛠 จัดการทีมช่าง", color = Color(0xFFB78BFF), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(name, { name = it }, label = { Text("ชื่อ-นามสกุล") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(phone, { phone = it }, label = { Text("เบอร์โทรศัพท์") }, modifier = Modifier.fillMaxWidth())
    var menu by remember { mutableStateOf(false) }
    Box { OutlinedButton(onClick = { menu = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DDEFF)), border = BorderStroke(1.dp, Color(0xFF39BFFF))) { Text("ตำแหน่ง: $memberRole") }; DropdownMenu(menu, { menu=false }) { listOf("เจ้าของกิจการ","หัวหน้าช่าง","ช่างติดตั้ง").forEach { DropdownMenuItem(text={Text(it)}, onClick={ memberRole=it; menu=false }) } } }
    Button(onClick = { if (name.isNotBlank()) { members.add(0, Member(name.trim(), memberRole, phone.trim())); name=""; phone="" } }, enabled = name.isNotBlank() && role == "เจ้าของกิจการ", modifier = Modifier.fillMaxWidth()) { Text("เพิ่มสมาชิกทีม") }
    if (role != "เจ้าของกิจการ") Text("เฉพาะเจ้าของกิจการเท่านั้นที่เพิ่มสมาชิกได้")
    members.forEach { m -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(m.name, style=MaterialTheme.typography.titleMedium); Text(m.role); Text(m.phone) } } }
}

@Composable
private fun FinancePage(items: MutableList<Money>, role: String) {
    var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }; var type by remember { mutableStateOf("รายรับ") }
    Text("฿ รายรับ–รายจ่าย", color = Color(0xFFFFD447), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(title, { title=it }, label={Text("รายการ เช่น รับมัดจำ / ค่าอุปกรณ์")}, modifier=Modifier.fillMaxWidth())
    OutlinedTextField(amount, { amount=it.filter { ch -> ch.isDigit() || ch == '.' } }, label={Text("จำนวนเงิน (บาท)")}, modifier=Modifier.fillMaxWidth())
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(selected=type=="รายรับ", onClick={type="รายรับ"}, label={Text("รายรับ")})
        FilterChip(selected=type=="รายจ่าย", onClick={type="รายจ่าย"}, label={Text("รายจ่าย")})
    }
    Button(onClick={ { val value=amount.toDoubleOrNull(); if(title.isNotBlank() && value!=null && value>0) { items.add(0, Money(title.trim(),value,type)); title=""; amount="" } } }, enabled=title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0)>0 && role=="เจ้าของกิจการ", modifier=Modifier.fillMaxWidth()) { Text("บันทึกรายการ") }
    if (role != "เจ้าของกิจการ") Text("เฉพาะเจ้าของกิจการเท่านั้นที่บันทึกบัญชีได้")
    items.forEach { m -> Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement=Arrangement.SpaceBetween) { Column { Text(m.title, style=MaterialTheme.typography.titleMedium); Text(m.type) }; Text("${m.amount.moneyText()} บาท") } } }
}

private fun Double.moneyText(): String = "%,.2f".format(this)
