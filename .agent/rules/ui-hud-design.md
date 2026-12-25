---
description: Arcade Tactical UI/HUD design standards, native 1280x720 scaling, bilingual TH/EN text, and DOM ID contracts.
---

# UI & HUD Design Rules

## Visual System (Arcade Tactical)
- **Palette**: พื้นเข้ม `#0b0d14`–`#151822`, ขอบ `#262c3d`–`#30384e`, ทอง GA2 `--gold: #ffcc14`, แดง `--red: #ed2119`, สถานะออนไลน์ `#22d37a`
- **Style**: Dark Glass (`backdrop-filter: blur`), ขอบคมมน `6px–14px`, ไม่ปล่อยข้อความล้นกล่อง และไม่บังกลางสนามต่อสู้
- **Resolution**: ใช้ความละเอียดภายในต้นฉบับ **`1280×720`** (ห้ามแพตช์บีบกลับเป็น `1088×612` ใน `GetFlixNetwork.java`) และขยายแคนวาสเต็มขอบในแนวนอน (`fit()` ใน `web/runtime.js`) คงสัดส่วนเดิมเฉพาะจอแนวตั้ง

## Legacy KWT Chrome
- ซ่อนแถบส้ม KWT เดิมใน My Room (`menucnt`, `intro`, `topmenu`, `mailmenu`) ผ่าน `MyRoomStagePanel` ใน `GetFlixNetwork.java`
- ซ่อนแถบขาวแชตเดิม (`chatboard`, `helpmenu`, `chatpop`) ผ่าน `TopPanel.updateFrame()` ใน `GetFlixNetwork.java`
- ใช้ Web HUD แทน: แถบเมนูเกมบน + เมนูแฮมเบอร์เกอร์ `☰`, Floating Room Badge มุมซ้ายบน (เฉพาะ My Room), แจ้งเตือน `#joining`/`#toast` มุมขวาบน, Floating Chat & Emote Dock มุมล่างซ้าย (ยุบอัตโนมัติใน `mode 1` / `mode 4`)

## Bilingual & DOM Contracts
- ข้อความ UI ใหม่ทุกจุดต้องรองรับทั้ง **ไทย** และ **อังกฤษ** ใน `updateLanguage()` (`web/launcher.js`)
- คง ID สำคัญที่ `runtime.js`, `rooms.js` และสคริปต์เทสต์ผูกอยู่:
  `#character`, `#account`, `#playerName`, `#secret`, `#appearance`, `#startGame`, `#joinGame`, `#authError`, `#destinations`, `#invite`, `#logout`, `#skinFile`, `#btnSkin`, `#btnEmote`, `#btnMute`, `#chatDock`, `#chatForm`, `#chatInput`, `#chatFeed`, `#roomBadge`, `#moreMenu`
- หน้าล็อกอินใช้ Side Drawer ชิดซ้าย (หัวข้อ `เข้าสู่ระบบ` ไม่มี `GETFLIX2` ซ้ำกับโลโก้ `GA2-ZXD44` ด้านบน) และบนมือถือแนวตั้งยุบเป็น bottom sheet
