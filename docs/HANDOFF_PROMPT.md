# ส่งต่องาน GA2-ZXD44

เริ่มจาก [README](../README.md) และ [สถานะ](PLAN.md) รหัสต้นทางที่ใช้จริงอยู่ใน `patch/src`, `tools`, `web`, `server` และ `build.ps1` ใช้ PowerShell 5.1 ที่รากโปรเจกต์ เก็บ `extract` และสำเนาสำรองเป็นข้อมูลอ่านอย่างเดียว ห้ามรีเซ็ต IndexedDB หรือใช้โปรไฟล์ Chrome ของผู้เล่นในการทดสอบ

## ตรวจหลังแก้

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
node tools/js_check.mjs
node tools/room_check.mjs
node tools/profile_check.mjs
node server/server.mjs
```

เปิดอีกหน้าต่างเมื่อเซิร์ฟเวอร์พร้อม พอร์ตต้องตรงกัน ใช้โฟลเดอร์ทดสอบใหม่แต่ละครั้ง เพราะ flow_check สร้างโปรไฟล์ Chrome ใหม่ในโฟลเดอร์ผลลัพธ์ ถ้าต้องการใช้โปรไฟล์ทดสอบเดิม ให้เพิ่ม `--reuse-profiles`

```powershell
$run = Get-Date -Format 'yyyyMMdd-HHmmss'
node tools/cdp_probe.mjs http://127.0.0.1:8777/ 230 ".build/mobile-$run" --enter --mobile --check
node tools/flow_check.mjs http://127.0.0.1:8777/ ".build/pair-$run" --move --market --panels
```

ตรวจ exit code และรูปจริงร่วมกัน

- `flow_check` เปิดสองโปรไฟล์ สร้างตัวละคร เข้าด้วยรหัสห้อง ตรวจ mode 14 แล้ว mode 4 กด Start Game ทั้งสองฝั่ง รอผู้เล่นมี HP และไม่ถูกซ่อนทั้งคู่ จากนั้นเดิน โจมตี และเข้า mode 11
- ดู `street-fight.png`, `guest-move.png`, `host-11.png`, `quest.png`, `shop.png` และ `gacha.png` การจับภาพอย่างเดียวไม่ยืนยันว่าหน้าต่างเปิดถูกต้อง ตรวจชื่อผู้เล่น ฉาก และเนื้อหาแต่ละหน้าด้วย
- `[audio] playing` ใน host.log และ guest.log ตรวจการเริ่มเล่นเพลงผ่านเบราว์เซอร์ Chrome รันปิดเสียง ตรวจเสียงจริงกับเครื่องผู้เล่นต่างหาก
- `cdp_probe` จำลอง 844×390 ใช้ touchStart/touchEnd กับปุ่มเริ่มและปุ่มขวา ตรวจ `title.png`, `shot.png` และ events.log
- เมื่อเปลี่ยนรุ่น JVM ทดสอบใหม่ด้วย `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\cheerpj_check.ps1` ต้องมีอินเทอร์เน็ตให้ CheerpJ
- ถ้าแก้การอ่านแพ็ก ตรวจว่า GET ไป `/game/bin/*.ga2` ตอบ 206 มี `lang/tw.txt` และ settings รุ่นตรงกัน หยุดบิลด์ถ้า SHA-256 ต่าง ตรวจที่มาทั้งชุดก่อนเปลี่ยนรุ่น

## งานค้างตามลำดับ

1. ทำเส้นทางรับและส่งเควสต์จาก NPC กับการบันทึกรางวัล ใช้ `ga2/data/net/GA2CommandRegistry.java` และจุดเรียกในไคลเอนต์กำหนดชนิดคำตอบ ไม่รับยอดเงินหรือไอเทมที่ไคลเอนต์ส่งมาเป็นผลลัพธ์
2. เติม item pack, คูปอง, สินค้ามีกำหนดเวลาและตรวจการสุ่มหลายครั้งกับตั๋ว ใช้ข้อมูลจาก fs.ga2 และทดสอบว่าคำสั่งที่ล้มเหลวไม่ตัดเงิน ตรวจการเก็บเซฟหลังปิดแล้วเปิด Chrome โปรไฟล์ทดสอบเดิม
3. ตรวจการเดินทางจากเมนูเกมเดิม การกลับห้อง การชวนซ้ำ และการทำงานของ DungeonEndlessRule ครบวงจร แยกงานทดสอบบนโทรศัพท์จริงกับสองเครื่องใน LAN
4. บัญชีแยกตามเบราว์เซอร์และที่อยู่เว็บ ไม่เปิดห้องบนอินเทอร์เน็ตสาธารณะ

ทดสอบสองบัญชีใน Chrome โปรไฟล์แยกด้วย `node tools/flow_check.mjs http://127.0.0.1:8777/ .build/gf2/check-accounts --account --move --market --gpu` และตรวจปุ่มสัมผัสด้วย `node tools/cdp_probe.mjs http://127.0.0.1:8777/ 230 .build/gf2/check-touch --check --mobile --enter --account`
