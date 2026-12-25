# Technical Architecture · GA2-ZXD44 (Native Android)

This document explains how **GetAmped 2 (GetFlix2 66334)** is compiled, patched, rendered, and networked natively on **Android ART (API 26–34)**.

---

## 1. Build Pipeline (`build-apk.ps1`)

The PowerShell script [`build-apk.ps1`](../build-apk.ps1) orchestrates 9 stages:

| Stage | Tool / Script | Purpose |
| :---: | :--- | :--- |
| 1 | `tools/AndroidGetFlixBuild.java` | Converts `classes_getflix2.jar` from Java 25 (major `69`) → Java 17 (major `61`), strips `MethodParameters`, and extracts 79 resources from `classes.ga2`. |
| 2 | `tools/AndroidRelocate.java` | Rewrites desktop package references (`java.awt.*`, `javax.swing.*`, `javax.imageio.*`, `javax.sound.*`, `java.lang.management.*`) → `ga2.compat.*`. |
| 3 | `tools/gen_glandroid.py` | Generates `kotori.gfx.GLGraphics` bridging every Kotori KGL call into `kotori.gfx.GLAndroid`. |
| 4 | `javac` (JDK 17) | Compiles `android/compat-src/` shims and `android/game-src/` Android engine overrides (filters overridden classes out of the base JAR). |
| 4b | `tools/AndroidPatch.java` | Javassist bytecode hooks across 91 classes: redirects relative file I/O to `AndroidPaths`, loads APK resources, patches `KxrFile` / `JpegGLImage` / `AmpedStageData` / `MyRoomStagePanel$Intro`. |
| 5 | `aapt2 compile` & `link` | Compiles `android/res/` (strings, styles, 5-density `mipmap-*/ic_launcher.png`), `android/assets/r2-manifest.json`, and `AndroidManifest.xml`. |
| 6 | `javac` (Android App) | Compiles `android/app-src/com/zxd44/getflix2/` (`MainActivity`, `R2AssetDownloader`, `TailscaleNet`). |
| 7 | `d8` | Compiles all bytecode + dependencies into a single optimized DEX file. |
| 8 | Python 3 APK Assembler | Packs `classes.dex` + 79 game resources + virtual directory entries while preserving `ZIP_STORED` alignment on `resources.arsc`. |
| 9 | `zipalign` + `apksigner` | Aligns and signs `.build/android/GA2-ZXD44-debug.apk` with APK Signature Scheme v2 + v3. |

---

## 2. Graphics & Performance (`GLAndroid` + `AndroidConsole`)

### OpenGL ES 3.0 Renderer ([`GLAndroid.java`](../android/game-src/kotori/gfx/GLAndroid.java))
- Renders the authentic `1280×720` (`fwxga`) frame into a texture-backed offscreen FBO (`frameFbo` + `frameTex` + `depthRb`) and presents it via a letterboxed fullscreen quad onto the native `SurfaceView`.
- **Zero-`glBufferSubData` Vertex Streaming**: Uses unbound `GL_ARRAY_BUFFER = 0` with client-side direct `FloatBuffer` / `IntBuffer` (`glVertexAttribPointer(..., fb)` and `glDrawElements(..., ib)`), eliminating Qualcomm Adreno JNI/driver pipeline stalls (`draw=` dropped from `20.39 ms` → `1.04 ms`, boosting My Room 3D from `14.6 FPS` → `60.0–118.2 FPS` on Snapdragon 8 Gen 3).

### Window, VSync & Input ([`AndroidConsole.java`](../android/game-src/kotori/app/AndroidConsole.java))
- Drives `EGL14` (OpenGL ES 3.0) directly on the `GA2-Main` game thread.
- Uses hardware VSync (`EGL14.eglSwapInterval(eglDisplay, 1)`) + `Surface.setFrameRate(60f, FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)` on API 30+ (divides 120 Hz LTPO displays cleanly 2:1 without coarse `Thread.sleep()` double-waits).
- Maps touch coordinates through the letterboxed viewport (`GLAndroid.viewX/Y/W/H`) and coalesces consecutive `ACTION_MOVE` samples to prevent input queue latency on 120–240 Hz touchscreens.
- Auto-shows/hides the Android soft keyboard on KWT `TextField` focus (`enableInputMethods`).

---

## 3. Mobile Typography & HUD Scaling

- **[`AndroidFont.java`](../android/game-src/kotori/gfx/font/AndroidFont.java)**: Rasterizes glyphs via Android `Typeface` + `Paint` + `Canvas` into `SystemFont` atlases. Uses exact `paint.measureText(s)` for horizontal advance (`out[4] = adv`), `setSubpixelText(true)`, and `setTextScaleX(0.90f)` to match 2008 Windows UI font widths without border overflow.
- **[`AndroidHudScaler.java`](../android/game-src/ga2/android/AndroidHudScaler.java)**: Scales HUD controls (`topmenu/mailmenu`, `chatboard` controls, centered dialogs) via `Component.p.sx/sy/x/y`. Because `KWTManager` transforms pointer events through `getInvGlobalMatrix()`, touch hit-testing stays 100% aligned automatically.

---

## 4. Embedded Multiplayer Server ([`ChannelServer.java`](../android/game-src/ga2/server/ChannelServer.java))

- Starts automatically inside `AndroidClient.startUp()` when **Host** mode is selected.
- Listens natively on `0.0.0.0:7000` (Entrance/Login), `0.0.0.0:8000` (Channel), and `0.0.0.0:8001` (Stage).
- Advertises the Host's detected Tailscale IP (`100.64.x.x`) or LAN IP so joining clients connect seamlessly across all 3 ports.
- Auto-creates and persists player profiles on the Host device with all 12 World Map destinations unlocked (`user.setTestFlags(user.talkflags)`).
