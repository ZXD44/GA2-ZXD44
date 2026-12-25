// Render complete Thai lines so that browser shaping keeps vowels and tone marks together.
const th = {
  'Invite friends or press Esc for destinations':'ชวนเพื่อนมาเล่น หรือกด Esc เพื่อเลือกสถานที่',
  'CHARACTER SELECT':'เลือกตัวละคร', NAME:'ชื่อตัวละคร', 'SAVED CHARACTERS':'ตัวละครที่บันทึกไว้',
  'Enter a name to get started.':'พิมพ์ชื่อด้านบนเพื่อเริ่มเล่น', START:'เริ่มเล่น', EXIT:'ออก',
  'ROOM CODE':'รหัสห้องเพื่อน', JOIN:'เข้าร่วม', ROOMS:'ห้องเล่น', PLAYERS:'ผู้เล่น', 'LAN OFFLINE':'ยังไม่เข้าห้อง',
  'CHOOSE CHARACTER MODE':'เลือกโหมดตัวละคร', 'Progression':'เริ่มจากศูนย์', 'Fully Unlocked':'ปลดล็อกทั้งหมด',
  'Choose how this character starts. This cannot be changed later.':'เลือกวิธีเริ่มเล่นให้ตัวละครนี้ เมื่อยืนยันแล้วจะเปลี่ยนโหมดไม่ได้',
  'A fresh start: no money, no collection, and room to grow.':'เริ่มด้วยอุปกรณ์พื้นฐาน แล้วค่อย ๆ สะสมไอเทมและพัฒนาตัวละคร',
  'Everything available from the start.':'ใช้อุปกรณ์และไอเทมได้ครบตั้งแต่เริ่มเกม',
  'Please enter a character name first.':'กรุณาพิมพ์ชื่อตัวละครก่อนเริ่มเล่น',
  'Create New Character':'สร้างตัวละครใหม่', 'Your Name':'ชื่อในเกม', 'Select Style:':'เลือกสายต่อสู้',
  'Master Saga':'อาจารย์ซากะ', 'Next Page':'หน้าถัดไป',
  'Do you want to create a character?':'ยืนยันการสร้างตัวละครนี้หรือไม่',
  'Enter your name.':'กรอกชื่อในเกม', 'Select which character to use.':'เลือกตัวละครที่ต้องการใช้',
  'Up to 10 letters is ok.':'ตั้งชื่อได้ไม่เกิน 10 ตัวอักษร',
  'That name has been used already. Please change it to something else.':'ชื่อนี้มีคนใช้แล้ว กรุณาเลือกชื่ออื่น',
  'Creating Room Now':'กำลังสร้างห้อง', 'Room creation completed':'สร้างห้องแล้ว',
  'Failed to create Room':'สร้างห้องไม่สำเร็จ', 'Room Select':'เลือกห้อง', 'Create Room':'สร้างห้อง',
  'Select character':'เลือกตัวละคร', 'Skin Selection':'เลือกสกิน', Preview:'ตัวอย่าง',
  'Choose 3 skins you wish to equip.':'เลือกสกินที่ต้องการใช้ 3 ชุด', "Don't Equip":'ไม่สวมใส่',
  OK:'ตกลง', Yes:'ใช่', No:'ไม่', Cancel:'ยกเลิก', Back:'ย้อนกลับ', Close:'ปิด', Next:'ถัดไป',
  Return:'กลับ', Exit:'ออก', Help:'ช่วยเหลือ', Start:'เริ่ม', Skip:'ข้าม', Confirm:'ยืนยัน',
  'My Room':'ห้องของฉัน', 'World Map':'แผนที่โลก', Shop:'ร้านค้า', Items:'ไอเทม', Equipment:'อุปกรณ์',
  Settings:'ตั้งค่า', Options:'ตัวเลือก', Character:'ตัวละคร', Training:'ฝึกซ้อม', Mission:'ภารกิจ',
  Friends:'เพื่อน', Mail:'จดหมาย', Chat:'แชต', Team:'ทีม', Battle:'ต่อสู้', Ready:'พร้อม',
  'STR.':'โจมตี', 'TEC.':'เทคนิค', 'SPD.':'เร็ว', 'JMP.':'กระโดด', 'DEF.':'ป้องกัน',
  Fighter:'นักสู้', Soldier:'ทหาร', Spy:'สายลับ', Armor:'เกราะหนัก', Magician:'จอมเวท',
};
const special = new Set(['Create New Character','Your Name','Select Style:','OK']);
export function createLabels(getGL) {
  const cache = new Map();
  const canvas = document.createElement('canvas');
  const ctx = canvas.getContext('2d');
  return (value, w, h, alignment, color) => {
    const key = String(value).replace(/#\/|\s+/g, ' ').trim().replace(/ +/g,' ');
    const thai = document.documentElement.lang === 'th';
    const label = thai && key.endsWith("'s Room") ? 'ห้องของ ' + key.slice(0,-7)
      : thai && Object.hasOwn(th, key) ? th[key] : special.has(key) ? key : '';
    if (!label || w > 2048 || h > 720) return 0;
    const id = [label,w,h,alignment,color].join('|');
    if (cache.has(id)) return cache.get(id);
    const { gl, N, state } = getGL();
    canvas.width = w; canvas.height = h;
    const button = key === 'OK' && w >= 48 && h >= 20;
    if (key === 'Create New Character' || key === 'Select Style:') {
      ctx.fillStyle='#101115ee'; ctx.fillRect(0,0,w,h);
      ctx.fillStyle='#ffcc14'; ctx.fillRect(0,0,4,h);
    }
    if (button) { ctx.fillStyle='#ffcc14'; ctx.fillRect(0,0,w,h); }
    const center = button || alignment % 3 === 1;
    ctx.fillStyle = button ? '#101115' : key === 'Your Name' ? '#102038' : '#' + (color >>> 0).toString(16).padStart(8,'0');
    ctx.textBaseline='middle';
    ctx.textAlign = center ? 'center' : alignment % 3 === 2 ? 'right' : 'left';
    const x = center ? w/2 : ctx.textAlign === 'right' ? w-2 : 2;
    if (['Create New Character','Select Style:'].includes(key)) { ctx.shadowColor='#000'; ctx.shadowBlur=4; ctx.shadowOffsetY=1; }
    const big = ['START','Progression','Fully Unlocked','CHARACTER SELECT','CHOOSE CHARACTER MODE'].includes(key);
    let size = Math.min(big ? 32 : 19, Math.floor(h * .78));
    do { ctx.font = 'bold '+size+'px "Leelawadee UI", Tahoma, system-ui, sans-serif'; }
    while (ctx.measureText(label).width > w-6 && --size > 11);
    ctx.fillText(label,x,h/2,Math.max(1,w-4));
    if (cache.size >= 192) {
      const oldest = cache.keys().next().value;
      N.n_kglDeleteTexture(cache.get(oldest)); cache.delete(oldest);
    }
    const texture = N.n_kglCreateTexture();
    gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,canvas);
    Object.assign(state.textures.get(texture),{w,h,loaded:true});
    cache.set(id,texture);
    return texture;
  };
}
