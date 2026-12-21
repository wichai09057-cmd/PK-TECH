package com.pktech.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.YearMonth

data class WageSettings(val mode: String = "รายบุคคล", val standardRate: Double = 0.0, val employeeRates: Map<String, Double> = emptyMap())
data class AttendanceRecord(val employeeName: String, val date: String, val status: String, val otHours: Double = 0.0, val extra: Double = 0.0, val advance: Double = 0.0, val deduction: Double = 0.0)

@Composable
fun PayrollPage(context: Context, members: List<Member>, role: String) {
    val canEdit = role == "เจ้าของกิจการ"
    var settings by remember { mutableStateOf(LocalStore.loadWageSettings(context)) }
    val records = remember { mutableStateListOf<AttendanceRecord>().apply { addAll(LocalStore.loadAttendance(context)) } }
    var monthText by remember { mutableStateOf(YearMonth.now().toString()) }
    var expanded by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf("") }
    var standardText by remember(settings.standardRate) { mutableStateOf(settings.standardRate.toString().removeSuffix(".0")) }
    val month = runCatching { YearMonth.parse(monthText) }.getOrNull() ?: YearMonth.now()
    val days = month.lengthOfMonth()
    fun persist() = LocalStore.saveAttendance(context, records.toList())
    fun rate(name: String): Double = if (settings.mode == "เท่ากันทุกคน") settings.standardRate else settings.employeeRates[name] ?: 0.0

    Text("🗓 ตารางลงวันทำงาน / วันหยุด", color = Color(0xFF75E34A), style = MaterialTheme.typography.headlineSmall)
    Text("แตะช่องเพื่อเปลี่ยนสถานะ ว่าง → ✓ ทำงาน → X หยุด → ว่าง", color = Color(0xFFBBD4E8))
    OutlinedTextField(monthText, { monthText = it }, label = { Text("เดือน (YYYY-MM)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = canEdit)
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = canEdit) { Text("ค่าแรงแบบ: ${settings.mode} ▾") }
        DropdownMenu(expanded, { expanded = false }) {
            listOf("รายบุคคล", "เท่ากันทุกคน").forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = {
                    val updated = settings.copy(mode = option)
                    settings = updated
                    saveMessage = if (LocalStore.saveWageSettings(context, updated)) "บันทึกรูปแบบค่าแรงแล้ว" else "บันทึกไม่สำเร็จ กรุณาลองอีกครั้ง"
                    expanded = false
                })
            }
        }
    }
    if (settings.mode == "เท่ากันทุกคน") {
        OutlinedTextField(standardText, { standardText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("ค่าแรงต่อวัน (บาท)") }, modifier = Modifier.fillMaxWidth(), enabled = canEdit)
        Button(onClick = {
            val value = standardText.toDoubleOrNull()
            if (value == null || value < 0.0) {
                saveMessage = "กรุณากรอกค่าแรงเป็นตัวเลขที่ถูกต้อง"
            } else {
                val updated = settings.copy(standardRate = value)
                saveMessage = if (LocalStore.saveWageSettings(context, updated)) {
                    settings = updated
                    "บันทึกค่าแรงแล้ว"
                } else "บันทึกไม่สำเร็จ กรุณาลองอีกครั้ง"
            }
        }, enabled = canEdit) { Text("บันทึกค่าแรง") }
    } else {
        members.forEach { member ->
            var rateText by remember(member.name, settings.employeeRates[member.name]) { mutableStateOf((settings.employeeRates[member.name] ?: 0.0).toString().removeSuffix(".0")) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(member.name, modifier = Modifier.weight(1f))
                OutlinedTextField(rateText, { rateText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("บาท/วัน") }, modifier = Modifier.weight(1f), enabled = canEdit, singleLine = true)
                Button(onClick = {
                    val value = rateText.toDoubleOrNull()
                    if (value == null || value < 0.0) {
                        saveMessage = "กรุณากรอกค่าแรงของ ${member.name} เป็นตัวเลขที่ถูกต้อง"
                    } else {
                        val updated = settings.copy(employeeRates = settings.employeeRates + (member.name to value))
                        saveMessage = if (LocalStore.saveWageSettings(context, updated)) {
                            settings = updated
                            "บันทึกค่าแรง ${member.name} แล้ว"
                        } else "บันทึกไม่สำเร็จ กรุณาลองอีกครั้ง"
                    }
                }, enabled = canEdit) { Text("บันทึก") }
            }
        }
    }
    if (saveMessage.isNotBlank()) {
        Text(saveMessage, color = if (saveMessage.startsWith("บันทึก")) Color(0xFF75E34A) else Color(0xFFFF7777))
    }
    Divider(color = Color(0xFF258FD0))
    Text("ตารางประจำเดือน ${month.monthValue}/${month.year}", style = MaterialTheme.typography.titleLarge)
    Text("เลื่อนตารางแนวนอนเพื่อดูวันที่ทั้งหมด", color = Color(0xFFBBD4E8))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.width(104.dp).height(38.dp)) { Text("พนักงาน") }
            members.forEach { Box(Modifier.width(104.dp).height(42.dp)) { Text(it.name, style = MaterialTheme.typography.bodySmall) } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (1..days).forEach { day -> Box(Modifier.width(34.dp).height(38.dp), contentAlignment = androidx.compose.ui.Alignment.Center) { Text(day.toString(), style = MaterialTheme.typography.labelSmall) } }
            }
            members.forEach { member ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    (1..days).forEach { day ->
                        val dateKey = month.atDay(day).toString()
                        val idx = records.indexOfFirst { it.employeeName == member.name && it.date == dateKey }
                        val state = if (idx < 0) "" else records[idx].status
                        val mark = when (state) { "ทำงาน" -> "✓"; "หยุดงาน" -> "X"; else -> "–" }
                        val bg = when (state) { "ทำงาน" -> Color(0xFF176B3A); "หยุดงาน" -> Color(0xFF8B2525); else -> Color(0xFF263B52) }
                        Surface(onClick = {
                            if (canEdit) {
                                when (state) {
                                    "ทำงาน" -> records[idx] = records[idx].copy(status = "หยุดงาน", otHours = 0.0, extra = 0.0, advance = 0.0, deduction = 0.0)
                                    "หยุดงาน" -> records.removeAt(idx)
                                    else -> records.add(AttendanceRecord(member.name, dateKey, "ทำงาน"))
                                }
                                persist()
                            }
                        }, modifier = Modifier.width(34.dp).height(42.dp), shape = RoundedCornerShape(6.dp), color = bg, border = BorderStroke(0.5.dp, Color(0xFF66839B))) {
                            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) { Text(mark, color = Color.White, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
            }
        }
    }
    Divider(color = Color(0xFF258FD0))
    Text("สรุปค่าแรงรายคน", style = MaterialTheme.typography.titleLarge)
    members.forEach { member ->
        val data = records.filter { it.employeeName == member.name && it.date.startsWith(month.toString()) }
        val worked = data.count { it.status == "ทำงาน" }
        val off = data.count { it.status == "หยุดงาน" }
        val total = worked.toDouble() * rate(member.name)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xE6102B4B)), border = BorderStroke(1.dp, Color(0xFF258FD0))) {
            Column(Modifier.padding(12.dp)) {
                Text(member.name, style = MaterialTheme.typography.titleMedium)
                Text("ทำงาน $worked วัน  •  หยุด $off วัน")
                Text("ค่าแรงพื้นฐาน ${"%,.2f".format(total)} บาท", color = Color(0xFFFFD447))
            }
        }
    }
    if (members.isEmpty()) Text("ยังไม่มีรายชื่อพนักงาน กรุณาเพิ่มทีมช่างก่อน")
}
