<div align="center">

<img src="docs/media/icon.png" alt="GetFlix2 Icon" width="104" height="104" />

# GA2-ZXD44 · GetFlix2 66334

**GetAmped 2 (GetFlix2 66334) Native Android APK · OpenGL ES 3.0 · Thai UI · Tailscale LAN**

[![Download APK](https://img.shields.io/badge/Download-v0.1.0%20APK-22C55E?logo=github&logoColor=white)](https://github.com/ZXD44/GA2-ZXD44/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--34)-3DDC84?logo=android&logoColor=white)](android/AndroidManifest.xml)
[![OpenGL ES](https://img.shields.io/badge/OpenGL%20ES-3.0-5586A4?logo=opengl&logoColor=white)](android/game-src/kotori/gfx/GLAndroid.java)
[![FPS](https://img.shields.io/badge/FPS-60--118-FACC15)](docs/ARCHITECTURE.md)
[![Multiplayer](https://img.shields.io/badge/Multiplayer-Tailscale%20%2F%20LAN-4B5563?logo=tailscale&logoColor=white)](docs/MULTIPLAYER_GUIDE.md)
[![R2](https://img.shields.io/badge/Assets-Cloudflare%20R2%20(1.38%20GiB)-F38020?logo=cloudflare&logoColor=white)](android/assets/r2-manifest.json)

[ภาษาไทย](#ภาษาไทย) · [English](#english) · [Screenshots](#screenshots) · [Build](#build)

<br />

<img src="docs/media/myroom-multiplayer.jpg" alt="GetFlix2 Native Android 2-Player Tailscale Multiplayer on iQOO 12" width="100%" />

*2-player Tailscale multiplayer verified between **iQOO 12 (Host)** and **LDPlayer 9 (Join)**.*

</div>

---

## ภาษาไทย

พอร์ตเกม **GetAmped 2 (GetFlix2 66334)** แบบ **Native Android APK** รัน bytecode ต้นฉบับปี 2008 บน Android ART + OpenGL ES 3.0 โดยคงหน้าตาและปุ่มเดิมครบ พร้อมภาษาไทย ปุ่มสัมผัส และระบบเล่นกับเพื่อนผ่าน Tailscale/LAN

### จุดเด่น
- **ลื่น 60–118 FPS** — เรนเดอร์ผ่าน OpenGL ES 3.0 แบบ Native (`DirectByteBuffer` + VSync)
- **ภาษาไทย & ปุ่มสัมผัส** — แปลเมนู ไอเทม เควสต์ และบทสนทนา พร้อมจอยลอย 8 ทิศ + ปุ่ม `C X V Z F Space`
- **โหลดสกิน `.skin2` ได้ทุกไฟล์** — เลือกไฟล์จากแอป Files (สูงสุด 16 MiB) ปลดล็อกสิทธิ์ผู้สร้างอัตโนมัติ และบันทึกสวมใส่ถาวรไม่หลุดเมื่อเปลี่ยนอุปกรณ์
- **เล่นกับเพื่อนได้ทันที** — เซิร์ฟเวอร์ในตัว (TCP `7000/8000/8001`) ตรวจหา IP Tailscale อัตโนมัติ
- **แพ็กเกมโหลดบนมือถือ** — ดาวน์โหลด 74 ไฟล์ (1.38 GiB) จาก Cloudflare R2 ครั้งแรกที่เปิดแอป รองรับโหลดต่อเมื่อหลุด

### วิธีติดตั้งและเล่น
1. ดาวน์โหลด [**`GA2-ZXD44-v0.1.0.apk`**](https://github.com/ZXD44/GA2-ZXD44/releases/latest) (7.5 MB) ไปติดตั้งบน Android 8.0+
2. เปิดแอปแล้วกด **โหลด / ตรวจไฟล์** (รอโหลดแพ็กเกมครั้งแรกให้ครบ 74/74)
3. **เล่นกับเพื่อน:** ต่อ **Tailscale** วงเดียวกัน → Host เลือก `เปิดห้อง` แล้วคัดลอก IP (`100.x.x.x`) → เพื่อนเลือก `เข้าห้องเพื่อน` วาง IP → กด **เริ่มเล่น**
4. **ล็อกอิน:** ตั้ง `รหัสผู้ใช้` ไม่ซ้ำกันและใส่รหัสผ่านอะไรก็ได้ (สร้างตัวละครและเซฟอัตโนมัติบนเครื่อง Host)

> เคยลงเวอร์ชัน `debug` มาก่อน? ถอนติดตั้งครั้งเดียวก่อนลง `v0.1.0` (release signature คนละคีย์) · คู่มือละเอียด: [docs/MULTIPLAYER_GUIDE.md](docs/MULTIPLAYER_GUIDE.md)

---

## English

Native **Android APK** port of **GetAmped 2 (GetFlix2 66334)** running the original 2008 bytecode directly on Android ART + OpenGL ES 3.0 with the classic UI intact, Thai localization, touch controls, full `.skin2` support, and embedded Tailscale/LAN multiplayer.

### Highlights
- **60–118 FPS Native GLES 3.0** — Client-side `DirectByteBuffer` streaming in [`GLAndroid.java`](android/game-src/kotori/gfx/GLAndroid.java) with VSync and touch coalescing in [`AndroidConsole.java`](android/game-src/kotori/app/AndroidConsole.java).
- **Thai Localization & Touch Controls** — Translated UI/items/quests/dialogue, Thai font shaping, and multi-touch overlay (`8-way joystick`, `C X V Z F Space`).
- **Universal `.skin2` Import & Persistent Equip** — Pick any `.skin2` (up to 16 MiB) via Android Files; auto-unlocks creator checks, saves to wardrobe, and stays equipped across gear changes.
- **Embedded Tailscale/LAN Server** — Built-in [`ChannelServer.java`](android/game-src/ga2/server/ChannelServer.java) (TCP `7000/8000/8001`) with automatic Tailscale IP detection.
- **Resumable R2 Packs** — 74 pack files (`1.38 GiB`) downloaded from Cloudflare R2 on first launch via HTTP Range resume.

### Quick Start
1. Install [**`GA2-ZXD44-v0.1.0.apk`**](https://github.com/ZXD44/GA2-ZXD44/releases/latest) (7.5 MB, Android 8.0+) and tap **โหลด / ตรวจไฟล์** to fetch game packs.
2. **Multiplayer:** Connect both devices to **Tailscale** → Host picks `เปิดห้อง` & copies `100.x.x.x` → Friend picks `เข้าห้องเพื่อน`, pastes IP → tap **เริ่มเล่น**.
3. **Login:** Enter any unique username and password (auto-creates & persists on Host).

> Upgrading from an earlier debug APK? Uninstall it once before installing `v0.1.0`. Full guide: [docs/MULTIPLAYER_GUIDE.md](docs/MULTIPLAYER_GUIDE.md)

---

## Screenshots

| Tailscale Launcher (`74/74 READY`) | Authentic 2008 Title Screen |
| :---: | :---: |
| ![Launcher](docs/media/launcher-tailscale.jpg) | ![Title](docs/media/title-2008.jpg) |

| Player Equipment & Scaled HUD | World Map (All Areas Unlocked) |
| :---: | :---: |
| ![Equipment](docs/media/player-equipment.jpg) | ![World Map](docs/media/worldmap.jpg) |

| Prime Market (3D) | Downtown Street Fight (3D) |
| :---: | :---: |
| ![Prime Market](docs/media/prime-market.jpg) | ![Street Fight](docs/media/street-fight.jpg) |

---

## Performance & Architecture

Measured on **iQOO 12 (Snapdragon 8 Gen 3 · My Room 3D · 193 draws/frame)**:

| Renderer Stage | FPS | Avg `draw=` |
| :--- | :---: | :---: |
| Initial VBO offset-0 | `14.6 FPS` | `~65.0 ms` |
| Ring-streamed VBO (144 KB) | `43.1 FPS` | `20.39 ms` |
| **DirectBuffer + VSync (Current)** | **`60.0 – 118.2 FPS`** | **`1.04 – 2.19 ms`** |

```mermaid
flowchart LR
    A["GetFlix2 66334"] --> B["AndroidGetFlixBuild"]
    B --> C["AndroidRelocate"]
    C --> D["AndroidPatch (260 classes)"]
    D --> E["d8 + aapt2 + apksigner (7.5 MB)"]
    E --> F["ART · GLES 3.0 · ChannelServer · R2"]
```

Deep dive: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) · Multiplayer: [docs/MULTIPLAYER_GUIDE.md](docs/MULTIPLAYER_GUIDE.md)

---

## Build

Requires **JDK 17**, **JDK 25**, **Android SDK 34**, and **Python 3** (plus local read-only `extract/` & `sources/`).

```powershell
# Full build
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1

# Fast incremental debug build
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1 -SkipData

# Signed release APK (uses local\release.keystore, gitignored)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1 -SkipData -Release
```

> Legacy CheerpJ web port is archived on branch `archive/web-port`.
