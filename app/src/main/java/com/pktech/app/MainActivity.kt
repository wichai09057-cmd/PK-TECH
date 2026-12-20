package com.pktech.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DashboardScreen()
                }
            }
        }
    }
}

@Composable
private fun DashboardScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("☀ PK TECH", style = MaterialTheme.typography.headlineLarge)
        Text("ระบบบริหารงานโซลาร์เซลล์และไฟฟ้า", style = MaterialTheme.typography.titleMedium)
        Text("แอป Android • Kotlin")

        DashboardCard("งานติดตั้ง", "สร้างใบงาน มอบหมายทีม และติดตามสถานะ")
        DashboardCard("ลูกค้าและหน้างาน", "จัดเก็บข้อมูลลูกค้า เบอร์ติดต่อ และสถานที่ติดตั้ง")
        DashboardCard("ทีมช่าง", "จัดการเจ้าของกิจการ หัวหน้าช่าง และช่างติดตั้ง")
        DashboardCard("รายรับ–รายจ่าย", "บันทึกค่าอุปกรณ์ ค่าแรง และยอดรับชำระ")
        DashboardCard("ข้อมูลออฟไลน์", "เตรียมจัดเก็บข้อมูลในเครื่องและซิงก์เมื่อออนไลน์")
    }
}

@Composable
private fun DashboardCard(title: String, description: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
