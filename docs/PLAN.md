# สถานะพอร์ต GetFlix2 · 25 ธันวาคม 2026

## สรุปสถานะล่าสุด

โปรเจกต์ใช้ **GetFlix2 รุ่น 66334** ร่วมกับ **CheerpJ 4.3, Java 17 และ WebGL2** โดยตัดระบบห้อง 1.1 ออกจากบิลด์และ `sources/` ทั้งหมดแล้ว (เหลือเฉพาะไฟล์อ้างอิงอ่านอย่างเดียวใน `extract/` ตามข้อกำหนด)

### งานที่เสร็จและผ่านการตรวจสอบแล้ว

- **ระบบห้อง GetFlix2 + Tournament สู้จริง**:
  - แก้ชนิดฟิลด์ `ChannelServerEntry.randomEquipSet` เป็น `java.util.Set<Integer>` ให้ตรงกับ `TournamentStageTask`
  - ปิด `ga2.hangwatch=off` ใน `WebClient.java` เพื่อกัน `ThreadMXBean` ที่ CheerpJ ไม่รองรับ
  - ทดสอบ 2 โปรไฟล์จริง (`My Room` → ห้องรอ `Tournament` แสดง MASTER/สมาชิกครบ 2 คน → กด `READY` → ลงสนามสู้จริง `mode=1` → `Street Fight` `mode=4`, 60 FPS, `GL 0`, ไม่มี error)
- **ระบบแต่งตัว + ปลดล็อกทั้งหมด + เซฟจริง**:
  - `ChannelServer.unlockWardrobe()` ปลดล็อกไอเทมสาธารณะครบ (`style`, `head`, `face`, `body`, `deco`, `accs`, `weapon`, `emo`) และขยาย `PRM_SKINSTOCK` เป็น 50 ช่อง
  - เพิ่ม `write_mydata` (cmd `21`) ตรวจสิทธิ์ด้วย `UserInfo.checkValidUpdate` กันปลอม `name`/`adminflag` และบันทึกเซฟเจ้าห้องพร้อม rollback
  - ทดสอบเปิด `Player Equipment`, เปลี่ยนคลาสเป็น `Spy` และซิงก์สถานะทั้งสองฝั่ง
- **ระบบนำเข้า Custom Skin `.skin2`**:
  - รองรับอัปโหลดไฟล์ `.skin2` (≤ 512 KB) ผ่าน `write_mydata`, ถอด/ตรวจ `PlayerSkinCipherData`, บันทึกถาวรลง `skins/<id>.bin` สำหรับเจ้าห้อง และซิงก์ผ่าน `get_skin` (cmd `13`) + `BasicAmpedEvent(110)`
  - ทดสอบจริงด้วยไฟล์ `Tom_Cat.skin2` บน Chrome 2 โปรไฟล์: แสดงผล 3D ทั้งเจ้าห้องและเพื่อน และโหลดกลับจากเซฟอัตโนมัติหลังปิด-เปิดเบราว์เซอร์ใหม่
- **UI/UX ใหม่ทั้งชุด (Arcade Tactical Theme)**:
  - คืนความละเอียดต้นฉบับ **`1280×720`** (เอาแพตช์บีบ `1088×612` ออก) และขยายแคนวาสเต็มขอบจอแนวนอน
  - ซ่อนแถบส้ม KWT เดิม (`menucnt`, `intro`, `topmenu`, `mailmenu`) ใน `MyRoomStagePanel` และแถบขาวแชตเดิม (`chatboard`, `helpmenu`, `chatpop`) ใน `TopPanel.updateFrame()`
  - แถบเมนูเกมบน: สถานะห้อง (`● 2 คน · 60 FPS`), โหมดเกมหลัก, ปุ่มลัด `แต่งตัว | สกิน | ร้านค้า`, ปุ่มสีทอง `สร้างห้อง/ห้องของฉัน`, เมนูแฮมเบอร์เกอร์ `☰` รวม `Market`, `Quests`, `Gacha 14 ตู้`, ภาษา, เต็มจอ, ติดตั้งแอป, บันทึกระบบ และออกจากเกม
  - **Floating Room Badge** มุมซ้ายบน (เฉพาะ My Room, ย่อ/ขยายได้ + ปุ่มคัดลอกรหัส) และแจ้งเตือน `#joining` / `#toast` มุมขวาบนแบบ Dark Glass
  - **Floating Chat & Emote Dock** มุมล่างซ้าย: พิมพ์แชตภาษาไทย/อังกฤษกด `Enter` ขึ้นฟองคำพูดบนหัวตัวละคร 2 ฝั่ง, ท่าทาง 8 ท่า, ปุ่มปิด/เปิดเสียง และยุบอัตโนมัติในโหมดต่อสู้
  - การ์ดล็อกอิน Dark Glass พร้อมแท็บ `เล่นทันที | เข้าสู่ระบบ | สมัครใหม่`, การ์ดเลือกชาย/หญิง, ปุ่มแสดง/ซ่อนรหัสผ่าน และภาพพื้นหลังนักสู้หญิงใหม่ใน `web/fighter.png`
