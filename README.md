# GA2-ZXD44 · GetFlix2 66334 Native Android APK

Native Android port of **GetAmped 2 (GetFlix2 66334)** running directly on **Android ART + OpenGL ES 3.0** with **Tailscale / LAN TCP** multiplayer (ports `7000`/`8000`/`8001`) and resumable **Cloudflare R2** asset pack downloads.

- Previous web port is deleted from `main` (preserved on `archive/web-port`).
- Game data packs (74 files, 1.38 GiB) are hosted on Cloudflare R2 and downloaded on first launch.

## Build (Windows PowerShell)

Requirements:
- Temurin JDK 17 (`javac`, `java`, `keytool` on `PATH`)
- Temurin JDK 25 (`JAVA25_HOME` or `.build/gf2/jdk-25*`)
- Android SDK (`android-34`, `build-tools/34.0.0`)
- Python 3 (APK assembly preserving `ZIP_STORED` on `resources.arsc`)

```powershell
# Full build (verifies SHA256SUMS + rebuilds classes_getflix2_17.jar)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1

# Fast rebuild (reuses classes_getflix2_17.jar)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1 -SkipData
```

Output: `.build/android/GA2-ZXD44-debug.apk` (signed with v2+v3 debug key).
