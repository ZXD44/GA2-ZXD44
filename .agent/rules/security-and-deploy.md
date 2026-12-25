---
description: Server validation boundaries, skin2 import limits, secret hygiene, and R2/Vercel/Worker deployment rules.
---

# Security & Deployment Rules

## Server Trust Boundaries (`ChannelServer.java` / `ShopTransactions.java`)
- **ห้ามเชื่อข้อมูลการเงินหรือไอเทมจากไคลเอนต์**: ราคา ของรางวัล สกุลเงิน และสต็อกต้องคำนวณจาก `GameSetting`/`FluidSetting` ฝั่งเซิร์ฟเวอร์เท่านั้น
- **`write_mydata` (cmd `21`)**: ต้องคัดลอกเฉพาะฟิลด์แต่งตัวที่อนุญาต ผ่าน `UserInfo.checkValidUpdate(old, player)` เสมอ และห้ามให้ไคลเอนต์ปลอม `name`, `useridhash`, `entryid` หรือ `adminflag`
- **Custom Skin `.skin2` + `get_skin` (cmd `13`)**: จำกัดขนาด ≤ 512 KB, ถอด/ตรวจผ่าน `PlayerSkinCipherData`, ปฏิเสธ `isPrivately()`, บันทึกไฟล์ถาวรเฉพาะเจ้าห้อง (`skins/<id>.bin`)
- **Rollback**: เมื่อเขียนไฟล์เซฟเจ้าห้อง (`player-*.dat`) พลาด ต้องคืนสถานะในหน่วยความจำกลับค่าเดิมและโยน `AmpedException.ERR_IO`

## Secret & Git Hygiene
- **ห้าม commit**: `credentials.json`, `.env*`, Cloudflare S3 secret keys, API tokens, Supabase service-role key, `*.dat`, `*.bak`, `web/game/`
- อนุญาตเฉพาะ **Supabase publishable key** ใน `web/config.js` เท่านั้น (ห้ามใส่ secret/service_role key ลงโค้ดฝั่งเว็บ)
- ก่อน `git commit` ตรวจ `git status --short` และยืนยันว่าไม่มีไฟล์เกิน 25 MB หรือไฟล์ลับติดมา

## Deployment Sync
- หลังแก้โค้ด Java และรัน `build.ps1 -SkipData` ต้องรัน `python tools/r2_upload.py` เพื่ออัปเดต `ga2/patch.jar` บน Cloudflare R2 ด้วยทุกครั้ง เพื่อให้เว็บ Vercel ได้โค้ดแพตช์ล่าสุด
- บน Vercel ใช้ same-origin rewrite `/game/:path*` → R2 ใน `vercel.json` (ไม่ต้องรอ CORS บน R2) — หากย้ายไปโหลดตรงจาก R2 เพื่อลด bandwidth บน Vercel ต้องตั้ง CORS Policy รองรับ `GET`, `HEAD` และ `Range` ก่อนเสมอ