- **GitHub ส่วนตัว + Cloudflare R2**:
  - สร้าง private repo [`ZXD44/GA2-ZXD44`](https://github.com/ZXD44/GA2-ZXD44) พร้อม `.gitignore` กันไฟล์ใหญ่/คีย์ลับ/เซฟ (60 ไฟล์, ใหญ่สุด 1.79 MB)
  - เพิ่ม `tools/r2_upload.py` (Python stdlib, multipart 32 MB) อัปโหลด `web/game/` ครบ **83 ไฟล์ (1,426.8 MB)** ขึ้น `mor2-updates/ga2/` แล้ว
  - ทดสอบ public GET ผ่าน (`build-manifest.json` HTTP 200, `bin/1.ga2` `Range: bytes=0-63` HTTP 206)
  - เพิ่ม `web/config.js` สลับใช้ `./game/` บน `localhost`/`127.0.0.1` และ R2 URL บนโดเมนจริง โดย rewrite `/game/*` ใน `web/assets.js` พร้อมใส่ `SUPABASE_KEY` (publishable key)

## ชุดที่ใช้งานทางเทคนิค

- `build.ps1` ผลิตไฟล์ใต้ `web/game` เพียงชุดเดียว ใช้ Java 17 ใน CheerpJ 4.3 กับ WebGL2
- `tools/GetFlixBuild.java` ใช้ Class-File API รักษาเมธอดต้นฉบับของ 3,103 คลาส ปรับ major `69 → 61` และแก้ 7 พาธโหลดแพ็ก (อ่าน 79 ทรัพยากรจาก `classes.ga2` ด้วย `KxrFile`)
- ตรึงแพ็กข้อมูลรุ่น 66334 ไว้ใน `sources/GetFlix2-66334/bin` และตรวจด้วย `SHA256SUMS` ทุกครั้งที่บิลด์เต็ม
- `tools/gen_glweb.py` สร้าง 55 GLWeb bindings (32 bone matrices, max 4 weights, JPEG decode ฝั่งเบราว์เซอร์, Canvas2D font, HTML Audio BGM, Web Audio voices)
- เผยแพร่ `.ga2` 7 ไฟล์ (`1–5`, `gs`, `fs`) ผ่าน HTTP Range, ฟอนต์ 3 ไฟล์, ไอคอน 1 รูป, เพลง 62 ไฟล์ และ `lang/tw.txt` (2,252 ข้อความแทนที่)
- `patch/src/ga2/server` มี `ChannelServer` สำหรับเว็บ ใช้ `StageServerRunner` และ `StageServer` ของ GetFlix2 เดิม ร่วมกับ `LocalTransport` และ `server/rooms.mjs`

## หลักฐานการตรวจสอบล่าสุด

| การตรวจ | ผลและตำแหน่ง |
| --- | --- |
| บิลด์เต็ม / JVM 17 | `build.ps1 -SkipData` ผ่าน `-Xverify:all`, โหลด 3,054/3,103 คลาส (desktop-only=49), ร้าน 5,716, กาชา 14 ตู้, เควสต์ 799 |
| `ChannelCheck` | ผ่าน wardrobe unlock, `write_mydata`, `.skin2` + `get_skin`, shop 1 รายการ + rollback, gacha 14 ตู้, quest 2, My Room 2 คน, Tournament 2 คน, แยกโปรไฟล์ |
| Tournament + Street Fight 2 คน | `.build/gf2/pair-20261225-090029` ผ่าน `mode 14 → 2 → READY → 1 → 4` (60 FPS, `GL 0`, ไม่มี error) |
| หน้าแต่งตัว `1280×720` | `.build/gf2/hud1280-20261225-092042`, `.build/gf2/equipsync-20261225-092451` เห็นปุ่มครบ เลือกคลาส `Spy` และปิดซิงก์ 2 ฝั่ง |
| `.skin2` + HUD + แชต + 8 ท่าทาง + ปิดเสียง | `.build/gf2/skin-hud-20261225-095841` ยืนยัน `Tom_Cat.skin2` ซิงก์ 2 ฝั่งและโหลดจากเซฟซ้ำได้, แชตไทย `สวัสดีเพื่อน!`, ท่าทาง 1–8, `bgm.muted`/`masterGain`, Room Badge และภาพ `title.png` ใหม่ |
| สคริปต์เว็บและเครือข่าย | `js_check.mjs`, `room_check.mjs`, `profile_check.mjs` ผ่านทั้งหมด (exit 0) |
| Cloudflare R2 | `build-manifest.json` HTTP 200 (`477` bytes), `bin/1.ga2` `Range: bytes=0-63` HTTP 206 (`Accept-Ranges: bytes`) |

## ข้อจำกัด

- S3 token ของ R2 ไม่มีสิทธิ์แก้ CORS (`HTTP 403`) ต้องตั้ง CORS Policy ใน Cloudflare Dashboard ก่อนเปิดเล่นผ่าน Cloudflare Pages/โดเมนจริง
- ยังไม่ได้ตั้งค่า `SUPABASE_URL` และ `CHANNEL_URL` (Cloudflare Worker + Durable Object) ใน `web/config.js`
- ระบบห้อง Tournament จำกัด 1 ห้องต่อช่อง LAN; แชตใหม่รองรับเฉพาะ Area Chat; สกินแขกไม่ถูกเซฟลงเครื่องเจ้าห้อง
- ยังไม่ได้ทดสอบข้ามเครื่องจริงใน LAN, โทรศัพท์จริง, การฟังเสียงลำโพงจริงหลังกดปิดเสียง และหน้าจอ Ultrawide 21:9
- ไฟล์ประวัติอ้างอิงนอกบิลด์ 4 ไฟล์ใน `extract/` ยังคงอยู่ตามข้อกำหนดห้ามแก้ต้นทาง

ดูขั้นตอนทดสอบและงานต่อได้ที่ [HANDOFF_PROMPT.md](HANDOFF_PROMPT.md)
