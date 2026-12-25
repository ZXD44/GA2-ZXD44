# ส่งต่องาน GA2-ZXD44

เริ่มจาก [README](../README.md) และ [สถานะ](PLAN.md) โค้ดที่ใช้งานจริงอยู่ใน `patch/src`, `web`, `server`, `tools` และ `build.ps1` (repo ส่วนตัว: `https://github.com/ZXD44/GA2-ZXD44`) ใช้ PowerShell 5.1 ที่รากโปรเจกต์ เก็บ `extract/` และสำเนาสำรองเป็นข้อมูลอ่านอย่างเดียว ห้ามล้าง IndexedDB หรือใช้โปรไฟล์ Chrome ของผู้เล่นในการทดสอบ

## คำสั่งตรวจหลังแก้

```powershell
# บิลด์และชุดตรวจพื้นฐาน
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -SkipData
node tools/js_check.mjs
node tools/room_check.mjs
node tools/profile_check.mjs

# เปิดเซิร์ฟเวอร์ในหน้าต่างแรก
node server/server.mjs
```

เปิดอีกหน้าต่างเมื่อเซิร์ฟเวอร์พร้อม ใช้โฟลเดอร์ผลลัพธ์ใหม่แต่ละครั้ง (หรือเติม `--reuse-profiles` เพื่อทดสอบการโหลดเซฟซ้ำ):

```powershell
$run = Get-Date -Format 'yyyyMMdd-HHmmss'

# ทดสอบแชตภาษาไทย, ท่าทาง 1–8, ปุ่มปิดเสียง และ Floating Room Badge
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/chat-$run" --chat --gpu

# ทดสอบ Tournament (READY ลงสนาม) + Street Fight
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/play-$run" --tournament --ready --move --gpu

# ทดสอบนำเข้า Custom Skin .skin2 และซิงก์ 3D
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/skin-$run" --skin path\to\Tom_Cat.skin2 --gpu

# ทดสอบบัญชีท้องถิ่น + Market + Panels
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/acc-$run" --account --move --market --gpu

# ทดสอบมือถือจำลอง (844×390)
node tools/cdp_probe.mjs http://127.0.0.1:8777/ 230 ".build/gf2/mobile-$run" --enter --mobile --check
```

อัปโหลดแพ็กเกมใหม่ขึ้น Cloudflare R2 หลังรัน `build.ps1` เต็ม:

```powershell
python tools/r2_upload.py
```

## ข้อควรระวังในการตั้งค่า R2 CORS

S3 API token ปัจจุบันไม่มีสิทธิ์แก้ CORS (`HTTP 403`) ต้องวาง JSON นี้ใน **Cloudflare Dashboard → R2 → `mor2-updates` → Settings → CORS Policy**:

```json
[
  {
    "AllowedOrigins": ["*"],
    "AllowedMethods": ["GET", "HEAD"],
    "AllowedHeaders": ["Range", "If-Range", "Origin", "Content-Type"],
    "ExposeHeaders": ["Content-Range", "Content-Length", "Accept-Ranges", "ETag"],
    "MaxAgeSeconds": 86400
  }
]
```

## งานค้างตามลำดับ

1. **เปิด CORS บน R2 + ทดสอบ Deploy จริง**: หลังวาง CORS Policy บน `mor2-updates` ให้ผูก GitHub repo กับ Cloudflare Pages (root dir: `web`) และทดสอบโหลด `build-manifest.json` + `.ga2` (`HTTP 206`) ผ่านโดเมนจริง
2. **เชื่อม Supabase + Discord OAuth2 + ดีไซน์หน้าล็อกอินใหม่**: ใส่ `SUPABASE_URL` ใน `web/config.js` (ใส่ `SUPABASE_KEY` publishable แล้ว) สร้างตาราง/Storage เก็บเซฟและ `.skin2` และเปลี่ยนหน้าล็อกอินตามแบบที่ผู้ใช้เลือก (Side Drawer / Glass Hero / Cinema Dock)
3. **ย้าย Relay ไป Cloudflare Worker + Durable Object**: แปลง `server/rooms.mjs` ให้รันบน Cloudflare Worker เพื่อเปิดห้องออนไลน์สาธารณะ แล้วกรอก `CHANNEL_URL` ใน `web/config.js`
4. **ตรวจพิกัดคลิกอัตโนมัติใน `flow_check.mjs`**: หลังคืนความละเอียดจาก `1088×612` เป็น `1280×720` ให้ตรวจพิกัด `clickCanvas` ของโหมด `--ready` และ `--move` เมื่อจะรันสคริปต์อัตโนมัติซ้ำ
5. **ฟีเจอร์เกมที่ยังค้าง**: เควสต์ NPC/รางวัล, item pack/คูปอง/สุ่มหลายครั้ง, Endless Dungeon, แชตกระซิบ/กิลด์ และการทดสอบข้ามเครื่อง LAN / มือถือจริง
6. **พื้นที่ดิสก์ในเครื่อง**: `.build/` ใช้พื้นที่ราว 20.6 GB จากโปรไฟล์ Chrome เทสต์เก่า — ลบโฟลเดอร์เทสต์เก่าได้เมื่อต้องการคืนพื้นที่ (เก็บ `.build/gf2/jdk-25*` และไฟล์บิลด์หลักไว้)
