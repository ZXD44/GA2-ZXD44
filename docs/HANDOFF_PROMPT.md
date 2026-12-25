# ส่งต่องาน GA2-ZXD44

เริ่มจาก [AGENTS.md](../AGENTS.md), [README](../README.md) และ [สถานะ](PLAN.md) โดยรายละเอียดขั้นตอนการทำงานแยกไว้ใน `.agent/`:
- **กฎ (Rules)**: `.agent/rules/project-rules.md`, `ui-hud-design.md`, `security-and-deploy.md`
- **สกิล (Skills)**:
  - `.agent/skills/ga2-build-and-test/SKILL.md` — บิลด์ เทสต์ และล้าง `.build/`
  - `.agent/skills/ga2-deploy-vercel-r2/SKILL.md` — R2 + Vercel + Worker + ตรวจเว็บจริง
  - `.agent/skills/ga2-add-mode-or-feature/SKILL.md` — เพิ่มโหมดเกม คำสั่ง `ChannelServer` และ bridge

## สถานะ Deployment ล่าสุด
- **GitHub (Private)**: `https://github.com/ZXD44/GA2-ZXD44` (branch `main`)
- **Vercel Production**: `https://ga2-zxd44.vercel.app` (project `ga2-zxd44`, `vercel.json` proxy `/game/:path*` → R2)
- **Cloudflare R2**: `mor2-updates/ga2/` (`83` ไฟล์, `1,426.8 MB`, อัปเดต `patch.jar` ล่าสุดแล้ว)

## คำสั่งตรวจด่วน

```powershell
# บิลด์เร็วและตรวจพื้นฐาน
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -SkipData
node tools/js_check.mjs
node tools/room_check.mjs
node tools/profile_check.mjs

# อัปเดตแพ็กเกมขึ้น R2 (หลังแก้ Java/patch)
python tools/r2_upload.py

# ตรวจเว็บโปรดักชันจริง
node tools/cdp_probe.mjs https://ga2-zxd44.vercel.app/ 210 ".build/gf2/vercel-live" --enter --check
```

## งานค้างตามลำดับ

1. **เปิดห้องเล่นออนไลน์ข้ามเน็ตบน Vercel**: รัน `cd worker; npx wrangler deploy` นำ URL `wss://ga2-rooms.<account>.workers.dev/channel` ไปใส่ใน `CHANNEL_URL` ของ `web/config.js` แล้ว commit/push และทดสอบเปิดห้อง 2 เครื่องบน `https://ga2-zxd44.vercel.app`
2. **Discord Login + เซฟบนคลาวด์ (Supabase)**: ขอ `SUPABASE_URL` (`https://<project-ref>.supabase.co`) มาใส่ใน `web/config.js` (มี `SUPABASE_KEY` publishable แล้ว) สร้างตาราง/Storage เก็บเซฟและ `.skin2` และเชื่อมปุ่ม Discord ใน Side Drawer
3. **ประหยัด Bandwidth Vercel (เมื่อผู้เล่นเพิ่ม)**: วาง CORS Policy ใน Cloudflare Dashboard → R2 → `mor2-updates` → Settings → CORS Policy แล้วเปลี่ยน `GAME_BASE_URL` ใน `web/config.js` กลับไปโหลดตรงจาก R2
4. **ทดสอบโหมดใหม่ใน Chrome 2 โปรไฟล์**: เปิดทดสอบ `Team Battle` (`8001`), `Team Street Fight` (`8002`), `Dogfight` (`8008`), `Team Dogfight` (`8009`) และปรับพิกัดคลิกอัตโนมัติใน `flow_check.mjs` (`--ready`, `--move`) ให้ตรงจอ `1280×720`
5. **เพิ่มโหมดสนุกๆ ต่อ**: มินิเกมแข่งเตะบอลทำประตู 3D ใน GAT Stadium, ระบบเควสต์ NPC/รับรางวัล, Endless Dungeon, item pack/คูปอง และแชตกระซิบ/กิลด์
6. **ทดสอบอุปกรณ์จริง**: ทดสอบข้ามเครื่องจริงใน LAN, มือถือจริง และฟังเสียงลำโพงจริงหลังกดปิด/เปิดเสียง
