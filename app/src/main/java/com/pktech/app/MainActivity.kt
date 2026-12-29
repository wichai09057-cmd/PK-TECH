package com.pktech.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class MenuItem(val title: String, val subtitle: String, val symbol: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF39B7E8),
                secondary = Color(0xFF83C95B),
                background = Color(0xFF071426),
                surface = Color(0xFF12243B)
            )) {
                PkTechHome()
            }
        }
    }
}

@Composable
private fun PkTechHome() {
    val menus = listOf(
        MenuItem("งานติดตั้ง", "สร้างและติดตามใบงาน", "🔧"),
        MenuItem("ลูกค้าและหน้างาน", "ข้อมูลติดต่อและสถานที่", "🏠"),
        MenuItem("ทีมช่าง", "รายชื่อและข้อมูลทีม", "👷"),
        MenuItem("ค่าแรงช่าง", "บันทึกวันทำงานและค่าแรง", "💰"),
        MenuItem("รายรับ–รายจ่าย", "บันทึกการเงินของกิจการ", "📒"),
        MenuItem("รายงาน", "สรุปงานและยอดการเงิน", "📊")
    )
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF071426)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("PK TECH", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("ระบบบริหารงานช่าง โซลาร์เซลล์และไฟฟ้า", color = Color(0xFFB7C8DC), fontSize = 14.sp)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF153653))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ยินดีต้อนรับ", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("โครงสร้างแอปใหม่เริ่มต้นแล้ว", color = Color(0xFFCEE4F5), fontSize = 14.sp)
                    Text("หน้านี้ยังเป็นหน้าตั้งต้น ฟังก์ชันแต่ละระบบจะพัฒนาต่อในขั้นถัดไป", color = Color(0xFFB7C8DC), fontSize = 12.sp)
                }
            }
            Text("เมนูหลัก", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(menus) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF12243B))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(item.symbol, fontSize = 26.sp)
                            Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(item.subtitle, color = Color(0xFFB7C8DC), fontSize = 11.sp)
                        }
                    }
                }
            }
            Text("PK TECH • เวอร์ชันเริ่มต้นใหม่", modifier = Modifier.align(Alignment.CenterHorizontally), color = Color(0xFF7890A8), fontSize = 11.sp)
        }
    }
}
