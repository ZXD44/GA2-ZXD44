# GA2-ZXD44 · Native Android APK Agent Guide

โปรเจกต์พอร์ต **GetAmped 2 (GetFlix2 66334)** เป็น **Native Android APK** (ART + OpenGL ES 3.0 + Tailscale LAN TCP) โดยคง UI/ปุ่ม/หน้าต้นฉบับ 2008 ไว้ครบ 100% และเก็บแพ็กเกมบน **Cloudflare R2** (`https://pub-e4c653dc3f0c409394686d08f6a87a0a.r2.dev/ga2/`)

> พอร์ตเว็บเดิม (CheerpJ 4.3 + Vercel) ถูกลบออกจาก `main` แล้ว (สำรองถาวรไว้ใน git branch `archive/web-port`)

## กฎหลัก (Always-On Rules)

1. **ใช้ GetFlix2 รุ่น 66334 เท่านั้น** — ห้ามนำระบบห้องหรือโค้ดไคลเอนต์ 1.1 เดิมกลับมาใช้
2. **ห้ามแก้ต้นทางอ่านอย่างเดียว** — เก็บ `extract/` และ `sources/` ไว้เป็น read-only และอย่าแก้ `SHA256SUMS`
3. **ห้ามลบเครื่องมือสำคัญ** — ห้ามลบ `.build/gf2/jdk-25*` หรือ `tools/jdk6/lib/javassist.jar`
4. **ห้าม commit ไฟล์ใหญ่หรือความลับ** — `.build/`, `extract/`, `sources/`, `*.apk`, `*.keystore`, `*.jks`, `.env*`, คีย์ R2 ห้ามขึ้น GitHub
5. **แยกไฟล์ทดสอบให้เป็นระเบียบ** — เก็บภาพหน้าจอหรือไฟล์ทดสอบชั่วคราวทั้งหมดไว้ใน `.build/android/testing/` (เช่น `testing/iqoo12/`, `testing/emulator/`) ห้ามวางปะปนใน `.build/android/` ระดับบน
6. **ตรวจสอบทุกครั้งหลังแก้โค้ด**:
   - แก้ `android/`, `tools/Android*.java`, หรือ `build-apk.ps1` → รัน `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1 -SkipData`
7. **แดงใน Problems ของ VS Code ≠ บิลด์พัง** — ถ้าบิลด์ผ่านแต่ Problems ขึ้นแดงเป็นร้อย (เช่น `MainActivity.java`, `compat-src/ga2/compat/awt/*`) ให้เช็ค `.vscode/settings.json` ก่อน:
   - `java.project.referencedLibraries` ต้องมี `android.jar` (`.../Android/Sdk/platforms/android-34/android.jar`) — ถ้าย้ายเครื่องให้แก้ path นี้
   - แล้วสั่ง `Java: Clean Java Language Server Workspace` → `Restart and delete`
   - ห้ามแก้โค้ดที่บิลด์ผ่านเพียงเพื่อกำจัด error ที่เกิดจาก classpath ของ IDE
8. **เอกสารและ GitHub ต้องตรงกับโค้ด** — เมื่อเปลี่ยนสถาปัตยกรรม/ผลทดสอบ/วิธีเล่น ให้อัปเดต `README.md`, `docs/` และ GitHub About (`gh repo edit`) ทุกครั้ง ภาพประกอบเก็บที่ `docs/media/` เท่านั้น

## โครงสร้างหลัก

- `build-apk.ps1` — สคริปต์บิลด์ APK ครบวงจร (JDK 25 → `AndroidRelocate` → `gen_glandroid` → `javac` → `AndroidPatch` → `aapt2` → `d8` → `zipalign` → `apksigner`)
- `docs/` — เอกสารสถาปัตยกรรม (`ARCHITECTURE.md`), คู่มือเล่นผ่าน Tailscale (`MULTIPLAYER_GUIDE.md`) และภาพประกอบ GitHub (`docs/media/`)
- `tools/AndroidGetFlixBuild.java` — แปลง `classes_getflix2.jar` จาก major 69 → 61 (ตัด `MethodParameters`) และคัดลอก 79 resources จาก `classes.ga2`
- `tools/AndroidRelocate.java` — ย้ายอ้างอิงแพ็กเกจเดสก์ท็อป (`java.awt.*`, `javax.swing.*`, `javax.imageio.*`, `javax.sound.*`, `java.lang.management.*`) → `ga2.compat.*`
- `tools/AndroidPatch.java` — Javassist hook เส้นทางไฟล์ Android (`AndroidPaths`), resource ใน APK, JPEG/VecMovie และ null guard
- `tools/gen_glandroid.py` — สร้าง `kotori.gfx.GLGraphics` ที่ส่งต่อเข้า `kotori.gfx.GLAndroid` (OpenGL ES 3.0)
- `android/AndroidManifest.xml`, `android/res/`, `android/assets/r2-manifest.json` — คอนฟิกแอป (ชื่อ `GetFlix2` + ไอคอนจาก `GetFlix2.exe`) และรายการไฟล์ 74 ไฟล์ (1.38 GiB) บน R2
- `android/app-src/com/zxd44/getflix2/` — `MainActivity`, `TouchControlsView`, `R2AssetDownloader`, `TailscaleNet`
- `android/compat-src/ga2/compat/` — Android shims สำหรับ `java.awt`/`javax.swing`/`javax.imageio`/`javax.sound`/`java.lang.management`
- `android/game-src/` — `AndroidPaths`, `AndroidHudScaler`, `Console`/`AndroidConsole` (EGL14 + VSync 60Hz + Touch coalescing + Soft Keyboard), `SystemFont`/`AndroidFont`, `AndroidAudioManager`/`VorbisSong`, `GLAndroid` (zero-`glBufferSubData` DirectBuffer GLES 3.0), `AndroidClient`, `ChannelServer`/`AndroidStages`
- `.build/android/testing/` — ภาพหน้าจอและไฟล์ทดสอบ (gitignored, แยก `iqoo12/`, `emulator/`, `legacy-phases/`)
