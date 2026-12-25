# สถานะพอร์ต GetFlix2 · 25 ธันวาคม 2026

## สรุปสถานะล่าสุด

โปรเจกต์ใช้ **GetFlix2 รุ่น 66334** ร่วมกับ **CheerpJ 4.3, Java 17 และ WebGL2** ตัดระบบห้อง 1.1 ออกจากบิลด์และ `sources/` ทั้งหมดแล้ว และเปิดเล่นออนไลน์จริงบน **[https://ga2-zxd44.vercel.app](https://ga2-zxd44.vercel.app)**

### งานที่เสร็จและผ่านการตรวจสอบแล้ว

- **ระบบห้อง GetFlix2 + โหมดมัลติเพลเยอร์เพิ่ม 4 โหมด (`ced304f`)**:
  - แก้ชนิด `ChannelServerEntry.randomEquipSet` เป็น `java.util.Set<Integer>` และปิด `ga2.hangwatch=off`
  - ปลดล็อกเพิ่ม: **Team Battle** (`gameid=1`, `ssid=8001`), **Team Street Fight** (`gameid=2`, `ssid=8002`), **Dogfight** (`gameid=8`, `ssid=8008`), **Team Dogfight** (`gameid=9`, `ssid=8009`)
  - ทดสอบ 2 โปรไฟล์จริง (`My Room` → `Tournament` → `READY` → ลงสนามสู้จริง `mode=1` → `Street Fight` `mode=4`, 60 FPS, `GL 0`) และผ่าน `ChannelCheck` ครบทั้ง 4 โหมดใหม่
- **ระบบแต่งตัว + ปลดล็อกทั้งหมด + Custom Skin `.skin2`**:
  - `ChannelServer.unlockWardrobe()` ปลดล็อกไอเทมสาธารณะครบ (`style`, `head`, `face`, `body`, `deco`, `accs`, `weapon`, `emo`) พร้อม `PRM_SKINSTOCK = 50`
  - รองรับ `write_mydata` (cmd `21`) ตรวจสิทธิ์ผ่าน `UserInfo.checkValidUpdate` และบันทึกเซฟเจ้าห้องพร้อม rollback
  - นำเข้า `.skin2` (≤ 512 KB), เก็บถาวรใน `skins/<id>.bin` สำหรับเจ้าห้อง และซิงก์ 3D ผ่าน `get_skin` (cmd `13`) — ยืนยันด้วย `Tom_Cat.skin2` ทั้ง 2 ฝั่งและโหลดซ้ำหลังรีเฟรช
- **UI/UX ใหม่ทั้งชุด (Arcade Tactical Theme)**:
  - คืนความละเอียดต้นฉบับ **`1280×720`** พร้อมขยายแคนวาสเต็มขอบแนวนอน
  - ซ่อนแถบส้ม KWT เดิมใน My Room และแถบขาวแชตเดิมใน `TopPanel.updateFrame()`
  - แถบเมนูเกมบน + เมนูแฮมเบอร์เกอร์ `☰`, **Floating Room Badge** มุมซ้ายบน, แจ้งเตือน `#joining`/`#toast` มุมขวาบน และ **Floating Chat & Emote Dock** (แชตภาษาไทย 8 ท่าทาง + ปิดเสียง)
  - หน้าล็อกอิน **Side Drawer** (`เข้าสู่ระบบ` ไม่มี `GETFLIX2` ซ้ำกับโลโก้, `eed2ba5`) พร้อมภาพนักสู้หญิงใหม่ใน `web/fighter.png`
- **GitHub + Cloudflare R2 + Vercel Production (`b94116a`)**:
  - Private repo [`ZXD44/GA2-ZXD44`](https://github.com/ZXD44/GA2-ZXD44) พร้อม `.gitignore`, `AGENTS.md` และ `.agent/` (`rules/` 3 ไฟล์ + `skills/` 3 สกิล)
  - ล้างโปรไฟล์เทสต์เก่าใน `.build/` คืนพื้นที่ **22,523.8 MB (~22.0 GB)** (เหลือ `298.3 MB`) และลบไฟล์ดีบักเก่า 3 ไฟล์ (`f5985ed`)
  - อัปโหลด `web/game/` ครบ **83 ไฟล์ (1,426.8 MB)** ขึ้น Cloudflare R2 `mor2-updates/ga2/` ผ่าน `tools/r2_upload.py` และซิงก์ `ga2/patch.jar` รุ่นล่าสุดแล้ว
  - สร้างโปรเจกต์ Vercel `ga2-zxd44` (`prj_4OgaQVgl0CCtMElPprYKQOIwaxzz`) ผูก GitHub `main` และเพิ่ม same-origin rewrite `/game/:path*` → R2 ใน `vercel.json` เพื่อเลี่ยง R2 CORS blocker
  - เตรียม `worker/` (`wrangler.toml`, `src/index.mjs`) พอร์ต `server/rooms.mjs` เป็น Cloudflare Worker + Durable Object (`RoomLobby`)

## ชุดที่ใช้งานทางเทคนิค

- `build.ps1` ผลิตไฟล์ใต้ `web/game` เพียงชุดเดียว ใช้ Java 17 ใน CheerpJ 4.3 กับ WebGL2
- `tools/GetFlixBuild.java` ปรับ class major `69 → 61` ของ 3,103 คลาส และแก้ 7 พาธโหลดแพ็ก (อ่าน 79 ทรัพยากรจาก `classes.ga2`)
- ตรึงแพ็กข้อมูลรุ่น 66334 ไว้ใน `sources/GetFlix2-66334/bin` ตรวจด้วย `SHA256SUMS`
- `tools/gen_glweb.py` สร้าง 55 GLWeb bindings (32 bone matrices, JPEG decode, Canvas2D font, HTML Audio BGM, Web Audio voices)
- เผยแพร่ `.ga2` 7 ไฟล์ (`1–5`, `gs`, `fs`) ผ่าน HTTP Range, ฟอนต์ 3 ไฟล์, ไอคอน 1 รูป, เพลง 62 ไฟล์ และ `lang/tw.txt` (2,252 ข้อความแทนที่)

## หลักฐานการตรวจสอบล่าสุด

| การตรวจ | ผลและตำแหน่ง |
| --- | --- |
| บิลด์เต็ม / `ChannelCheck` | `build.ps1 -SkipData` ผ่าน `-Xverify:all`, โหลด 3,054/3,103 คลาส, ผ่าน wardrobe, `write_mydata`, `.skin2`, extra modes (`1, 2, 8, 9`), shop/gacha 14 ตู้/quest 2, My Room & Tournament 2 คน |
| Tournament + Street Fight 2 คน | ผ่าน `mode 14 → 2 → READY → 1 → 4` (60 FPS, `GL 0`, ไม่มี error) |
| `.skin2` + HUD + แชต + 8 ท่าทาง + ปิดเสียง | ยืนยัน `Tom_Cat.skin2` ซิงก์ 2 ฝั่งและโหลดจากเซฟซ้ำได้, แชตไทย, ท่าทาง 1–8, `bgm.muted`/`masterGain` และ Room Badge |
| Side Drawer Login (`eed2ba5`) | `.build/gf2/login-check` (`flow_check.mjs --account --gpu`) ผ่าน 2 เบราว์เซอร์ครบ |
| สคริปต์เว็บและเครือข่าย | `js_check.mjs` (รวม `worker/src/index.mjs`), `room_check.mjs`, `profile_check.mjs` ผ่านทั้งหมด (exit 0) |
| Vercel Live Production (`b94116a`) | `https://ga2-zxd44.vercel.app/` — `/game/build-manifest.json` HTTP 200, `/game/bin/1.ga2` (`bytes=0-63`) HTTP 206, `cdp_probe.mjs` (`.build/gf2/vercel-live`) ผ่าน `GetFlix2 My Room PASS`, `WebGL PASS`, `hung=false` |

## ข้อจำกัด

- `ga2-zxd44.vercel.app` เล่นคนเดียวได้ทันที แต่ห้องออนไลน์ข้ามเน็ตต้อง deploy `worker/` (`npx wrangler deploy`) และกรอก `CHANNEL_URL` ใน `web/config.js`
- การ proxy `/game/*` ผ่าน Vercel Rewrite นับเข้าโควตา Vercel Hobby bandwidth (100 GB/เดือน) — ควรตั้ง CORS Policy บน R2 แล้วสลับกลับไปโหลดตรงเมื่อมีผู้เล่นเยอะ
- `SUPABASE_URL` และระบบ Discord OAuth2 + เซฟบนคลาวด์ยังไม่ได้ตั้งค่า (มีเฉพาะ `SUPABASE_KEY` แบบ publishable ใน `web/config.js`)
- โหมดใหม่ 4 โหมดยังไม่ได้ทดสอบเปิดใน Chrome 2 โปรไฟล์; มินิเกมเตะบอลทำประตู 3D, รางวัลเควสต์ NPC และ Endless Dungeon ยังไม่ได้เริ่มทำ
- ไฟล์ประวัติอ้างอิงนอกบิลด์ 4 ไฟล์ใน `extract/` ยังคงอยู่ตามข้อกำหนดห้ามแก้ต้นทาง

ดูคู่มือการทำงานและงานต่อได้ที่ [HANDOFF_PROMPT.md](HANDOFF_PROMPT.md) และ [AGENTS.md](../AGENTS.md)
