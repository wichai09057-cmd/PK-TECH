package com.pktech.solar

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpdateManager {
    private const val RELEASE_API = "https://api.github.com/repos/wichai09057-cmd/PK-TECH/releases/latest"

    fun check(context: Context) {
        val app = context.applicationContext
        Toast.makeText(app, "กำลังตรวจสอบเวอร์ชันใหม่...", Toast.LENGTH_SHORT).show()
        CoroutineScope(Dispatchers.IO).launch {
            val result = runCatching {
                val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "PK-TECH-Android")
                }
                try {
                    if (connection.responseCode !in 200..299) error("GitHub ตอบกลับ ${connection.responseCode}")
                    val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val tag = release.optString("tag_name").removePrefix("v")
                    val apkUrl = release.optJSONArray("assets")?.let { assets ->
                        (0 until assets.length()).map { assets.getJSONObject(it) }
                            .firstOrNull { it.optString("name") == "app-release.apk" }
                            ?.optString("browser_download_url")
                    }.orEmpty()
                    val latest = tag.split('.').map { it.toIntOrNull() ?: 0 }
                    val current = BuildConfig.VERSION_NAME.split('.').map { it.toIntOrNull() ?: 0 }
                    val newer = (0 until maxOf(latest.size, current.size)).firstNotNullOfOrNull { i ->
                        val delta = latest.getOrElse(i) { 0 }.compareTo(current.getOrElse(i) { 0 })
                        if (delta == 0) null else delta > 0
                    } ?: false
                    Triple(newer, apkUrl, tag)
                } finally { connection.disconnect() }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { (newer, apkUrl, tag) ->
                    if (!newer || apkUrl.isBlank()) {
                        Toast.makeText(app, "คุณใช้ PK TECH เวอร์ชันล่าสุดแล้ว", Toast.LENGTH_LONG).show()
                    } else {
                        runCatching {
                            val request = DownloadManager.Request(Uri.parse(apkUrl))
                                .setTitle("PK TECH $tag")
                                .setDescription("ดาวน์โหลดเสร็จแล้ว แตะการแจ้งเตือนเพื่อติดตั้งอัปเดต")
                                .setMimeType("application/vnd.android.package-archive")
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setDestinationInExternalFilesDir(app, android.os.Environment.DIRECTORY_DOWNLOADS, "PK-TECH-update.apk")
                            (app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                            Toast.makeText(app, "พบเวอร์ชัน $tag เริ่มดาวน์โหลดแล้ว แตะการแจ้งเตือนเพื่อติดตั้งทับแอปเดิม", Toast.LENGTH_LONG).show()
                        }.onFailure { Toast.makeText(app, "เริ่มดาวน์โหลดไม่ได้: ${it.message}", Toast.LENGTH_LONG).show() }
                    }
                }.onFailure { Toast.makeText(app, "ตรวจสอบอัปเดตไม่สำเร็จ: ${it.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }
}
