---
name: ga2-deploy-vercel-r2
description: >-
  Sync game assets to Cloudflare R2, deploy the GA2-ZXD44 frontend via GitHub
  and Vercel, deploy the Cloudflare Worker WebSocket relay, and verify live
  HTTP 200/206 Range and Chrome boot. Use whenever shipping changes to production.
---

# GA2-ZXD44 Deploy Runbook (GitHub + Vercel + R2 + Worker)

## Architecture
- **Repo**: `https://github.com/ZXD44/GA2-ZXD44` (private, `main` branch)
- **Production Site**: `https://ga2-zxd44.vercel.app` (Vercel project `ga2-zxd44`, serves `web/` via `vercel.json`)
- **Game Assets (1.43 GB)**: Cloudflare R2 bucket `mor2-updates` under prefix `ga2/`
  - Public base: `https://pub-e4c653dc3f0c409394686d08f6a87a0a.r2.dev/ga2/`
  - Currently proxied same-origin via `vercel.json` rewrite `/game/:path*` → R2 (no CORS blocker)
- **Online Multiplayer Relay**: `worker/` (Cloudflare Worker + Durable Object `RoomLobby`)

## Steps

### 1. Sync `web/game/` to Cloudflare R2 (when Java/patch or game assets changed)
```powershell
python tools/r2_upload.py
```
- Uses S3 SigV4 (zero external dependencies) with multipart uploads (32 MB parts) for files > 40 MB.
- Skips unchanged files by `Content-Length`.
- Prints `[CORS] skipped (HTTP 403)` if the token lacks bucket-admin permission; do not fail on that when using the Vercel rewrite proxy.

### 2. Push Code to GitHub (auto-deploys Vercel)
```powershell
node tools/js_check.mjs
git status --short
git add <changed files>
git commit -m "<conventional message>"
git push origin main
```
Wait for Vercel production deployment (`ga2-zxd44`) to reach `READY` (via Vercel MCP `list_deployments` or Vercel dashboard).

### 3. Deploy Online Multiplayer Relay (when enabling cross-internet rooms)
```powershell
cd worker
npx wrangler deploy
```
Copy the resulting WebSocket URL (`wss://ga2-rooms.<account>.workers.dev/channel`) into `CHANNEL_URL` inside `web/config.js`, commit, and push.

### 4. Verify Live Production
1. Check `HTTP 200` on `https://ga2-zxd44.vercel.app/game/build-manifest.json`.
2. Check `HTTP 206` (`Content-Range: bytes 0-63/...`) on `https://ga2-zxd44.vercel.app/game/bin/1.ga2` with `Range: bytes=0-63`.
3. Boot real Chrome against production:
   ```powershell
   node tools/cdp_probe.mjs https://ga2-zxd44.vercel.app/ 210 ".build/gf2/vercel-live" --enter --check
   ```
4. Inspect `.build/gf2/vercel-live/title.png` and `shot.png`.

### Optional: Switch to Direct R2 (save Vercel Hobby 100 GB/mo bandwidth)
Paste this CORS Policy into **Cloudflare Dashboard → R2 → `mor2-updates` → Settings → CORS Policy**:
```json
[
  {
    "AllowedOrigins": ["*"],
    "AllowedMethods": ["GET", "HEAD"],
    "AllowedHeaders": ["Range", "If-Range", "Origin", "Content-Type"],
    "ExposeHeaders": ["Content-Range", "Content-Length", "Accept-Ranges", "ETag"],
    "MaxAgeSeconds": 86400
  }
]
```
Then confirm `Access-Control-Allow-Origin: *` before changing `GAME_BASE_URL` in `web/config.js` to the direct R2 URL.
