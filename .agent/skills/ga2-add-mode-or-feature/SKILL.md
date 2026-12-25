---
name: ga2-add-mode-or-feature
description: >-
  Safely add new GetFlix2 gameplay modes, server commands, Java-to-JS native
  bridges, or Javassist hooks in GA2-ZXD44 without breaking desktop classes or
  security boundaries. Use when implementing new modes, commands, or UI hooks.
---

# GA2-ZXD44 Feature & Mode Extension Runbook

## 1. Inspect Original GetFlix2 Contract First
- Never guess command IDs, argument types, or return types. Search read-only decompiled sources under `extract/GetFlix2/decompiled_getflix2/`:
  - Command IDs: `ga2/data/net/GA2CommandRegistry.java`
  - Room / game mode constants: `ga2/data/net/GameRoomInfo.java`
  - Server stage setups: `ga2/stage/StageServer.java` (`setup*` methods)
  - Rules: `ga2/stage/*Rule.java`

## 2. Wire Server-Side Handler (`patch/src/ga2/server/ChannelServer.java`)
- Add the numeric command ID in `Session.handleCommand(...)`.
- Allocate isolated stage server IDs when adding concurrent modes (pattern: `ARENA + gameId`, e.g., `8000` Tournament, `8001` Team Battle, `8002` Team Street Fight, `8008` Dogfight, `8009` Team Dogfight).
- Validate inputs strictly, check membership/ownership, and persist owner-only changes with rollback via `persist(player)`.

## 3. Wire Client Bridge (`patch/src/ga2/client/WebClient.java` + `web/runtime.js`)
- Map destination codes in `WebClient.play()` (`< 100` for stage switches, `>= 100` for panels/actions like Equip `100`, Shop `101`, Quests `103`, Skin import `105`, Chat `106`, Emote `107`, Gacha `200+id`).
- Declare matching `Java_ga2_client_WebClient_<name>` handlers in `web/runtime.js`.
- Add menu entries in `web/index.html` and bilingual labels in `updateLanguage()` (`web/launcher.js`).

## 4. Bytecode Patch Only When Necessary (`tools/GetFlixNetwork.java`)
- Prefer editing `patch/src/` overrides over Javassist.
- Use `tools/GetFlixNetwork.java` only when modifying closed original classes (e.g., hiding legacy KWT panels in `MyRoomStagePanel` / `TopPanel` or hooking `TopPanel$ChatHandler.receiveChat`).
- Note bundled Javassist predates NestMembers: emit modified classes cleanly without rewriting unrelated constant-pool entries.

## 5. Add Regression Check & Sync R2
- Add a focused assertion in `tools/ChannelCheck.java` for every new server command or mode.
- Follow [ga2-build-and-test](../ga2-build-and-test/SKILL.md) to verify, then sync `ga2/patch.jar` via `python tools/r2_upload.py` if deploying to Vercel.
