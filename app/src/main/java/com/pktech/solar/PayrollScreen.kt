package com.pktech.solar

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class AdvanceItem(val id: Long, val title: String, val amount: Long)

@Composable
fun PayrollScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pktech_payroll_local", Context.MODE_PRIVATE) }
    val today = remember { Calendar.getInstance() }
    var month by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }
    var year by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var cycle by remember { mutableIntStateOf(0) } // 0 = 5-20, 1 = 21-5
    var wageText by remember { mutableStateOf(prefs.getString("daily_wage", "0") ?: "0") }
    var attendance by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var advances by remember { mutableStateOf<List<AdvanceItem>>(emptyList()) }
    var advanceTitle by remember { mutableStateOf("") }
    var advanceAmount by remember { mutableStateOf("") }

    val periodKey = remember(month, year, cycle) { "attendance_${year}_${month}_${cycle}" }
    val days = remember(month, year, cycle) {
        val c = Calendar.getInstance().apply { set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, 1) }
        val endMonth = c.clone() as Calendar
        val start = c.clone() as Calendar
        if (cycle == 0) {
            start.set(Calendar.DAY_OF_MONTH, 5)
            endMonth.set(Calendar.DAY_OF_MONTH, 20)
        } else {
            start.add(Calendar.MONTH, -1)
            start.set(Calendar.DAY_OF_MONTH, 21)
            endMonth.set(Calendar.DAY_OF_MONTH, 5)
        }
        val result = mutableListOf<String>()
        while (!start.after(endMonth)) {
            result.add(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(start.time))
            start.add(Calendar.DAY_OF_MONTH, 1)
        }
        result
    }

    LaunchedEffect(periodKey) {
        attendance = loadAttendance(prefs.getString(periodKey, null))
        advances = loadAdvances(prefs.getString("advances_${periodKey}", null))
    }
    fun saveAttendance(next: Map<String, String>) {
        attendance = next
        val json = JSONObject()
        next.forEach { (date, status) -> json.put(date, status) }
        prefs.edit().putString(periodKey, json.toString()).apply()
    }
    fun saveAdvances(next: List<AdvanceItem>) {
        advances = next
        val json = JSONArray()
        next.forEach { item -> json.put(JSONObject().put("id", item.id).put("title", item.title).put("amount", item.amount)) }
        prefs.edit().putString("advances_${periodKey}", json.toString()).apply()
    }

    val dailyWage = wageText.toLongOrNull() ?: 0L
    val workedDays = attendance.values.count { it == "WORK" }
    val totalWage = workedDays * dailyWage
    val totalAdvance = advances.sumOf { it.amount }
    val net = totalWage - totalAdvance
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale("th", "TH")).format(
        Calendar.getInstance().apply { set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, 1) }.time
    )

    Column(Modifier.fillMaxSize().background(Color(0xFF07162B)).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ กลับ", color = Color(0xFF80D8FF), fontSize = 16.sp) }
            Spacer(Modifier.width(8.dp))
            Text("เวลาทำงานและค่าแรงช่าง", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                val c = Calendar.getInstance().apply { set(year, month, 1); add(Calendar.MONTH, -1) }
                month = c.get(Calendar.MONTH); year = c.get(Calendar.YEAR)
            }) { Text("‹ เดือนก่อน", color = Color(0xFF80D8FF)) }
            Text(monthLabel, color = Color.White, fontWeight = FontWeight.Bold)
            TextButton(onClick = {
                val c = Calendar.getInstance().apply { set(year, month, 1); add(Calendar.MONTH, 1) }
                month = c.get(Calendar.MONTH); year = c.get(Calendar.YEAR)
            }) { Text("เดือนถัดไป ›", color = Color(0xFF80D8FF)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = cycle == 0, onClick = { cycle = 0 }, label = { Text("ทำงาน 5–20 จ่ายวันที่ 20") }, modifier = Modifier.weight(1f))
            FilterChip(selected = cycle == 1, onClick = { cycle = 1 }, label = { Text("ทำงาน 21–5 จ่ายวันที่ 5") }, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = wageText, onValueChange = { wageText = it.filter(Char::isDigit); prefs.edit().putString("daily_wage", wageText).apply() },
            label = { Text("ค่าแรงต่อวัน (บาท)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = Color.White, focusedTextColor = Color.White, unfocusedLabelColor = Color(0xFFB9D8EE), focusedLabelColor = Color(0xFF80D8FF))
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("วันที่ทำงาน / วันหยุด", color = Color.White, fontWeight = FontWeight.Bold)
            Text("แตะเพื่อสลับ ✓ / X", color = Color(0xFF80D8FF), fontSize = 12.sp)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(days) { date ->
                val day = date.substring(8, 10).toInt()
                val status = attendance[date] ?: ""
                Row(Modifier.fillMaxWidth().background(Color(0xFF102B46), RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(day.toString(), color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Text(date, color = Color(0xFFB9D8EE), fontSize = 12.sp, modifier = Modifier.weight(2f))
                    TextButton(onClick = { saveAttendance(attendance + (date to if (status == "WORK") "OFF" else "WORK")) }) {
                        Text(if (status == "WORK") "✓ ทำงาน" else if (status == "OFF") "X หยุด" else "ยังไม่ระบุ", color = if (status == "WORK") Color(0xFF69F0AE) else if (status == "OFF") Color(0xFFFF8A80) else Color(0xFFB9D8EE), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text("รายการเบิก (หักจากค่าแรง)", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = advanceTitle, onValueChange = { advanceTitle = it }, label = { Text("รายละเอียด") }, singleLine = true, modifier = Modifier.weight(1.5f))
            OutlinedTextField(value = advanceAmount, onValueChange = { advanceAmount = it.filter(Char::isDigit) }, label = { Text("บาท") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                val amount = advanceAmount.toLongOrNull() ?: 0L
                if (advanceTitle.isNotBlank() && amount > 0) {
                    saveAdvances(advances + AdvanceItem(System.currentTimeMillis(), advanceTitle.trim(), amount))
                    advanceTitle = ""; advanceAmount = ""
                }
            }) { Icon(Icons.Default.Add, "เพิ่มรายการเบิก", tint = Color(0xFF69F0AE)) }
        }
        advances.forEach { item ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, color = Color.White, modifier = Modifier.weight(1f))
                Text("${item.amount} บาท", color = Color(0xFFFFCC80))
                IconButton(onClick = { saveAdvances(advances.filterNot { it.id == item.id }) }) { Icon(Icons.Default.Delete, "ลบรายการ", tint = Color(0xFFFF8A80)) }
            }
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).background(Color(0xFF123B50), RoundedCornerShape(14.dp)).padding(12.dp)) {
            Text("สรุปยอดรอบจ่าย", color = Color.White, fontWeight = FontWeight.Bold)
            Text("ทำงาน $workedDays วัน × $dailyWage = $totalWage บาท", color = Color(0xFFB9D8EE))
            Text("ยอดเบิก $totalAdvance บาท", color = Color(0xFFFFCC80))
            Text("ยอดสุทธิ $net บาท", color = Color(0xFF69F0AE), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private fun loadAttendance(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val json = JSONObject(raw)
        json.keys().asSequence().associateWith { json.getString(it) }
    } catch (_: Exception) { emptyMap() }
}

private fun loadAdvances(raw: String?): List<AdvanceItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val json = JSONArray(raw)
        (0 until json.length()).map { i ->
            val item = json.getJSONObject(i)
            AdvanceItem(item.getLong("id"), item.getString("title"), item.getLong("amount"))
        }
    } catch (_: Exception) { emptyList() }
}
