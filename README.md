<div align="center">

<img src="docs/media/icon.png" alt="GetFlix2 Icon" width="112" height="112" />

# GA2-ZXD44 · GetFlix2 66334 (Native Android)

**Authentic 2008 GetAmped 2 (GetFlix2 66334) running natively on Android ART + OpenGL ES 3.0 + Tailscale LAN TCP**

[![Android](https://img.shields.io/badge/Android-API%2026%2B%20(8.0%2B)-3DDC84?logo=android&logoColor=white)](android/AndroidManifest.xml)
[![OpenGL ES](https://img.shields.io/badge/OpenGL%20ES-3.0%20Native-5586A4?logo=opengl&logoColor=white)](android/game-src/kotori/gfx/GLAndroid.java)
[![FPS](https://img.shields.io/badge/Performance-60--118%20FPS%20(Snapdragon%208%20Gen%203)-FACC15)](docs/ARCHITECTURE.md)
[![Multiplayer](https://img.shields.io/badge/Multiplayer-Tailscale%20%2F%20LAN%20TCP-4B5563?logo=tailscale&logoColor=white)](docs/MULTIPLAYER_GUIDE.md)
[![Assets](https://img.shields.io/badge/Packs-Cloudflare%20R2%20(1.38%20GiB)-F38020?logo=cloudflare&logoColor=white)](android/assets/r2-manifest.json)
[![Download APK](https://img.shields.io/badge/Download-GitHub%20Releases-22C55E?logo=github&logoColor=white)](https://github.com/ZXD44/GA2-ZXD44/releases/latest)

<br />

<img src="docs/media/myroom-multiplayer.jpg" alt="GetFlix2 Native Android 2-Player Tailscale Multiplayer on iQOO 12" width="100%" />

*Real 2-device Tailscale multiplayer verified between **iQOO 12 (Host)** and **LDPlayer 9 (Join)** inside the same 3D My Room.*

</div>

---

## Thai build

The APK includes Thai UI labels, item and quest text, NPC dialogue and selected button captions. The game still uses the original 66334 packs and layout. Some labels and scripted messages can fall back to their source language. Machine-translated text needs review in context.

Battle voices now decode on a worker thread. See [emulator measurements and limitations](docs/ARCHITECTURE.md#thai-localization-and-battle-audio).

## เปลี่ยนสกินบน Android

เปิดหน้าแก้ไขสกิน แล้วแตะ **โหลดชุด** เพื่อเลือกไฟล์ `.skin2` จากแอป Files เช่น โฟลเดอร์ดาวน์โหลด (สูงสุด 16 MiB) กดย้อนกลับเพื่อยกเลิก ไฟล์ต้นฉบับจะอยู่ที่เดิม ตัวแอปตรวจโครงสร้างไฟล์ `.skin2` และปลดล็อกสิทธิ์ผู้สร้างให้อัตโนมัติ พร้อมบันทึกเข้าคลังสกินและสวมใส่ถาวรเมื่อออกจากหน้าแก้ไขสกิน (ไม่หลุดเมื่อเปลี่ยนอุปกรณ์) ปุ่ม **บันทึก** ใช้ส่งออกไฟล์ `.skin2` ได้ทันที

เครื่องมือเลือกพื้นที่และเทสีอยู่แถวบน ส่วนปรับสีอยู่แถวล่าง ภาพใหม่จะเริ่มที่ระดับซูมที่พอดีกรอบเท่าที่เกมรองรับ

ทดสอบใน LDPlayer 9 ที่ 1600 × 900 แล้ว ทั้งเปิด Files วาดเส้น และเลิกทำ หากชุดเดิมยังดำ ให้สำรองงานก่อนใช้ **รีเซ็ต** เพราะจะคืนลายเริ่มต้นของชิ้นส่วนที่เลือก

## Highlights

- **Original 2008 engine and UI layout** — Runs the original **GetFlix2 66334** bytecode directly on Android ART (`d8` single-DEX) with the classic menus, controls and stages.
- **60–118 FPS Native OpenGL ES 3.0** — Zero-`glBufferSubData` client-side `DirectByteBuffer` vertex streaming in [`GLAndroid.java`](android/game-src/kotori/gfx/GLAndroid.java) + hardware VSync (`eglSwapInterval(1)` + `Surface.setFrameRate(60f)`) and `ACTION_MOVE` touch coalescing in [`AndroidConsole.java`](android/game-src/kotori/app/AndroidConsole.java).
- **Embedded Native TCP Multiplayer** — Built-in [`ChannelServer.java`](android/game-src/ga2/server/ChannelServer.java) listens on `0.0.0.0:7000 / 8000 / 8001` with automatic Tailscale (`100.64.x.x`) detection via [`TailscaleNet.java`](android/app-src/com/zxd44/getflix2/TailscaleNet.java).
- **Mobile-Tuned HUD & Crisp Typography** — [`AndroidHudScaler.java`](android/game-src/ga2/android/AndroidHudScaler.java) scales HUD bars and dialogs while preserving exact `KWTManager` touch hit-testing; [`AndroidFont.java`](android/game-src/kotori/gfx/font/AndroidFont.java) measures and draws Thai consonants with their vowel and tone marks.
- **Illustrated launcher and login with MOBA-style touch controls** — Multi-touch [`TouchControlsView.java`](android/app-src/com/zxd44/getflix2/TouchControlsView.java) overlay provides a floating 8-way joystick, six icon buttons (`C`, `X`, `V`, `Z`, `F`, Space) and a gamepad toggle. Login Exit is on the left. In Arcade battles and tutorials, tap **กลับ** at the top right to request exit.
- **Resumable Cloudflare R2 Asset Packs** — 74 runtime pack files (`1.38 GiB`) hosted on Cloudflare R2 and downloaded on first launch with HTTP Range resume support.

> The legacy CheerpJ web port has been removed from `main` and permanently archived on branch `archive/web-port`.

---

## Screenshots from the earlier English build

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

## Earlier performance (Measured on iQOO 12 · Snapdragon 8 Gen 3)

| Stage (My Room 3D · 193 draws/frame) | FPS | Avg `draw=` Time |
| :--- | :---: | :---: |
| Initial VBO offset-0 streaming | `14.6 FPS` | `~65.0 ms` |
| Ring-streamed VBO (144 KB) | `43.1 FPS` | `20.39 ms` |
| **Client-side DirectBuffer + VSync (Current)** | **`60.0 – 118.2 FPS`** | **`1.04 – 2.19 ms`** |

---

## Architecture Overview

```mermaid
flowchart LR
    A["GetFlix2 66334 JAR<br/>(JDK 25 / major 69)"] --> B["AndroidGetFlixBuild<br/>(major 61 + 79 resources)"]
    B --> C["AndroidRelocate<br/>(java.awt / javax.swing → ga2.compat.*)"]
    C --> D["AndroidPatch (Javassist)<br/>(91 classes · AndroidPaths / JPEG / guards)"]
    D --> E["d8 → Single DEX + aapt2 + apksigner<br/>(GA2-ZXD44-debug.apk · 4.18 MB)"]
    E --> F["Android ART Runtime"]
    F --> G["GLAndroid (GLES 3.0)<br/>EGL14 + DirectBuffer"]
    F --> H["ChannelServer<br/>TCP 7000 / 8000 / 8001"]
    F --> I["R2AssetDownloader<br/>Cloudflare R2 (74 packs · 1.38 GiB)"]
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for deep technical details and [docs/MULTIPLAYER_GUIDE.md](docs/MULTIPLAYER_GUIDE.md) for the full Tailscale & login guide.

---

## Quick Start (Build on Windows)

### Requirements
- **Temurin JDK 17** (`javac`, `java`, `keytool` on `PATH`)
- **Temurin JDK 25** (`JAVA25_HOME` or `.build/gf2/jdk-25*`)
- **Android SDK** (`android-34`, `build-tools/34.0.0`)
- **Python 3** (APK assembly preserving `ZIP_STORED` on `resources.arsc`)

### Build Commands

```powershell
# Full build (verifies SHA256SUMS + rebuilds classes_getflix2_17.jar)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1

# Fast incremental rebuild (reuses classes_getflix2_17.jar)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1 -SkipData
```

Output APK: `.build/android/GA2-ZXD44-debug.apk` (v2 + v3 signed).

### Play with Friends (Tailscale)

1. Install `GA2-ZXD44-debug.apk` on both Android devices and tap **โหลด / ตรวจไฟล์** on first launch.
2. Connect both devices to the same **Tailscale** network.
3. **Host**: Select `เปิดห้อง` → tap **คัดลอก IP** (`100.x.x.x`) → tap **เริ่มเล่น**.
4. **Friend**: Select `เข้าห้องเพื่อน` → paste Host IP → tap **เริ่มเล่น**.
5. **Login**: Enter any unique `รหัสผู้ใช้` (auto-creates & saves character on the Host) and any password (e.g. `1234`).

Full instructions & troubleshooting: **[docs/MULTIPLAYER_GUIDE.md](docs/MULTIPLAYER_GUIDE.md)**

---

## Project Structure

```text
GA2-ZXD44/
├── build-apk.ps1                   # End-to-end Android APK build pipeline
├── README.md                       # Project overview & GitHub showcase
├── AGENTS.md                       # Engineering rules & agent guide
├── docs/
│   ├── ARCHITECTURE.md             # Build pipeline, GLES3, HUD & server internals
│   ├── MULTIPLAYER_GUIDE.md        # Tailscale setup, login & troubleshooting guide
│   └── media/                      # Curated screenshots & app icon for docs
├── android/
│   ├── AndroidManifest.xml         # App config (API 26–34, landscape, GLES 3.0)
│   ├── assets/r2-manifest.json     # 74 runtime pack entries (1.38 GiB) on R2
│   ├── res/                        # Strings, styles & GetFlix2 mipmap icons
│   ├── app-src/com/zxd44/getflix2/ # MainActivity, R2AssetDownloader, TailscaleNet
│   ├── compat-src/ga2/compat/      # Android shims for java.awt / javax.swing / audio
│   └── game-src/                   # GLAndroid, AndroidConsole, AndroidFont,
│                                   # AndroidHudScaler, AndroidPaths, ChannelServer
├── tools/
│   ├── AndroidGetFlixBuild.java    # Major 69 → 61 class converter + resource copier
│   ├── AndroidRelocate.java        # Bytecode desktop-package relocator
│   ├── AndroidPatch.java           # Javassist runtime path & compatibility hooks
│   ├── gen_glandroid.py            # Generates kotori.gfx.GLGraphics → GLAndroid bridge
│   ├── r2_upload.py                # Cloudflare R2 pack uploader
│   └── jdk6/lib/javassist.jar      # Bytecode patching dependency
├── extract/                        # [Read-only, gitignored] Original GetFlix2 66334 files
├── sources/                        # [Read-only, gitignored] Upstream archives + SHA256SUMS
└── .build/                         # [Gitignored] Build outputs & testing screenshots
    └── android/
        ├── GA2-ZXD44-debug.apk     # Latest signed APK
        └── testing/                # Organized verification captures (iqoo12 / emulator / legacy-phases)
```
