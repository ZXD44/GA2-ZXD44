# GA2-ZXD44 · GetFlix2 66334 Native Android APK

Native Android port of **GetAmped 2 (GetFlix2 66334)** running directly on **Android ART + OpenGL ES 3.0** with **Tailscale / LAN TCP** multiplayer and resumable **Cloudflare R2** asset pack downloads.

- Previous CheerpJ/Vercel web port is archived on branch `archive/web-port`.
- Game data packs (74 files, 1.38 GiB) are hosted on Cloudflare R2 and downloaded on first launch.

## Build (Windows PowerShell)

Requirements:
- Temurin JDK 17 (`javac`, `java`, `keytool` on `PATH`)
- Temurin JDK 25 (`JAVA25_HOME` or `.build/gf2/jdk-25*`)
- Android SDK (`android-34`, `build-tools/34.0.0`)
- Python 3 (for APK zip assembly preserving `ZIP_STORED` on `resources.arsc`)

```powershell
# Full build (verifies SHA256SUMS + rebuilds classes_getflix2_17.jar)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1

# Fast rebuild (reuses classes_getflix2_17.jar)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build-apk.ps1 -SkipData
```

Output: `.build/android/GA2-ZXD44-debug.apk` (signed with v2+v3 debug key).

## Roadmap
- **Phase 1 (Done)**: Archive web port, JDK 25 bytecode downgrade + constant-pool relocator (`java.awt`/`javax.*` → `ga2.compat.*`), `r2-manifest.json`, `R2AssetDownloader`, `TailscaleNet` UI, GLES3 preview, signed debug APK.
- **Phase 2 (Next)**: Implement `ga2.compat.*` shims, GLES3 `GLGraphics` renderer backend, native TCP/Tailscale socket transport, wire `ChannelServer`, and boot authentic 2008 Title/Login & My Room on `emulator-5554` / real phone.
