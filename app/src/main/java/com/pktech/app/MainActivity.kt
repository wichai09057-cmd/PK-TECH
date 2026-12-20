package com.pktech.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private data class DashboardItem(
    val title: String,
    val description: String,
    val details: String
)

private val dashboardItems = listOf(
    DashboardItem(
        "งานติดตั้ง",
        "สร้างใบงาน มอบหมายทีม และติดตามสถานะ",
        "หน้างานติดตั้ง\n• สร้างใบงานใหม่\n• ระบุชื่อลูกค้าและสถานที่\n• มอบหมายทีมช่าง\n• ติดตามสถานะงาน"
    ),
    DashboardItem(
        "ลูกค้าและหน้างาน",
        "จัดเก็บข้อมูลลูกค้า เบอร์ติดต่อ และสถานที่ติดตั้ง",
        "ข้อมูลลูกค้า\n• ชื่อลูกค้า\n• เบอร์ติดต่อ\n• ที่อยู่หน้างาน\n• ประวัติการติดตั้ง"
    ),
    DashboardItem(
        "ทีมช่าง",
        "จัดการเจ้าของกิจการ หัวหน้าช่าง และช่างติดตั้ง",
        "จัดการทีมงาน\n• เจ้าของกิจการ\n• หัวหน้าช่าง\n• ช่างติดตั้ง\n• การมอบหมายงาน"
    ),
    DashboardItem(
        "รายรับ–รายจ่าย",
        "บันทึกค่าอุปกรณ์ ค่าแรง และยอดรับชำระ",
        "บัญชีหน้างาน\n• รายรับจากลูกค้า\n• ค่าอุปกรณ์\n• ค่าแรงช่าง\n• สรุปยอดคงเหลือ"
    ),
    DashboardItem(
        "ข้อมูลออฟไลน์",
        "เตรียมจัดเก็บข้อมูลในเครื่องและซิงก์เมื่อออนไลน์",
        "ข้อมูลในเครื่อง\n• ดูรายการที่บันทึกไว้\n• ใช้งานได้เมื่อไม่มีอินเทอร์เน็ต\n• ซิงก์เมื่อกลับมาออนไลน์"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PkTechApp()
                }
            }
        }
    }
}

@Composable
private fun PkTechApp() {
    var selectedItem by remember { mutableStateOf<DashboardItem?>(null) }

    BackHandler(enabled = selectedItem != null) {
        selectedItem = null
    }

    if (selectedItem == null) {
        DashboardScreen(onItemClick = { selectedItem = it })
    } else {
        FeatureScreen(
            item = selectedItem!!,
            onBack = { selectedItem = null }
        )
    }
}

@Composable
private fun DashboardScreen(onItemClick: (DashboardItem) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("☀ PK TECH", style = MaterialTheme.typography.headlineLarge)
        Text(
            "ระบบบริหารงานโซลาร์เซลล์และไฟฟ้า",
            style = MaterialTheme.typography.titleMedium
        )
        Text("แอป Android • Kotlin")

        dashboardItems.forEach { item ->
            Card(
                onClick = { onItemClick(item) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(item.title, style = MaterialTheme.typography.titleLarge)
                    Text(item.description, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "แตะเพื่อเปิดเมนู",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureScreen(item: DashboardItem, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Button(onClick = onBack) {
            Text("← กลับหน้าหลัก")
        }
        Text(item.title, style = MaterialTheme.typography.headlineMedium)
        Text(item.description, style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                item.details,
                modifier = Modifier.padding(18.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "หมายเหตุ: หน้านี้เป็นโครงสร้างนำทางรุ่นแรก ขั้นต่อไปจะเพิ่มแบบฟอร์มบันทึกข้อมูลและเชื่อมฐานข้อมูลจริง",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
