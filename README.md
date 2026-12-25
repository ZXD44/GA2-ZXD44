<div align="center">

<img src="web/fighter.png" alt="GA2-ZXD44 Banner" width="100%" />

# ⚡ GA2-ZXD44

**GetAmped 2 · GetFlix2 (66334) บนเว็บเบราว์เซอร์ ด้วย CheerpJ 4.3, Java 17 และ WebGL2**

![Java 17](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![CheerpJ 4.3](https://img.shields.io/badge/CheerpJ-4.3-0F172A?style=flat-square)
![WebGL2](https://img.shields.io/badge/Graphics-WebGL2-990000?style=flat-square&logo=webgl&logoColor=white)
![Node.js](https://img.shields.io/badge/Relay-Node.js%20%2B%20WS-339933?style=flat-square&logo=nodedotjs&logoColor=white)
![Cloudflare R2](https://img.shields.io/badge/Assets-Cloudflare%20R2-F38020?style=flat-square&logo=cloudflare&logoColor=white)
![Private](https://img.shields.io/badge/Repo-Private-1E293B?style=flat-square)

[วิธีเริ่มเล่น](#-เริ่มเล่นในเครื่องและชวนเพื่อน) · [สถาปัตยกรรม](#-สถาปัตยกรรมระบบ) · [บิลด์และทดสอบ](#-บิลด์และทดสอบ) · [ขึ้นคลาวด์](#-deploy-บนคลาวด์) · [สถานะโปรเจกต์](docs/PLAN.md) · [คู่มือส่งต่องาน](docs/HANDOFF_PROMPT.md)

</div>

---

## ✨ ไฮไลต์ฟีเจอร์

| หมวด | รายละเอียด |
| --- | --- |
| **ระบบห้อง GetFlix2 แท้** | รัน `GameRoomInfo`, `GameRoomList`, `StageServerRunner.Basic` และ `TournamentTaskChain` ในเบราว์เซอร์เจ้าห้อง เล่นร่วมกันได้จริงทั้ง **My Room**, **Tournament** (รอห้อง + กด `READY` ลงสนามสู้จริง), **Street Fight** และ **Market** |
| **แต่งตัวเต็มระบบ** | เปิด `Player Equipment` ปลดล็อกไอเทมสาธารณะครบทุกหมวด (`style`, `head`, `face`, `body`, `deco`, `accs`, `weapon`, `emo`) พร้อมคำสั่ง `write_mydata` (cmd `21`) ตรวจสิทธิ์ฝั่งเซิร์ฟเวอร์และบันทึกเซฟเจ้าห้อง |
| **นำเข้าสกิน `.skin2`** | เลือกไฟล์ Custom Skin `.skin2` จากหน้าเว็บ สวมใส่ทันที เก็บลงเซฟเจ้าห้อง (`skins/<id>.bin`, สต็อก 50 ช่อง) และซิงก์โมเดล 3D ให้เพื่อนเห็นผ่าน `get_skin` (cmd `13`) |
| **Arcade Tactical Web HUD** | แถบเมนูเกมบน + เมนูแฮมเบอร์เกอร์ (`☰`), **Floating Room Badge** มุมซ้ายบน (ย่อ/ขยายได้ + ปุ่มคัดลอกรหัส), **Floating Chat & Emote Dock** รองรับแชตภาษาไทย 8 ท่าทาง ปุ่มปิดเสียง ยุบอัตโนมัติตอนสู้, ภาพเต็มขอบ `1280×720` และการ์ดล็อกอิน Dark Glass |
| **พร้อมขึ้นคลาวด์** | แยกโค้ดเว็บออกจากแพ็กเกม **1.43 GB** รองรับโหลดอัตโนมัติจาก **Cloudflare R2** (`HTTP 206 Range`) ผ่าน `web/config.js` + `tools/r2_upload.py` และเตรียมพร้อมเชื่อม **Supabase** |

---

## 🏗 สถาปัตยกรรมระบบ

```mermaid
flowchart LR
    H["Host Browser<br/>CheerpJ 4.3 · Java 17 · WebGL2<br/>ChannelServer + StageServer"] <-->|WebSocket Binary| R["Node.js Relay<br/>server/server.mjs · rooms.mjs"]
    G["Friend Browser<br/>CheerpJ 4.3 · WebGL2<br/>Guest Client"] <-->|WebSocket Binary| R
    H -.->|HTTP 206 Range| A["Game Assets 1.43 GB<br/>Local ./game/ or Cloudflare R2"]
    G -.->|HTTP 206 Range| A
```

- **โฮสต์ (เจ้าห้อง)**: รัน `ChannelServer` และ `StageServer` ในเบราว์เซอร์ เซฟเก็บที่ CheerpJ `/files/server/userdb/getflix2` (รองรับบัญชีแยกช่องเซฟด้วย Web Crypto บน `localhost` / HTTPS)
- **ผู้เข้าร่วม (แขก)**: เชื่อมต่อผ่านรหัสห้อง 12 ตัวในวงเครือข่ายส่วนตัว ใช้ตัวละครชั่วคราว (ไม่เขียนเซฟทับเจ้าห้อง)

---

## 🎮 เริ่มเล่นในเครื่องและชวนเพื่อน

ต้องมีไฟล์เกมที่บิลด์แล้วใน `web/game/build-manifest.json` (หรือดูขั้นตอนบิลด์ด้านล่าง)

```powershell
node server/server.mjs
```

1. เปิด `http://127.0.0.1:8777/` ใน Chrome ที่รองรับ WebGL2 (ครั้งแรก CheerpJ 4.3 จะโหลดไฟล์เกมและเก็บแคชไว้ในเบราว์เซอร์)
2. เลือกแท็บ **เล่นทันที** (เซฟเดิม), **เข้าสู่ระบบ** หรือ **สมัครใหม่** (รหัสผ่าน 10–128 ตัว) ตั้งชื่อ 1–16 ตัวอักษร เลือกนักสู้ชาย/หญิง แล้วกด **เริ่มเล่น**
3. เมื่อเข้า **My Room** กด **สร้างห้อง** (หรือปุ่มบน Room Badge มุมซ้ายบน) ส่งหมายเลขช่องและรหัส 12 ตัวให้เพื่อนที่ไว้ใจ เจ้าห้องต้องเปิดแท็บนี้ค้างไว้
4. เพื่อนเปิด IP ส่วนตัวของเครื่องโฮสต์ที่พอร์ตเดียวกัน กด **เข้าร่วม** เลือกห้องจากรายการ LAN แล้วกรอกรหัสให้ตรงตัวพิมพ์
5. สลับโหมดได้จากแถบเมนูเกมด้านบน: **ห้องของฉัน** · **ทัวร์นาเมนต์** · **สตรีทไฟท์** · **แต่งตัว** · **สกิน** · **ร้านค้า** และพื้นที่เสริม (`Market`, `Quests`, `Gacha 14 ตู้`) ในเมนู `☰`
6. สำหรับ **Tournament** เจ้าห้องกดเข้า `ทัวร์นาเมนต์` ก่อน แล้วให้เพื่อนตามเข้าและกด **READY** ทั้งสองฝั่ง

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

## 🛠 บิลด์และทดสอบ

ต้องมี **JDK 17** บน `PATH`, **Temurin JDK 25** (`.build/gf2/jdk-25*` หรือกำหนด `JAVA25_HOME`), **Python 3** และ **Node.js** (`npm ci` สำหรับ `ws`)

```powershell
# บิลด์เต็ม (ตรวจ SHA-256 ของแพ็ก 66334 และสร้าง web/game/)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1

# บิลด์เร็วเฉพาะโค้ดแพตช์ (เมื่อมี web/game/ ครบแล้ว)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -SkipData

# ชุดตรวจอัตโนมัติ (JS / LAN Relay / บัญชีท้องถิ่น)
node tools/js_check.mjs
node tools/room_check.mjs
node tools/profile_check.mjs
```

ทดสอบ 2 เบราว์เซอร์แยกโปรไฟล์จริง (ต้องเปิด `node server/server.mjs` ค้างไว้):

```powershell
# My Room + แชตภาษาไทย + 8 ท่าทาง + ปิดเสียง + Room Badge
node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-chat --chat --gpu

# Tournament (READY ลงสนามสู้จริง) + Street Fight
node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-play --tournament --ready --move --gpu

# นำเข้าไฟล์ .skin2 และซิงก์ 3D 2 ฝั่ง
node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-skin --skin path/to/file.skin2 --gpu
```

---

## ☁️ Deploy บนคลาวด์

โครงสร้างโปรเจกต์แยกโค้ดและไฟล์ขนาดใหญ่เรียบร้อยแล้ว:
- **โค้ด (`GitHub Private`)**: ไม่ push `.build/`, `extract/`, `sources/`, `web/game/`, คีย์ลับ หรือเซฟผู้เล่น
- **ไฟล์เกม (`Cloudflare R2`)**: อัปโหลด `web/game/` (83 ไฟล์, 1,426.8 MB) ด้วยสคริปต์มาตรฐานไม่พึ่งแพ็กเกจเสริม:
  ```powershell
  python tools/r2_upload.py
  ```
  - [web/config.js](web/config.js) สลับใช้ `./game/` บน `localhost`/`127.0.0.1` และใช้ URL ของ R2 อัตโนมัติเมื่อขึ้นโดเมนจริง
  - ต้องตั้งค่า **CORS Policy** บน Bucket R2 ให้รองรับ `GET`, `HEAD` และ `Range` header (ดู JSON ใน [docs/HANDOFF_PROMPT.md](docs/HANDOFF_PROMPT.md))

---

## 📁 โครงสร้างโปรเจกต์

```text
GA2-ZXD44/
├── patch/src/        # โค้ด Java 17 เชื่อมเว็บ (WebClient, ChannelServer, WebStages, LocalTransport, GL/Font/Audio)
├── web/              # หน้าเว็บ Arcade Tactical HUD, WebGL2, Audio/Font, Config, Room Client
├── server/           # Node.js HTTP server & WebSocket LAN relay (server.mjs, rooms.mjs)
├── tools/            # สคริปต์บิลด์, r2_upload.py และชุดทดสอบ (ChannelCheck, flow_check, js/room/profile check)
├── docs/             # รายละเอียดทางเทคนิค (PLAN.md) และคู่มือส่งต่องาน (HANDOFF_PROMPT.md)
└── build.ps1         # สคริปต์บิลด์หลัก
```

---

## ⚠️ ขอบเขตและข้อจำกัด

- ใช้เฉพาะเครือข่ายที่ไว้ใจ (อย่าเปิดพอร์ต HTTP ในเครื่องสู่สาธารณะ)
- ห้อง Tournament รองรับ **1 ห้องต่อช่อง LAN** (เจ้าห้องเป็นผู้สร้าง)
- สกิน `.skin2` ของเจ้าห้องบันทึกถาวร ส่วนแขกเก็บเฉพาะรอบห้องนั้น
- แชตใหม่รองรับเฉพาะ **Area Chat** ในห้อง (ยังไม่แยกกระซิบ/กิลด์)
- ระบบ **Endless**, รางวัลเควสต์ NPC, ไอเทมแพ็ก/คูปอง, กิลด์ และจดหมายยังไม่ครบทุกระบบ
- โหมดบัญชีท้องถิ่นใช้ได้บน `localhost`, `127.0.0.1` หรือ `HTTPS` เท่านั้น; ไฟล์เซฟในเบราว์เซอร์ไม่ได้เข้ารหัส

ดูรายละเอียดและหลักฐานการทดสอบทั้งหมดได้ที่ [docs/PLAN.md](docs/PLAN.md) และ [docs/HANDOFF_PROMPT.md](docs/HANDOFF_PROMPT.md)
