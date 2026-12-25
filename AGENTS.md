# GA2-ZXD44 · Workspace Agent Guide

โปรเจกต์พอร์ต **GetAmped 2 (GetFlix2 66334)** ขึ้นเว็บเบราว์เซอร์ด้วย **CheerpJ 4.3, Java 17 และ WebGL2** โดยโฮสต์หน้าเว็บผ่าน **Vercel** (`https://ga2-zxd44.vercel.app`) และเก็บแพ็กเกม **1.43 GB** บน **Cloudflare R2**

## กฎหลัก (Always-On Rules)

1. **ใช้ GetFlix2 รุ่น 66334 เท่านั้น** — ห้ามนำระบบห้องหรือโค้ดไคลเอนต์ 1.1 เดิมกลับมาใช้
2. **ห้ามแก้ต้นทางอ่านอย่างเดียว** — เก็บ `extract/` และ `sources/` ไว้เป็น read-only และอย่าแก้ `SHA256SUMS`
3. **ห้าม commit ไฟล์ใหญ่หรือความลับ** — `.build/`, `web/game/`, `extract/`, `sources/`, `.env*`, คีย์ R2 และ service-role key ห้ามขึ้น GitHub
4. **เสนอดีไซน์ก่อนแก้ UI ใหม่** — เมื่อจะออกแบบหน้าหรือ HUD ใหม่ ให้เสนอตัวเลือกและรอผู้ใช้ยืนยันก่อนลงมือแก้โค้ด
5. **ตรวจสอบทุกครั้งหลังแก้โค้ด**:
   - แก้ Java/แพตช์ (`patch/src/`, `tools/*.java`) → รัน `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -SkipData`
   - แก้ JS/Web/Server/Worker (`web/`, `server/`, `worker/`) → รัน `node tools/js_check.mjs`, `node tools/room_check.mjs`, `node tools/profile_check.mjs`
   - ห้ามใช้โปรไฟล์ Chrome ส่วนตัวของผู้เล่นในการทดสอบ

## แผนที่กฏและสกิล (`.agent/`)

### Rules (`.agent/rules/`)
- [project-rules.md](.agent/rules/project-rules.md) — โครงสร้างโปรเจกต์, source of truth, และกฎการทดสอบ/ดูแล `.build/`
- [ui-hud-design.md](.agent/rules/ui-hud-design.md) — ระบบออกแบบ Arcade Tactical, ความละเอียด `1280×720`, สองภาษา TH/EN และ DOM ID contracts
- [security-and-deploy.md](.agent/rules/security-and-deploy.md) — กฎตรวจสอบฝั่งเซิร์ฟเวอร์ (`write_mydata`, `.skin2`), การแยกคีย์ลับ, R2 และ Vercel

### Skills (`.agent/skills/`)
- [ga2-build-and-test](.agent/skills/ga2-build-and-test/SKILL.md) — ขั้นตอนบิลด์ ทดสอบ JVM/JS/Chrome 2 โปรไฟล์ และล้าง `.build/` อย่างปลอดภัย
- [ga2-deploy-vercel-r2](.agent/skills/ga2-deploy-vercel-r2/SKILL.md) — ขั้นตอนอัปโหลด R2, deploy Vercel, Worker WebSocket และตรวจเว็บจริง
- [ga2-add-mode-or-feature](.agent/skills/ga2-add-mode-or-feature/SKILL.md) — ขั้นตอนเพิ่มโหมดเกม คำสั่ง `ChannelServer` และ bridge Java↔JS อย่างปลอดภัย
