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
| 4b | `tools/AndroidPatch.java` | Javassist applies Thai UI and voice preparation hooks, redirects relative file I/O to `AndroidPaths`, loads APK resources, patches `KxrFile` / `JpegGLImage` / `AmpedStageData` / `MyRoomStagePanel$Intro`. |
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
- Tracks hardware keys (`ConcurrentHashMap.newKeySet()`) separately from ref-counted virtual keys (`vKeyCounts`) so multi-touch controls never race with the `GA2-Main` thread or drop overlapping presses.
- Opens the Android soft keyboard only when a short tap lands on a `kotori.kwt.TextInput` (`ACTION_UP` hit test), ignores programmatic `enableInputMethods(true)` auto-focus calls, and keeps `GameSurfaceView.onCheckIsTextEditor()` false until active.
- Uses `android:windowSoftInputMode="stateAlwaysHidden|adjustNothing"` in [`AndroidManifest.xml`](../android/AndroidManifest.xml) so the keyboard floats without shrinking the `SurfaceView`.

The launcher and login share `assets/skyline.png`. AndroidPatch calls TitleArt.install after TitleScene construction. The new ImageFigure draws after the sky layer and before the login controls. The floating joystick starts hidden. The login exit control moves with its KWT hit area to the top left.

### Virtual Touch Controls ([`TouchControlsView.java`](../android/app-src/com/zxd44/getflix2/TouchControlsView.java))
- Multi-touch overlay mounted above `GameSurfaceView` inside [`MainActivity.java`](../android/app-src/com/zxd44/getflix2/MainActivity.java) with a persisted `เปิดจอย` / `ซ่อนจอย` toggle (`SharedPreferences`, top-right below the stage bar).
- Rejects `ACTION_DOWN` outside the joystick and button hit-circles so taps pass directly through to the authentic 2008 KWT UI underneath.
- Maps directly to `InitialKeyConfig` defaults: 8-way joystick (`37–40`), `V` Jump (`86`), `C` Light (`67`), `X` Heavy (`88`), `Z` Aim/Guard (`90`), `SPC` Weapon/Item (`32`), and `F` (70, hot4). Hardware shortcuts remain unchanged.
- AndroidClient reports local Arcade/Event battle visibility to MainActivity. The upper-right return button releases held virtual keys and sends Escape (27) through AndroidConsole. The engine handles stage exit. AndroidPatch hides the centered tutorial exit control and uses the game’s Yes/No confirmation for local Arcade instead of the desktop force-exit popup. Network matches retain their own rules.
- Hides and releases all held virtual keys when the soft keyboard opens, the toggle turns off, or the activity pauses/destroys.

---

## 3. Mobile Typography & HUD Scaling

- **[`AndroidFont.java`](../android/game-src/kotori/gfx/font/AndroidFont.java)**: Rasterizes glyphs via Android `Typeface` + `Paint` + `Canvas` into `SystemFont` atlases. For Thai, Android sans-serif shapes consonants with their marks. The atlas uses the same clusters for measurement and rendering. Thai wrapping uses the Android line break iterator.
- **[`AndroidHudScaler.java`](../android/game-src/ga2/android/AndroidHudScaler.java)**: Scales the full `topmenu` / `menu` bars (`1.26x`), `chatboard` bar (`1.25x`), and centered dialogs via `Component.p.sx/sy/x/y` while compensating child button aspect ratios so icons stay centered inside their frames and clear the yellow diagonal dividers; `KWTManager.getInvGlobalMatrix()` keeps touch hit-testing exact.

---

## 4. Embedded Multiplayer Server ([`ChannelServer.java`](../android/game-src/ga2/server/ChannelServer.java))

- Starts automatically inside `AndroidClient.startUp()` when **Host** mode is selected.
- Listens natively on `0.0.0.0:7000` (Entrance/Login), `0.0.0.0:8000` (Channel), and `0.0.0.0:8001` (Stage).
- Advertises the Host's detected Tailscale IP (`100.64.x.x`) or LAN IP so joining clients connect seamlessly across all 3 ports.
- Auto-creates and persists player profiles on the Host device with all 12 World Map destinations unlocked (`user.setTestFlags(user.talkflags)`).

## Thai localization and battle audio

The APK loads UTF-8 tab-separated files from `android/assets/` on startup. `th-ui.tsv` overlays known dictionary keys after `lang/tw.txt`. `th-content.tsv` maps exact source strings in selected UI data reads, dialogue, choices, and practice move names. Unmatched strings fall back to the originals. `ThaiButtons` draws Thai captions on selected game textures at upload. Input coordinates, pack files and network IDs stay unchanged.

The draft includes 2,155 UI entries and 33,427 content entries from offline translation and manual editing. These counts describe the files, not the fraction of game screens translated. Dynamic text, artwork, event coverage and translation accuracy still need in-game review. Check placeholders, line breaks, content markup and packaged bytes with `python tools/verify_thai.py .build/android/GA2-ZXD44-debug.apk`.

### LDPlayer 9 practice check

Android 9, 1600 × 900, 120 Hz, local host. A sample of the game thread during the first heavy attack showed `PlayerViewModel.processPlayerAttackEvent → KGLScriptModel.playBattleVoice → VoiceSet.getVoiceSound → VorbisSong → MediaCodec`. The blocking decode lasted about 1.9 seconds. Player setup now starts decoding on GA2-VoiceDecode. If data is still loading, the current voice cue can be skipped. The GA2-SFX worker handles AudioTrack writes and release, dropping the oldest queued effect if all eight pending slots are full.

During development, eight pairs of alternating X/C inputs in Practice gave a 95th percentile presentation interval of 25.0 ms before and 16.7 ms after the change. These are samples from SurfaceFlinger presentation timestamps with duplicate timestamps removed. The AndroidConsole log also reports the longest frame in each two-second window. This local test does not measure multiplayer latency or guarantee frame rates on a phone.

## Android skin editor

The 66334 TopMenu.openSkin hook sends both the load button and Ctrl+O to ACTION_OPEN_DOCUMENT. MainActivity forwards the content URI to SkinPicker. A worker copies at most 16 MiB into private cache and checks the Externalizer envelope and decoded PlayerSkinData using the strict reader. AndroidConsole dispatches the result on the game thread, keeps the original creator check and deletes the temporary copy. Save and autosave stay in the game.

ImageCanvas fits new images after layout and clamps pan offsets after zoom and drag. SkinEditorBand arranges paint and polygon controls in two rows. A JVM check with a generated skin passed serialization, truncated input rejection and toolbar bounds at 512 × 76. LDPlayer 9 (1600 × 900) verified the Files picker, centered body texture, line drawing on the canvas and model, and undo. GLAndroid reports the uploaded texture width and height for GL_TEXTURE_WIDTH and GL_TEXTURE_HEIGHT. Graphics2D synchronizes bitmap writes with direct raster access. An existing black body texture needed a manual reset to the original artwork.
