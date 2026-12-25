---
name: ga2-build-and-test
description: >-
  Build the GetFlix2 Java 17 web patch and run JVM, JS, LAN relay, profile, and
  two-browser Chrome verification tests for GA2-ZXD44. Use whenever modifying
  patch/src, tools, web, server, worker, or build.ps1, or when cleaning .build/.
---

# GA2-ZXD44 Build & Test Runbook

## 1. Build
- **Fast rebuild (Java/patch only, keeps existing `web/game/` assets)**:
  ```powershell
  powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -SkipData
  ```
- **Full rebuild (verifies `sources/GetFlix2-66334/SHA256SUMS` and recopies assets)**:
  ```powershell
  powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
  ```
- Both runs compile `tools/ChannelCheck.java` and execute JVM 17 verification (`-Xverify:all`), covering wardrobe unlock, `write_mydata`, `.skin2` + `get_skin`, extra modes (`1, 2, 8, 9`), shop/gacha/quest checks, and 2-client My Room / Tournament state.

## 2. Fast Unit & Syntax Checks
```powershell
node tools/js_check.mjs
node tools/room_check.mjs
node tools/profile_check.mjs
```
All three must exit `0`.

## 3. Two-Browser Chrome E2E Tests
Start local server first in a separate window/process:
```powershell
node server/server.mjs
```
Then run the relevant scenario using a fresh output directory:
```powershell
$run = Get-Date -Format 'yyyyMMdd-HHmmss'
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/chat-$run" --chat --gpu
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/play-$run" --tournament --ready --move --gpu
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/skin-$run" --skin path\to\file.skin2 --gpu
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/gf2/acc-$run" --account --gpu
node tools/cdp_probe.mjs http://127.0.0.1:8777/ 230 ".build/gf2/mobile-$run" --enter --mobile --check
```
- **Never** combine `--account` with `--reuse-profiles` if the profile already registered `HostAlpha` (it will reject duplicate registration).
- Visually inspect captured PNGs (`title.png`, `host-14.png`, `guest-14.png`, `host-chat.png`, `shot.png`, etc.) after UI changes.

## 4. Safe `.build/` Cleanup
To reclaim disk space without breaking `build.ps1`:
```powershell
Get-ChildItem .build -Force | Where-Object { $_.Name -ne 'gf2' } | Remove-Item -Recurse -Force
$keep = @('classes_getflix2_17.jar', 'patch', 'generated', 'jvm')
Get-ChildItem .build\gf2 -Force | Where-Object { $_.Name -notlike 'jdk-25*' -and $_.Name -notin $keep } | Remove-Item -Recurse -Force
```
