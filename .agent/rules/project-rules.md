---
description: Source-of-truth layout, read-only archives, toolchain preservation, and safe testing rules for GA2-ZXD44.
---

# Project Rules · GA2-ZXD44

## Source of Truth
- `patch/src/` — โค้ด Java 17 ที่คอมไพล์เป็น `web/game/patch.jar` (`WebClient`, `ChannelServer`, `ChannelServerEntry`, `ShopTransactions`, `WebStages`, `WebRuntime`, `LocalTransport`, GL/Font/Audio)
- `tools/GetFlixNetwork.java` — Javassist bytecode patch สำหรับคลาสต้นฉบับใน `classes_getflix2_17.jar`
- `web/` — Frontend (HTML/CSS/ES modules), WebGL2 (`webgl.js`), Font/Audio/Labels, Arcade Tactical HUD และ `config.js`
- `server/` — Local HTTP server + WebSocket LAN relay (`server.mjs`, `rooms.mjs`)
- `worker/` — Cloudflare Worker + Durable Object relay (`wrangler.toml`, `src/index.mjs`) สำหรับออนไลน์ข้ามเน็ต
- `tools/` — สคริปต์บิลด์, อัปโหลด R2 (`r2_upload.py`) และชุดทดสอบ (`ChannelCheck.java`, `flow_check.mjs`, `cdp_probe.mjs`, `js_check.mjs`, `room_check.mjs`, `profile_check.mjs`)
- `build.ps1` / `vercel.json` — จุดเข้าบิลด์และตั้งค่า deployment หลัก

## Read-Only & Preserved Files
- **ห้ามแก้ไข** `extract/` และ `sources/GetFlix2-66334/` (ข้อมูลอ้างอิงและแพ็กที่ตรึง SHA-256)
- **ห้ามลบ** `tools/jdk6/lib/javassist.jar` และ `.build/gf2/jdk-25*` (ต้องใช้ตอนรัน `build.ps1`)
- ห้ามนำไฟล์เก่าหรือชื่อระบบ 1.1 กลับมาใน `build.ps1`, `patch/`, `web/`, `server/`, `worker/`, `tools/`

## Testing & Disk Hygiene
- ใช้โปรไฟล์ Chrome แยกใต้ `.build/gf2/` เท่านั้น ห้ามแตะ IndexedDB หรือโปรไฟล์ Chrome จริงของผู้เล่น
- หลังเสร็จรอบทดสอบขนาดใหญ่ ลบเฉพาะโฟลเดอร์เทสต์เก่าใน `.build/gf2/` โดยเก็บ `jdk-25*`, `classes_getflix2_17.jar`, `patch`, `generated`, `jvm` ไว้เสมอ
- รายงานผลลัพธ์จริงจาก exit code, log และภาพ screenshot เท่านั้น ห้ามอ้างว่าผ่านหากยังไม่ได้ตรวจ
