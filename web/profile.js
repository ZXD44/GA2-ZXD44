// Browser-local profiles. Passwords never enter the room protocol.
export async function signIn(name, password, register, store = localStorage) {
  if (!globalThis.crypto?.subtle) throw Error('ต้องใช้ HTTPS หรือ localhost เพื่อเข้าสู่ระบบ');
  if (password.length < 10 || password.length > 128) throw Error('รหัสผ่านต้องมี 10–128 ตัว');
  const key = 'gf2.profile.' + name.normalize('NFC');
  const raw = store.getItem(key);
  if (register && raw) throw Error('ชื่อนี้สมัครแล้ว');
  if (!register && !raw) throw Error('ไม่พบบัญชีบนเครื่องนี้');
  const saved = raw && JSON.parse(raw);
  const salt = saved ? Uint8Array.from(saved.salt) : crypto.getRandomValues(new Uint8Array(16));
  const material = await crypto.subtle.importKey('raw',new TextEncoder().encode(password),'PBKDF2',false,['deriveBits']);
  const bits = await crypto.subtle.deriveBits({name:'PBKDF2',hash:'SHA-256',iterations:600000,salt},material,256);
  const hex = bytes => Array.from(new Uint8Array(bytes),x=>x.toString(16).padStart(2,'0')).join('');
  const verifier = hex(await crypto.subtle.digest('SHA-256',bits));
  if (register) {
    if (store.getItem(key)) throw Error('ชื่อนี้สมัครแล้ว');
    store.setItem(key, JSON.stringify({salt:[...salt],verifier}));
  } else if (saved.verifier !== verifier) throw Error('รหัสผ่านไม่ถูกต้อง');
  return hex(bits).slice(0,32);
}
