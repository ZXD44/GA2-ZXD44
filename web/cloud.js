// Supabase email/password auth + Cloud Save sync (zero deps, publishable key only).
import { SUPABASE_URL, SUPABASE_KEY } from './config.js';

let session = null; // { token, userId }

function bytesToB64(input) {
  const bytes = input instanceof Uint8Array
    ? input
    : new Uint8Array(input.buffer, input.byteOffset, input.byteLength);
  let binary = '';
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(binary);
}

function b64ToInt8(b64) {
  const binary = atob(b64);
  const out = new Int8Array(binary.length);
  for (let i = 0; i < binary.length; i++) out[i] = binary.charCodeAt(i);
  return out;
}

async function toEmail(name) {
  const data = new TextEncoder().encode(name.normalize('NFC'));
  const digest = new Uint8Array(await crypto.subtle.digest('SHA-256', data));
  const hex = Array.from(digest, b => b.toString(16).padStart(2, '0')).join('');
  return 'u_' + hex.slice(0, 24) + '@ga2-zxd44.local';
}

function authHeaders(json = true) {
  const h = { apikey: SUPABASE_KEY };
  if (session?.token) h.Authorization = 'Bearer ' + session.token;
  if (json) h['Content-Type'] = 'application/json';
  return h;
}

export function cloudClear() {
  session = null;
}

export async function cloudSignIn(name, password, register) {
  if (!globalThis.crypto?.subtle) throw Error('ต้องใช้ HTTPS หรือ localhost เพื่อเข้าสู่ระบบ');
  if (password.length < 10 || password.length > 128) throw Error('รหัสผ่านต้องมี 10–128 ตัว');
  const email = await toEmail(name);
  const endpoint = register
    ? `${SUPABASE_URL}/auth/v1/signup`
    : `${SUPABASE_URL}/auth/v1/token?grant_type=password`;
  const res = await fetch(endpoint, {
    method: 'POST',
    headers: { apikey: SUPABASE_KEY, 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok) {
    const raw = String(body.msg || body.error_description || body.message || body.error || '');
    if (/already registered|already exists/i.test(raw)) throw Error('ชื่อนี้สมัครแล้ว');
    if (/invalid login credentials/i.test(raw)) throw Error('ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง');
    throw Error(raw || 'เชื่อมต่อเซิร์ฟเวอร์บัญชีไม่สำเร็จ');
  }
  const token = body.access_token;
  const userId = body.user?.id;
  if (!token || !userId) {
    if (register) throw Error('กรุณาปิด Confirm email ใน Supabase Auth ก่อนจึงจะสมัครและเข้าเล่นได้ทันที');
    throw Error('ไม่ได้รับสิทธิ์เข้าใช้งานจาก Supabase');
  }
  session = { token, userId };
  return userId.replace(/-/g, '').slice(0, 32).toLowerCase();
}

export async function cloudLoadSave() {
  if (!session) return null;
  try {
    const res = await fetch(`${SUPABASE_URL}/rest/v1/ga2_saves?select=save_b64&limit=1`, {
      headers: authHeaders(false),
    });
    if (!res.ok) {
      if (res.status !== 404) console.warn('[cloud] loadSave HTTP', res.status);
      return null;
    }
    const rows = await res.json();
    const b64 = rows?.[0]?.save_b64;
    return typeof b64 === 'string' && b64.length > 0 ? b64ToInt8(b64) : null;
  } catch (e) {
    console.warn('[cloud] loadSave failed', e);
    return null;
  }
}

export async function cloudSaveData(playerName, bytes) {
  if (!session || !bytes || !bytes.length) return;
  try {
    const res = await fetch(`${SUPABASE_URL}/rest/v1/ga2_saves`, {
      method: 'POST',
      headers: { ...authHeaders(true), Prefer: 'resolution=merge-duplicates' },
      body: JSON.stringify({
        user_id: session.userId,
        player_name: String(playerName || ''),
        save_b64: bytesToB64(bytes),
        updated_at: new Date().toISOString(),
      }),
    });
    if (!res.ok) console.warn('[cloud] saveData HTTP', res.status);
  } catch (e) {
    console.warn('[cloud] saveData failed', e);
  }
}

export async function cloudLoadSkin(sid) {
  if (!session) return null;
  try {
    const id = sid | 0;
    const res = await fetch(
      `${SUPABASE_URL}/rest/v1/ga2_skins?skin_id=eq.${id}&select=skin_b64&limit=1`,
      { headers: authHeaders(false) },
    );
    if (!res.ok) {
      if (res.status !== 404) console.warn('[cloud] loadSkin HTTP', res.status);
      return null;
    }
    const rows = await res.json();
    const b64 = rows?.[0]?.skin_b64;
    return typeof b64 === 'string' && b64.length > 0 ? b64ToInt8(b64) : null;
  } catch (e) {
    console.warn('[cloud] loadSkin failed', e);
    return null;
  }
}

export async function cloudSaveSkin(sid, bytes) {
  if (!session || !bytes || !bytes.length) return;
  try {
    const res = await fetch(`${SUPABASE_URL}/rest/v1/ga2_skins`, {
      method: 'POST',
      headers: { ...authHeaders(true), Prefer: 'resolution=merge-duplicates' },
      body: JSON.stringify({
        user_id: session.userId,
        skin_id: sid | 0,
        skin_b64: bytesToB64(bytes),
        updated_at: new Date().toISOString(),
      }),
    });
    if (!res.ok) console.warn('[cloud] saveSkin HTTP', res.status);
  } catch (e) {
    console.warn('[cloud] saveSkin failed', e);
  }
}
