package com.pktech.solar

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
    private const val PREFS = "pktech_update"
    private const val DOWNLOAD_ID = "download_id"
    private const val APK_MIME = "application/vnd.android.package-archive"

    fun check(context: Context) {
        val app = context.applicationContext
        Toast.makeText(app, "กำลังตรวจสอบเวอร์ชันใหม่...", Toast.LENGTH_SHORT).show()
        CoroutineScope(Dispatchers.IO).launch {
            val manager = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val savedId = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(DOWNLOAD_ID, -1L)
            if (savedId > 0L) {
                val status = downloadStatus(manager, savedId)
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    withContext(Dispatchers.Main) { installDownloaded(app, savedId) }
                    return@launch
                }
                if (status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(app, "กำลังดาวน์โหลดอัปเดตอยู่ กรุณารอให้เสร็จก่อน", Toast.LENGTH_LONG).show()
                    }
                    return@launch
                }
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(DOWNLOAD_ID).apply()
            }

            val result = runCatching {
                val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "PK-TECH-Android")
                }
                try {
                    val responseCode = connection.responseCode
                    if (responseCode == 404) error("ยังไม่มีไฟล์อัปเดต Release บน GitHub กรุณาเผยแพร่รุ่น Release ก่อน")
                    if (responseCode !in 200..299) error("GitHub ตอบกลับ HTTP $responseCode")
                    val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val tag = release.optString("tag_name").removePrefix("v")
                    val apkUrl = release.optJSONArray("assets")?.let { assets ->
                        (0 until assets.length()).map { assets.getJSONObject(it) }
                            .firstOrNull { it.optString("name") == "app-release.apk" }
                            ?.optString("browser_download_url")
                    }.orEmpty()
                    if (tag.isBlank() || apkUrl.isBlank()) error("Release นี้ไม่มีไฟล์ app-release.apk")
                    val latest = tag.split('.').map { it.toIntOrNull() ?: 0 }
                    val current = BuildConfig.VERSION_NAME.split('.').map { it.toIntOrNull() ?: 0 }
                    val newer = (0 until maxOf(latest.size, current.size)).firstNotNullOfOrNull { i ->
                        val delta = latest.getOrElse(i) { 0 }.compareTo(current.getOrElse(i) { 0 })
                        if (delta == 0) null else delta > 0
                    } ?: false
                    Triple(newer, apkUrl, tag)
                } finally {
                    connection.disconnect()
                }
            }

            withContext(Dispatchers.Main) {
                result.onSuccess { (newer, apkUrl, tag) ->
                    if (!newer) {
                        Toast.makeText(app, "PK TECH เวอร์ชัน ${BuildConfig.VERSION_NAME} เป็นเวอร์ชันล่าสุดแล้ว", Toast.LENGTH_LONG).show()
                    } else {
                        runCatching {
                            val request = DownloadManager.Request(Uri.parse(apkUrl))
                                .setTitle("PK TECH $tag")
                                .setDescription("ดาวน์โหลดเสร็จแล้ว ระบบจะเปิดหน้าติดตั้งให้ยืนยัน")
                                .setMimeType(APK_MIME)
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setAllowedOverMetered(true)
                                .setAllowedOverRoaming(false)
                                .setDestinationInExternalFilesDir(app, android.os.Environment.DIRECTORY_DOWNLOADS, "PK-TECH-update.apk")
                            val id = manager.enqueue(request)
                            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(DOWNLOAD_ID, id).apply()
                            Toast.makeText(app, "พบเวอร์ชัน $tag กำลังดาวน์โหลด เมื่อเสร็จจะเปิดหน้าติดตั้ง", Toast.LENGTH_LONG).show()
                        }.onFailure {
                            Toast.makeText(app, "เริ่มดาวน์โหลดไม่ได้: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }.onFailure {
                    Toast.makeText(app, "ตรวจสอบอัปเดตไม่สำเร็จ: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    internal fun onDownloadComplete(context: Context, id: Long) {
        val app = context.applicationContext
        val savedId = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(DOWNLOAD_ID, -1L)
        if (id > 0L && id == savedId) installDownloaded(app, id)
    }

    private fun downloadStatus(manager: DownloadManager, id: Long): Int {
        val cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: return -1
        return cursor.use {
            if (!it.moveToFirst()) -1
            else it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        }
    }

    private fun installDownloaded(context: Context, id: Long) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = manager.getUriForDownloadedFile(id)
        if (uri == null) {
            Toast.makeText(context, "ไม่พบไฟล์ APK ที่ดาวน์โหลด กรุณาตรวจสอบการดาวน์โหลดอีกครั้ง", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            Toast.makeText(context, "โปรดอนุญาตติดตั้งแอปจากแหล่งนี้ แล้วกลับมากดตรวจสอบอัปเดตอีกครั้ง", Toast.LENGTH_LONG).show()
            return
        }
        val install = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(install) }
            .onFailure { Toast.makeText(context, "เปิดหน้าติดตั้งไม่ได้: ${it.message}", Toast.LENGTH_LONG).show() }
    }
}

class ApkDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
            UpdateManager.onDownloadComplete(
                context,
                intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            )
        }
    }
}
