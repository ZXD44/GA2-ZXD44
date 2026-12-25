<div align="center">

<img src="web/fighter.png" alt="GA2-ZXD44 Banner" width="100%" />

# ⚡ GA2-ZXD44

**GetAmped 2 · GetFlix2 (66334) บนเว็บเบราว์เซอร์ ด้วย CheerpJ 4.3, Java 17 และ WebGL2**

[![Live on Vercel](https://img.shields.io/badge/Live-ga2--zxd44.vercel.app-000000?style=flat-square&logo=vercel&logoColor=white)](https://ga2-zxd44.vercel.app)
![Java 17](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![CheerpJ 4.3](https://img.shields.io/badge/CheerpJ-4.3-0F172A?style=flat-square)
![WebGL2](https://img.shields.io/badge/Graphics-WebGL2-990000?style=flat-square&logo=webgl&logoColor=white)
![Cloudflare R2](https://img.shields.io/badge/Assets-Cloudflare%20R2-F38020?style=flat-square&logo=cloudflare&logoColor=white)
![Private](https://img.shields.io/badge/Repo-Private-1E293B?style=flat-square)

[เล่นออนไลน์ทันที](https://ga2-zxd44.vercel.app) · [เริ่มเล่นในเครื่อง](#-เริ่มเล่นในเครื่องและชวนเพื่อน) · [Deploy](#-deploy-บนคลาวด์) · [บิลด์และทดสอบ](#-บิลด์และทดสอบ) · [กฎและสกิล AI](AGENTS.md) · [สถานะ](docs/PLAN.md)

</div>

---

## ✨ ไฮไลต์ฟีเจอร์

| หมวด | รายละเอียด |
| --- | --- |
| **โหมดเกม GetFlix2 แท้** | รัน `GameRoomInfo`, `GameRoomList`, `StageServerRunner.Basic` และ `TournamentTaskChain` ในเบราว์เซอร์เจ้าห้อง รองรับ **My Room**, **Tournament** (กด `READY` สู้จริง), **Street Fight**, **Market**, **Team Battle** (`8001`), **Team Street Fight** (`8002`), **Dogfight** (`8008`) และ **Team Dogfight** (`8009`) |
| **แต่งตัวเต็มระบบ** | เปิด `Player Equipment` ปลดล็อกไอเทมสาธารณะครบทุกหมวด (`style`, `head`, `face`, `body`, `deco`, `accs`, `weapon`, `emo`) พร้อมคำสั่ง `write_mydata` (cmd `21`) ตรวจสิทธิ์ฝั่งเซิร์ฟเวอร์และบันทึกเซฟเจ้าห้อง |
| **นำเข้าสกิน `.skin2`** | เลือกไฟล์ Custom Skin `.skin2` จากหน้าเว็บ สวมใส่ทันที เก็บลงเซฟเจ้าห้อง (`skins/<id>.bin`, สต็อก 50 ช่อง) และซิงก์โมเดล 3D ให้เพื่อนเห็นผ่าน `get_skin` (cmd `13`) |
| **Arcade Tactical Web HUD** | หน้าล็อกอิน **Side Drawer** พร้อมภาพนักสู้หญิง, แถบเมนูเกมบน + เมนูแฮมเบอร์เกอร์ (`☰`), **Floating Room Badge** มุมซ้ายบน, **Floating Chat & Emote Dock** (แชตภาษาไทย 8 ท่าทาง + ปิดเสียง ยุบอัตโนมัติตอนสู้), แจ้งเตือนมุมขวาบน และภาพเต็มขอบ **`1280×720`** |
| **Vercel + Cloudflare R2** | ออนไลน์จริงที่ [ga2-zxd44.vercel.app](https://ga2-zxd44.vercel.app) โดย `vercel.json` proxy `/game/:path*` → Cloudflare R2 (`HTTP 206 Range`) แบบ same-origin ไม่ติด CORS และเตรียม `worker/` (Durable Object) สำหรับห้องออนไลน์ข้ามเน็ต |

---

## 🏗 สถาปัตยกรรมระบบ

```mermaid
flowchart LR
    U["Browser (Desktop / Mobile)<br/>CheerpJ 4.3 · Java 17 · WebGL2"] -->|Same-origin /game/*| V["Vercel Hosting<br/>vercel.json Rewrite"]
    V -->|HTTP 206 Range| R2["Cloudflare R2<br/>mor2-updates/ga2 (1.43 GB)"]
    U <-->|WebSocket Binary| REL["LAN: server/rooms.mjs<br/>Online: worker/ (Durable Object)"]
```

- **เล่นคนเดียว / โฮสต์**: รัน `ChannelServer` และ `StageServer` ในเบราว์เซอร์ เซฟเก็บที่ CheerpJ `/files/server/userdb/getflix2` (บัญชีแยกช่องเซฟด้วย Web Crypto บน `localhost` / HTTPS)
- **ผู้เข้าร่วม (แขก)**: เชื่อมต่อผ่านรหัสห้อง 12 ตัว ใช้ตัวละครชั่วคราว (ไม่เขียนเซฟทับเจ้าห้อง)

---

## 🎮 เริ่มเล่นในเครื่องและชวนเพื่อน

เปิดออนไลน์ได้ทันทีที่ **[ga2-zxd44.vercel.app](https://ga2-zxd44.vercel.app)** หรือรันในเครื่อง/วง LAN:

```powershell
node server/server.mjs
```

1. เปิด `http://127.0.0.1:8777/` ใน Chrome ที่รองรับ WebGL2 (ครั้งแรก CheerpJ 4.3 จะโหลดไฟล์เกมและแคชไว้ในเบราว์เซอร์)
2. เลือกแท็บ **เล่นทันที** (เซฟเดิม), **เข้าสู่ระบบ** หรือ **สมัครใหม่** (รหัสผ่าน 10–128 ตัว) ตั้งชื่อ 1–16 ตัวอักษร เลือกนักสู้ชาย/หญิง แล้วกด **เริ่มเล่น**
3. เมื่อเข้า **My Room** กด **สร้างห้อง** (หรือปุ่มบน Room Badge มุมซ้ายบน) ส่งหมายเลขช่องและรหัส 12 ตัวให้เพื่อนที่ไว้ใจ
4. เพื่อนเปิด IP ส่วนตัวของเครื่องโฮสต์ที่พอร์ตเดียวกัน กด **เข้าร่วม** เลือกห้องจากรายการ LAN แล้วกรอกรหัสให้ตรงตัวพิมพ์
5. สลับโหมดได้จากแถบเมนูเกมด้านบนและเมนู `☰`: **ห้องของฉัน** · **ทัวร์นาเมนต์** · **สตรีทไฟท์** · **Team Battle** · **Dogfight** · **Market** · **Quests** · **Gacha 14 ตู้** · **แต่งตัว** · **สกิน** · **ร้านค้า**

### ปุ่มควบคุม

| ปุ่ม | การทำงาน |
| --- | --- |
| `↑` `↓` `←` `→` | เคลื่อนที่ |
| `Z` | เล็ง |
| `X` / `C` | โจมตีหนัก / โจมตีเบา |
| `V` | กระโดด |
| `Enter` (ช่องแชต) | ส่งข้อความแชตภาษาไทย/อังกฤษขึ้นฟองคำพูดบนหัวตัวละคร |

> มือถือแนะนำเล่นแนวนอน มีปุ่มสัมผัสให้อัตโนมัติบนหน้าจอ

---

## ☁️ Deploy บนคลาวด์

1. **อัปโหลดแพ็กเกมขึ้น Cloudflare R2** (1.43 GB, 83 ไฟล์ — ข้ามไฟล์ที่ขนาดเท่าเดิมอัตโนมัติ):
   ```powershell
   python tools/r2_upload.py
   ```
   > หลังแก้โค้ด Java และรัน `build.ps1 -SkipData` ต้องรันคำสั่งนี้ซ้ำเพื่ออัปเดต `ga2/patch.jar` บน R2
2. **Deploy หน้าเว็บผ่าน Vercel**: ผูกกับ GitHub `ZXD44/GA2-ZXD44` branch `main` — ทุกครั้งที่ `git push` Vercel จะ auto-deploy ให้ผ่าน [vercel.json](vercel.json) (same-origin rewrite `/game/:path*` → R2)
   - *ทางเลือกประหยัด Bandwidth Vercel*: ตั้ง CORS Policy บน R2 `mor2-updates` แล้วสลับ `GAME_BASE_URL` ใน [web/config.js](web/config.js) ไปโหลดตรงจาก R2
3. **เปิดห้องเล่นข้ามอินเทอร์เน็ต (Cloudflare Worker + Durable Object)**:
   ```powershell
   cd worker
   npx wrangler deploy
   ```
   นำ URL `wss://ga2-rooms.<account>.workers.dev/channel` ไปใส่ใน `CHANNEL_URL` ของ [web/config.js](web/config.js) แล้ว push ขึ้น GitHub

ดูคู่มือ Deploy เต็มรูปแบบได้ที่ [.agent/skills/ga2-deploy-vercel-r2/SKILL.md](.agent/skills/ga2-deploy-vercel-r2/SKILL.md)

---

## 🛠 บิลด์และทดสอบ

ต้องมี **JDK 17** บน `PATH`, **Temurin JDK 25** (`.build/gf2/jdk-25*` หรือกำหนด `JAVA25_HOME`), **Python 3** และ **Node.js** (`npm ci` สำหรับ `ws`)

```powershell
# บิลด์เต็ม (ตรวจ SHA-256 ของแพ็ก 66334 และสร้าง web/game/)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1

# บิลด์เร็วเฉพาะโค้ดแพตช์ (เมื่อมี web/game/ ครบแล้ว)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -SkipData

# ชุดตรวจอัตโนมัติ (JS / LAN Relay / Worker / บัญชีท้องถิ่น)
node tools/js_check.mjs
node tools/room_check.mjs
node tools/profile_check.mjs
```

ทดสอบ 2 เบราว์เซอร์จริง และตรวจเว็บโปรดักชัน:

```powershell
node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-chat --chat --gpu
node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-play --tournament --ready --move --gpu
node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-skin --skin path/to/file.skin2 --gpu
node tools/cdp_probe.mjs https://ga2-zxd44.vercel.app/ 210 .build/gf2/vercel-live --enter --check
```

---

## 📁 โครงสร้างโปรเจกต์

```text
GA2-ZXD44/
├── AGENTS.md         # กฎหลักและแผนที่ .agent/ สำหรับ AI coding agent
├── .agent/
│   ├── rules/        # กฎโปรเจกต์, มาตรฐาน UI/HUD และความปลอดภัย/การ deploy
│   └── skills/       # คู่มือ runbook (build-and-test, deploy-vercel-r2, add-mode-or-feature)
├── patch/src/        # โค้ด Java 17 เชื่อมเว็บ (WebClient, ChannelServer, WebStages, LocalTransport, GL/Font/Audio)
├── web/              # หน้าเว็บ Arcade Tactical HUD, Side Drawer Login, WebGL2, Audio/Font, config.js
├── server/           # Node.js HTTP server & WebSocket LAN relay (server.mjs, rooms.mjs)
├── worker/           # Cloudflare Worker + Durable Object relay สำหรับออนไลน์ข้ามเน็ต
├── tools/            # สคริปต์บิลด์, r2_upload.py และชุดทดสอบอัตโนมัติ
├── docs/             # สถานะเทคนิค (PLAN.md) และคู่มือส่งต่องาน (HANDOFF_PROMPT.md)
├── vercel.json       # ตั้งค่า Vercel outputDirectory และ /game/:path* rewrite → R2
└── build.ps1         # สคริปต์บิลด์หลัก
```

---

## ⚠️ ขอบเขตและข้อจำกัด

- ห้องออนไลน์ข้ามเน็ตบน `ga2-zxd44.vercel.app` จะใช้งานได้เมื่อ deploy `worker/` และใส่ `CHANNEL_URL` ใน `web/config.js`
- การ proxy `/game/*` ผ่าน Vercel Rewrite นับเข้าโควตา Bandwidth ของ Vercel Hobby (100 GB/เดือน)
- Discord Login + เซฟบนคลาวด์รอ `SUPABASE_URL` ใน `web/config.js`
- โหมดใหม่ 4 โหมด (`Team Battle`, `Team Street Fight`, `Dogfight`, `Team Dogfight`) ยืนยันระดับ JVM `ChannelCheck` แล้ว ยังไม่ได้ทดสอบเล่นจริงใน Chrome 2 โปรไฟล์
- สกิน `.skin2` ของเจ้าห้องบันทึกถาวร ส่วนแขกเก็บเฉพาะรอบห้องนั้น; แชตใหม่รองรับเฉพาะ Area Chat
- มินิเกมแข่งเตะบอลทำประตู 3D, รางวัลเควสต์ NPC, Endless Dungeon, กิลด์ และจดหมายยังไม่ครบ

ดูรายละเอียดทางเทคนิคทั้งหมดได้ที่ [docs/PLAN.md](docs/PLAN.md) และ [docs/HANDOFF_PROMPT.md](docs/HANDOFF_PROMPT.md)
