# PK TECH Android

โปรเจกต์ Android ใหม่สำหรับระบบบริหารงานช่างโซลาร์เซลล์และไฟฟ้า

## สถานะ
- เริ่มโครงสร้างใหม่โดยไม่ใช้ระบบล็อกอินเดิม
- หน้าหลักตั้งต้นและเมนูระบบหลัก
- ยังไม่ใช่ระบบใช้งานจริง และยังไม่มีการเชื่อมฐานข้อมูลหรือระบบซิงก์

## เทคโนโลยี
- Kotlin
- Jetpack Compose
- Android SDK 35
- Java 17

## Build
ใช้ Android Studio หรือ GitHub Actions เพื่อสร้าง debug APK ด้วยคำสั่ง `gradle assembleDebug`


Build pipeline: GitHub Actions builds the debug APK on pushes to `rebuild-from-scratch`.
