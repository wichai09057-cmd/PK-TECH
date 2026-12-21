package com.pktech.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

data class WageSettings(
    val mode: String = "รายบุคคล",
    val standardRate: Double = 0.0,
    val employeeRates: Map<String, Double> = emptyMap()
)
data class AttendanceRecord(
    val employeeName: String,
    val date: String,
    val status: String,
    val otHours: Double = 0.0,
    val extra: Double = 0.0,
    val advance: Double = 0.0,
    val deduction: Double = 0.0
)

@Composable
fun PayrollPage(context: Context, members: List<Member>, role: String) {
    var settings by remember { mutableStateOf(LocalStore.loadWageSettings(context)) }
    val records = remember { mutableStateListOf<AttendanceRecord>().apply { addAll(LocalStore.loadAttendance(context)) } }
    var employee by remember { mutableStateOf(members.firstOrNull()?.name ?: "") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var status by remember { mutableStateOf("ทำงาน") }
    var ot by remember { mutableStateOf("0") }
    var extra by remember { mutableStateOf("0") }
    var advance by remember { mutableStateOf("0") }
    var deduction by remember { mutableStateOf("0") }
    var rateText by remember { mutableStateOf(settings.standardRate.toString().removeSuffix(".0")) }
    var month by remember { mutableStateOf(YearMonth.now().toString()) }
    var employeeMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    val canManage = role == "เจ้าของกิจการ"
    val currentRate = if (settings.mode == "เท่ากันทุกคน") settings.standardRate else settings.employeeRates[employee] ?: 0.0
    val monthly = records.filter { it.date.startsWith(month) }
    val workDays = monthly.count { it.status == "ทำงาน" }
    val baseTotal = monthly.filter { it.status == "ทำงาน" }.sumOf { rec ->
        val rate = if (settings.mode == "เท่ากันทุกคน") settings.standardRate else settings.employeeRates[rec.employeeName] ?: 0.0
        rate
    }
    val extrasTotal = monthly.sumOf { it.otHours * (if (settings.mode == "เท่ากันทุกคน") settings.standardRate else settings.employeeRates[it.employeeName] ?: 0.0) / 8.0 + it.extra }
    val advancesTotal = monthly.sumOf { it.advance }
    val deductionsTotal = monthly.sumOf { it.deduction }

    Text("🗓 ระบบเงินรายวันพนักงาน", color = Color(0xFF75E34A), style = MaterialTheme.typography.headlineSmall)
    if (!canManage) Text("ดูข้อมูลได้ แต่การตั้งค่าและบันทึกข้อมูลทำได้โดยเจ้าของกิจการเท่านั้น", color = Color(0xFFFFD447))
    Text("ตั้งค่ารูปแบบค่าแรง", style = MaterialTheme.typography.titleLarge)
    Box {
        OutlinedButton(onClick = { modeMenu = true }, enabled = canManage) { Text("รูปแบบ: ${settings.mode}  ▾") }
        DropdownMenu(modeMenu, { modeMenu = false }) {
            listOf("รายบุคคล", "เท่ากันทุกคน").forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = {
                    settings = settings.copy(mode = option); LocalStore.saveWageSettings(context, settings); modeMenu = false
                })
            }
        }
    }
    if (settings.mode == "เท่ากันทุกคน") {
        OutlinedTextField(rateText, { rateText = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("ค่าแรงมาตรฐานต่อวัน (บาท)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage)
        Button(onClick = {
            val rate = rateText.toDoubleOrNull() ?: 0.0
            settings = settings.copy(standardRate = rate); LocalStore.saveWageSettings(context, settings)
        }, enabled = canManage && (rateText.toDoubleOrNull() ?: -1.0) >= 0.0, modifier = Modifier.fillMaxWidth()) { Text("บันทึกค่าแรงมาตรฐาน") }
    } else {
        if (members.isEmpty()) Text("กรุณาเพิ่มรายชื่อพนักงานในเมนูทีมช่างก่อน")
        members.forEach { member ->
            var individualRate by remember(member.name, settings.employeeRates[member.name]) { mutableStateOf((settings.employeeRates[member.name] ?: 0.0).toString().removeSuffix(".0")) }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B)), border = BorderStroke(1.dp, Color(0xFF258FD0))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(member.name, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(individualRate, { individualRate = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("ค่าแรงต่อวัน (บาท)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage)
                    Button(onClick = {
                        val rate = individualRate.toDoubleOrNull() ?: 0.0
                        settings = settings.copy(employeeRates = settings.employeeRates + (member.name to rate))
                        LocalStore.saveWageSettings(context, settings)
                    }, enabled = canManage && (individualRate.toDoubleOrNull() ?: -1.0) >= 0.0) { Text("บันทึกค่าแรง") }
                }
            }
        }
    }

    Divider(color = Color(0xFF258FD0))
    Text("ลงวันทำงาน / วันหยุด", style = MaterialTheme.typography.titleLarge)
    Box {
        OutlinedButton(onClick = { employeeMenu = true }, enabled = canManage && members.isNotEmpty()) { Text("พนักงาน: ${employee.ifBlank { "เลือกพนักงาน" }}  ▾") }
        DropdownMenu(employeeMenu, { employeeMenu = false }) {
            members.forEach { member -> DropdownMenuItem(text = { Text(member.name) }, onClick = { employee = member.name; employeeMenu = false }) }
        }
    }
    OutlinedTextField(date, { date = it }, label = { Text("วันที่ (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage, singleLine = true)
    Box {
        OutlinedButton(onClick = { statusMenu = true }, enabled = canManage) { Text("สถานะ: $status  ▾") }
        DropdownMenu(statusMenu, { statusMenu = false }) {
            listOf("ทำงาน", "หยุดงาน", "ลาป่วย", "ลากิจ").forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { status = option; statusMenu = false })
            }
        }
    }
    OutlinedTextField(ot, { ot = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("OT (ชั่วโมง)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage)
    OutlinedTextField(extra, { extra = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("ค่าเดินทาง / ค่าเพิ่ม (บาท)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage)
    OutlinedTextField(advance, { advance = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("เบิกล่วงหน้า (บาท)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage)
    OutlinedTextField(deduction, { deduction = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("หักเงินอื่น ๆ (บาท)") }, modifier = Modifier.fillMaxWidth(), enabled = canManage)
    Button(onClick = {
        val validDate = runCatching { LocalDate.parse(date).toString() }.getOrNull()
        if (employee.isNotBlank() && validDate != null) {
            val record = AttendanceRecord(employee, validDate, status, ot.toDoubleOrNull() ?: 0.0, extra.toDoubleOrNull() ?: 0.0, advance.toDoubleOrNull() ?: 0.0, deduction.toDoubleOrNull() ?: 0.0)
            val index = records.indexOfFirst { it.employeeName == employee && it.date == validDate }
            if (index >= 0) records[index] = record else records.add(0, record)
            LocalStore.saveAttendance(context, records)
        }
    }, enabled = canManage && employee.isNotBlank() && runCatching { LocalDate.parse(date) }.isSuccess, modifier = Modifier.fillMaxWidth()) { Text("บันทึกวันทำงาน / วันหยุด") }
    Text("ค่าแรงต่อวันของ ${employee.ifBlank { "พนักงาน" }}: ${"%,.2f".format(currentRate)} บาท")
    Divider(color = Color(0xFF258FD0))
    Text("สรุปค่าแรงรายเดือน", style = MaterialTheme.typography.titleLarge)
    OutlinedTextField(month, { month = it }, label = { Text("เดือน (YYYY-MM)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    SummaryLine("วันทำงานรวม", "$workDays วัน")
    SummaryLine("ค่าแรงพื้นฐาน", "${"%,.2f".format(baseTotal)} บาท")
    SummaryLine("OT + ค่าเพิ่ม", "${"%,.2f".format(extrasTotal)} บาท")
    SummaryLine("เบิกล่วงหน้า", "${"%,.2f".format(advancesTotal)} บาท")
    SummaryLine("รายการหัก", "${"%,.2f".format(deductionsTotal)} บาท")
    SummaryLine("ยอดสุทธิ", "${"%,.2f".format(baseTotal + extrasTotal - advancesTotal - deductionsTotal)} บาท")
    Text("ประวัติการลงเวลา", style = MaterialTheme.typography.titleLarge)
    records.sortedByDescending { it.date }.forEach { rec ->
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B))) {
            Column(Modifier.padding(12.dp)) {
                Text("${rec.employeeName} • ${rec.date}", style = MaterialTheme.typography.titleMedium)
                Text("สถานะ: ${rec.status}  | OT: ${rec.otHours} ชม.")
                Text("ค่าเพิ่ม ${rec.extra.moneyText()} • เบิก ${rec.advance.moneyText()} • หัก ${rec.deduction.moneyText()} บาท")
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, color = Color(0xFFFFD447), style = MaterialTheme.typography.titleMedium)
    }
}
