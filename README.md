# PK TECH — Android application

โครงการแอป Android สำหรับบริหารงานติดตั้งโซลาร์เซลล์และงานไฟฟ้า ใช้ Kotlin, Jetpack Compose และ Room

## ขอบเขตระบบที่วางไว้
- เจ้าของกิจการ / หัวหน้าช่าง / ช่างติดตั้ง
- ภาพรวมกิจการและงานติดตั้ง
- ลูกค้าและหน้างาน
- ทีมช่างและผู้รับผิดชอบ
- รายรับ–รายจ่ายและรายงาน
- ใช้งานออฟไลน์และซิงก์เมื่อออนไลน์

## Build APK
GitHub Actions workflow: **Android APK** (สร้าง Debug APK และอัปโหลดเป็น artifact ชื่อ `PK-TECH-debug-apk`)

## สถานะและข้อจำกัด
โค้ดใน repository เป็นรุ่นพัฒนา/MVP ยังไม่ถือเป็นระบบพร้อมใช้งานจริง จนกว่า Android build จะผ่านและทดสอบบนเครื่องจริง รุ่นล่าสุดเพิ่มการจัดเก็บข้อมูลงาน ลูกค้า ทีมช่าง และรายรับ–รายจ่ายไว้ในเครื่องด้วย SharedPreferences/JSON โดยเข้ารหัสข้อมูลด้วย AES-256-GCM และเก็บกุญแจไว้ใน Android Keystore; มีการย้ายข้อมูลเดิมแบบ plaintext เป็น encrypted format เมื่ออ่านครั้งแรก และยังไม่มีระบบ backup/restore, ระบบล็อกอินและสิทธิ์ที่บังคับใช้จริง, backend/cloud sync, รูปก่อน–หลัง, PDF, audit log หรือการทดสอบความปลอดภัย จึงยังไม่ควรใช้เก็บข้อมูลธุรกิจที่เป็นความลับหรือใช้แทนระบบ production

ห้ามใช้ข้อมูลตัวอย่างหรือหน้าจอเลือกบทบาทแทนระบบยืนยันตัวตนจริง


## Cloud backend foundation

The initial Supabase/PostgreSQL schema and role-based Row Level Security policies are in [backend/supabase](backend/supabase/README.md). This branch is the cloud-sync foundation; the Android app is not yet connected to a live Supabase project. Room UUID migration, authenticated phone login, outbox/WorkManager sync, conflict handling and end-to-end authorization tests remain required before production use.
