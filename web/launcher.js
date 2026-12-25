import { createRuntime } from './runtime.js';
import { rememberAssets } from './assets.js';
import { CLOUD_AUTH } from './config.js';

const $ = id => document.getElementById(id);
const loading = $('loading'), status = $('status'), log = $('log');
const logPanel = $('logPanel'), logButton = $('toggleLog'), full = $('btnFull');
const runtime = window.GA2 = createRuntime($('stage'), status);
const english = {
  'กำลังเตรียมเกม':'Preparing game', 'กำลังโหลดฟอนต์และระบบเกม':'Loading fonts and runtime',
  'กำลังเริ่มระบบเกม':'Starting runtime', 'กำลังเตรียมไฟล์เกม':'Preparing game files',
  'กำลังโหลดข้อมูลเกม':'Loading game data', 'กำลังเตรียมสนามต่อสู้':'Preparing the arena',
  'กำลังโหลดข้อมูลตัวละคร':'Loading characters', 'กำลังเตรียมเมนูเกม':'Preparing menus',
  'กำลังวาดภาพแรก':'Drawing the first frame', 'พร้อมเล่น':'Ready',
  'เปิดเกมไม่สำเร็จ':'Could not start the game', 'ปิดเกมแล้ว':'Game closed', 'เกมหยุดทำงาน':'Game stopped',
  'โหลด CheerpJ ไม่สำเร็จ กรุณาตรวจสอบอินเทอร์เน็ต':'CheerpJ could not load. Check your connection.',
  'การเปิดเกมครั้งแรกอาจใช้เวลา 2–3 นาที':'First launch may take 2–3 minutes',
  'กำลังใช้ไฟล์เกมที่บันทึกไว้ในเครื่อง':'Reusing game files stored on this device',
  'เปิดบันทึกระบบที่มุมขวาบนเพื่อดูรายละเอียด':'Open the log in the top right for details',
  'กดปุ่มเพื่อเปิดเกมใหม่':'Press Retry to reopen the game',
  'กำลังเตรียมห้องเล่น…':'Preparing your room…', 'กำลังโหลดตัวละคร…':'Loading your character…',
};
let detail = $('loadDetail').textContent, tip = $('loadInfo').textContent;
let joinText = 'กำลังเตรียมห้องเล่น…';
function updateLanguage() {
  const en = document.documentElement.lang === 'en';
  const t = (th,eng) => en ? eng : th;
  $('language').querySelector('span').textContent = t('ภาษา: ไทย → EN','Language: EN → ไทย');
  $('language').setAttribute('aria-label', t('เปลี่ยนภาษาเป็นอังกฤษ','Switch to Thai'));
  $('loadDetail').textContent = en ? english[detail] || detail : detail;
  $('loadInfo').textContent = en ? english[tip] || tip : tip;
  $('joining').textContent = en ? english[joinText] : joinText;
  $('retry').textContent = t('ลองอีกครั้ง','Retry');
  $('install').querySelector('span').textContent = t('ติดตั้งแอป','Install app');
  $('invite').textContent = $('invite').dataset.channel ? t('ห้องของฉัน','My channel') : t('สร้างห้อง','Create room');
  $('destinations').options[0].text = t('พื้นที่ทั้งหมด & กาชา…','All areas & Gacha…');
  $('btnMyRoom').querySelector('span').textContent = t('ห้องของฉัน','My Room');
  $('btnModes').querySelector('span').textContent = t('โหมดเล่น','Play Modes');
  $('btnGear').querySelector('span').textContent = t('ตัวละคร & ร้าน','Character & Shop');
  $('lblPvp').textContent = t('โหมดต่อสู้ PvP','PvP Modes');
  $('lblPve').textContent = t('มินิเกม & เควสต์','Minigames & PvE');
  $('lblGear').textContent = t('ตัวละคร & ร้านค้า','Character & Shop');
  $('btnTour').textContent = t('ทัวร์นาเมนต์','Tournament');
  $('btnStreet').textContent = t('สตรีทไฟท์','Street Fight');
  $('btnTeamStreet').textContent = t('Team Street','Team Street');
  $('btnTeamDogfight').textContent = t('Team Dogfight','Team Dogfight');
  $('btnEquip').textContent = t('แต่งตัว','Equip');
  $('btnSkin').textContent = t('นำเข้าสกิน .skin2','Import .skin2 Skin');
  $('btnShop').textContent = t('ร้านค้า','Shop');
  $('lblAreas').textContent = t('กาชา & พื้นที่ทั้งหมด','Gacha & All Areas');
  $('lblSystem').textContent = t('ตั้งค่าระบบ','System');
  $('btnStadium').textContent = t('สนามบอล (Stadium)','Goal Shoot (Stadium)');
  $('btnEndless').textContent = t('ดันเจี้ยนไม่รู้จบ','Endless Dungeon');
  $('btnMegaHQ').textContent = t('ศูนย์เควสต์ NPC','NPC Quests (HQ)');
  $('btnMarket').textContent = t('ตลาด (Market)','Market');
  $('btnQuests').textContent = t('เควสต์ (Quests)','Quests');
  $('menuToggle').title = $('menuToggle').setAttribute('aria-label', t('เมนู','Menu')) || t('เมนู','Menu');
  const mode = Number($('destinations').dataset.mode || -1);
  const inRoom = mode === 14;
  $('btnMyRoom').classList.toggle('active', inRoom);
  $('btnMyRoom').setAttribute('aria-current', inRoom ? 'page' : 'false');
  const inOtherMode = mode >= 0 && mode !== 14;
  $('btnModes').classList.toggle('active', inOtherMode);
  $('btnModes').setAttribute('aria-current', inOtherMode ? 'page' : 'false');
  const p = Number($('destinations').dataset.players || 1);
  $('roomPlayers').textContent = t(`${p} คน`, `${p} online`);
  $('chatInput').placeholder = t('แชตในห้อง… (Enter)', 'Room chat… (Enter)');
  $('chatToggle').title = $('chatToggle').setAttribute('aria-label', t('แชต', 'Chat')) || t('แชต', 'Chat');
  $('btnEmote').title = $('btnEmote').setAttribute('aria-label', t('ท่าทาง', 'Emotes')) || t('ท่าทาง', 'Emotes');
  const muted = $('btnMute').getAttribute('aria-pressed') === 'true';
  $('btnMute').title = muted ? t('เปิดเสียง', 'Unmute') : t('ปิดเสียง', 'Mute');
  $('btnMute').setAttribute('aria-label', $('btnMute').title);
  const emoNames = en ? ['Happy','Laugh','Angry','Sad','Wave','Clap','Dance','Bow']
    : ['ดีใจ','หัวเราะ','โกรธ','เสียใจ','ทักทาย','ปรบมือ','เต้น','คำนับ'];
  [...$('emoteMenu').querySelectorAll('button')].forEach((b, i) => { b.textContent = emoNames[i] || b.textContent; });
  $('chatDock').classList.toggle('collapsed', mode === 1 || mode === 4);
  const badge = $('roomBadge');
  const hostName = $('invite').dataset.host || $('playerName').value || 'My Room';
  const hosted = Boolean($('invite').dataset.channel);
  const canHost = !$('invite').hidden;
  badge.hidden = mode !== 14;
  $('rbTitle').textContent = t(`ห้องของ ${hostName}`, `${hostName}'s Room`);
  $('rbStatus').textContent = hosted ? t(`เปิดรับเพื่อน #${$('invite').dataset.channel}`, `LAN #${$('invite').dataset.channel}`)
    : canHost ? t('ส่วนตัว', 'Private') : t('เข้าร่วมห้องเพื่อน', 'Joined friend');
  $('rbCount').textContent = t(`${p}/8 คน`, `${p}/8 players`);
  $('rbAction').hidden = !canHost;
  $('rbAction').textContent = hosted ? t('ดู / คัดลอกรหัสห้อง', 'View / Copy key') : t('สร้างห้องชวนเพื่อน', 'Open LAN room');
  $('authStatus').textContent = t('เซิร์ฟเวอร์พร้อมใช้งาน','Server ready');
  $('authTitle').textContent = t('เข้าสู่ระบบ','Sign in');
  $('authSub').textContent = t('เลือกบัญชีหรือตั้งชื่อนักสู้เพื่อเข้าห้องเล่นทันที','Sign in or pick a fighter name to enter your room');
  $('nameLabel').textContent = t('ชื่อตัวละคร','Character name');
  $('playerName').placeholder = t('กรอกชื่อ 1–16 ตัวอักษร','Enter 1–16 characters');
  $('secretLabel').textContent = t('รหัสผ่าน','Password');
  $('styleLabel').textContent = t('รูปแบบตัวละคร','Character style');
  $('appearance').options[0].text = t('นักสู้ชาย','Male fighter');
  $('appearance').options[1].text = t('นักสู้หญิง','Female fighter');
  const gCards = [...document.querySelectorAll('.gender-card')];
  if (gCards[0]) gCards[0].querySelector('span').textContent = t('นักสู้ชาย','Male fighter');
  if (gCards[1]) gCards[1].querySelector('span').textContent = t('นักสู้หญิง','Female fighter');
  const account = $('account');
  account.options[0].text = t('เล่นด้วยเซฟเดิม','Play with local save');
  account.options[1].text = CLOUD_AUTH ? t('เข้าสู่ระบบคลาวด์','Cloud sign in') : t('เข้าสู่ระบบบนเครื่องนี้','Local sign in');
  account.options[2].text = CLOUD_AUTH ? t('สมัครบัญชีคลาวด์','Create cloud account') : t('สมัครบนเครื่องนี้','Create local account');
  account.options[1].disabled = account.options[2].disabled = !window.crypto?.subtle;
  const tabLabels = [t('เล่นทันที','Quick play'), t('เข้าสู่ระบบ','Sign in'), t('สมัครใหม่','Register')];
  [...document.querySelectorAll('.auth-tab')].forEach((tab, i) => {
    tab.textContent = tabLabels[i];
    const active = tab.dataset.mode === account.value;
    tab.classList.toggle('active', active);
    tab.setAttribute('aria-selected', String(active));
    tab.disabled = i > 0 && !window.crypto?.subtle;
  });
  $('secretWrap').hidden = !account.value;
  $('authBadge').textContent = account.value === 'register' ? t('สมัครใหม่','NEW') :
    account.value === 'login' ? t('บัญชี','ACCOUNT') : t('เซฟเดิม','LOCAL');
  $('secret').placeholder = t('รหัสผ่าน 10 ตัวขึ้นไป','Password, 10+ characters');
  $('startGame').textContent = account.value === 'register' ? t('สมัครและเล่น','Register & play') :
    account.value ? t('เข้าสู่ระบบ','Sign in') : t('เริ่มเล่น','Start');
  $('logout').querySelector('span').textContent = t('ออกจากเกม','Exit game');
  $('logout').title = t('ออกจากเกมและปิดห้องของคุณ','Exit game and close your hosted room');
  $('joinGame').textContent = t('เข้าร่วม','Join');
  $('saveHint').textContent = !window.crypto?.subtle ?
    t('เล่นเป็นแขกได้ • บัญชีต้องใช้ HTTPS หรือ localhost','Guest play available. Sign in requires HTTPS or localhost.') :
    account.value ? (CLOUD_AUTH ? t('บัญชีคลาวด์ • ซิงค์เซฟและสกินข้ามเครื่อง','Cloud account • syncs saves and skins across devices')
      : t('บัญชีเฉพาะเครื่องนี้ • เข้าห้องเพื่อนด้วยตัวละครชั่วคราว','Local account. Joining uses a temporary guest.')) :
    t('ใช้ชื่อเดิมเพื่อเล่นต่อบนเครื่องนี้','Use the same name to continue on this device.');
  $('installTitle').textContent = t('ติดตั้งแอป GA2','Install GA2');
  $('installHelp').querySelector('button').textContent = t('ปิด','Close');
  $('installHelp').querySelector('small').textContent = t('ต้องใช้อินเทอร์เน็ตตอนเปิดเกม เซฟเก็บตามอุปกรณ์และที่อยู่เว็บ','Startup needs internet access. Saves are specific to this device and web address.');
  logPanel.querySelector('b').textContent = t('บันทึกระบบ','System log');
  logButton.querySelector('span').textContent = logPanel.querySelector('b').textContent;
  logButton.title = logPanel.querySelector('b').textContent;
  logPanel.setAttribute('aria-label', logButton.title);
  logButton.setAttribute('aria-label', logButton.title);
  $('closeLog').setAttribute('aria-label',t('ปิดบันทึกระบบ','Close log'));
  $('stage').setAttribute('aria-label',t('หน้าจอเกม','Game screen'));
  loading.setAttribute('aria-label',t('เปิดเกม','Launch game'));
  $('loadBar').parentNode.setAttribute('aria-label',t('ความคืบหน้าการเปิดเกม','Startup progress'));
  full.title = document.fullscreenElement ? t('ออกจากโหมดเต็มจอ','Exit fullscreen') : t('เต็มจอ','Fullscreen');
  full.querySelector('span').textContent = full.title;
  full.setAttribute('aria-label',full.title);
  $('rotateTitle').textContent = t('กรุณาหมุนจอเป็นแนวนอน','Rotate to Landscape');
  $('rotateSub').textContent = t('GetAmped 2 ออกแบบสำหรับแนวนอน (16:9) เพื่อการควบคุมที่แม่นยำ','GetAmped 2 is designed for landscape (16:9) for accurate controls');
  $('btnLockLandscape').textContent = t('เต็มจอ + ล็อกแนวนอน','Fullscreen + Lock Landscape');
  const ctrlOn = !document.body.classList.contains('controls-off');
  $('btnControlsToggle').setAttribute('aria-pressed', String(ctrlOn));
  $('btnControlsToggle').querySelector('span').textContent = ctrlOn ? t('ซ่อนปุ่มกดสัมผัส','Hide touch controls') : t('แสดงปุ่มกดสัมผัส','Show touch controls');
}
try { if (localStorage.getItem('ga2.lang') === 'en') document.documentElement.lang = 'en'; } catch {}
updateLanguage();
$('account').addEventListener('change', updateLanguage);
for (const tab of document.querySelectorAll('.auth-tab')) {
  tab.onclick = () => {
    if (tab.disabled) return;
    $('account').value = tab.dataset.mode;
    $('account').dispatchEvent(new Event('change'));
  };
}
function setGender(idx) {
  const g = idx === 1 ? 1 : 0;
  $('appearance').selectedIndex = g;
  for (const c of document.querySelectorAll('.gender-card')) {
    const on = Number(c.dataset.gender) === g;
    c.classList.toggle('active', on);
    c.setAttribute('aria-pressed', String(on));
  }
  try { localStorage.setItem('ga2.gender', String(g)); } catch {}
}
try { if (localStorage.getItem('ga2.gender') === '1') setGender(1); } catch {}
for (const card of document.querySelectorAll('.gender-card')) {
  card.onclick = () => setGender(Number(card.dataset.gender));
}
$('toggleSecret').onclick = () => {
  const sec = $('secret');
  const show = sec.type === 'password';
  sec.type = show ? 'text' : 'password';
  $('toggleSecret').setAttribute('aria-pressed', String(show));
};
$('language').onclick = () => {
  const root = document.documentElement;
  root.lang = root.lang === 'th' ? 'en' : 'th';
  try { localStorage.setItem('ga2.lang',root.lang); } catch {}
  updateLanguage();
  if (loading.hidden) runtime.getCanvas().focus();
};
window.addEventListener('ga2-joining', () => { joinText = 'กำลังเตรียมห้องเล่น…'; updateLanguage(); });
window.addEventListener('ga2-stage-ready', updateLanguage);
window.addEventListener('ga2-room-changed', updateLanguage);
$('rbCollapse').onclick = () => {
  const c = $('roomBadge').classList.toggle('collapsed');
  $('rbCollapse').textContent = c ? '+' : '−';
};
$('rbAction').onclick = () => $('invite').click();
let toastTimer = 0;
window.addEventListener('ga2-toast', e => {
  const el = $('toast');
  el.textContent = e.detail;
  el.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { el.hidden = true; }, 3200);
});
window.addEventListener('ga2-chat', e => {
  const { sender, text } = e.detail;
  const feed = $('chatFeed');
  const item = document.createElement('div');
  item.className = 'chat-msg';
  if (sender) {
    const b = document.createElement('b');
    b.textContent = sender;
    item.appendChild(b);
  }
  item.appendChild(document.createTextNode(text));
  feed.appendChild(item);
  while (feed.children.length > 5) feed.firstChild.remove();
  setTimeout(() => item.classList.add('faded'), 8500);
  setTimeout(() => item.remove(), 9100);
});
$('chatToggle').onclick = () => {
  const dock = $('chatDock');
  dock.classList.toggle('collapsed');
  if (!dock.classList.contains('collapsed')) $('chatInput').focus();
};
$('btnEmote').onclick = e => {
  e.stopPropagation();
  const em = $('emoteMenu');
  em.hidden = !em.hidden;
  $('btnEmote').setAttribute('aria-expanded', String(!em.hidden));
};
$('btnMute').onclick = () => {
  const next = $('btnMute').getAttribute('aria-pressed') !== 'true';
  $('btnMute').setAttribute('aria-pressed', String(next));
  runtime.setMuted(next);
  updateLanguage();
};
$('chatInput').addEventListener('keydown', e => {
  e.stopPropagation();
  if (e.key === 'Escape') { $('chatInput').blur(); runtime.getCanvas()?.focus(); }
});
document.addEventListener('click', e => {
  const em = $('emoteMenu');
  if (!em.hidden && !em.contains(e.target) && e.target !== $('btnEmote')) {
    em.hidden = true;
    $('btnEmote').setAttribute('aria-expanded', 'false');
  }
});

const moreMenu = $('moreMenu'), menuToggle = $('menuToggle');
const menus = [
  [moreMenu, menuToggle],
  [$('modesPopover'), $('btnModes')],
  [$('gearPopover'), $('btnGear')],
];
function closeAllMenus(except = null) {
  for (const [panel, btn] of menus) {
    if (panel === except) continue;
    panel.hidden = true;
    btn.setAttribute('aria-expanded', 'false');
  }
}
for (const [panel, btn] of menus) {
  btn.onclick = e => {
    e.stopPropagation();
    const open = panel.hidden;
    closeAllMenus(panel);
    panel.hidden = !open;
    btn.setAttribute('aria-expanded', String(open));
  };
  panel.addEventListener('click', e => {
    if (e.target.closest('button')) closeAllMenus();
  });
}
document.addEventListener('click', e => {
  if (!menus.some(([p, b]) => p.contains(e.target) || b === e.target || b.contains(e.target))) closeAllMenus();
});
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && menus.some(([p]) => !p.hidden)) { e.stopPropagation(); closeAllMenus(); }
});

function toggleLog() {
  logPanel.hidden = !logPanel.hidden;
  logButton.setAttribute('aria-expanded', String(!logPanel.hidden));
  if (logPanel.hidden) {
    (loading.hidden ? runtime.getCanvas() : logButton).focus();
  } else {
    $('closeLog').focus();
    log.scrollTop = log.scrollHeight;
  }
}
logButton.onclick = $('closeLog').onclick = toggleLog;
document.addEventListener('keydown', e => {
  if (!logPanel.hidden && e.key === 'Escape') {
    e.stopPropagation();
    toggleLog();
  }
});

full.hidden = !document.fullscreenEnabled;
const lockLandscape = async () => {
  try {
    if (!document.fullscreenElement && document.documentElement.requestFullscreen) {
      await document.documentElement.requestFullscreen();
    }
    await screen.orientation?.lock?.('landscape');
  } catch {}
};
if (new URLSearchParams(location.search).has('mobile-ui')) document.body.classList.add('touch-ui');
$('btnLockLandscape').onclick = lockLandscape;
$('btnControlsToggle').onclick = () => {
  document.body.classList.toggle('controls-off');
  updateLanguage();
};
window.addEventListener('ga2-stage-ready', () => {
  if (matchMedia('(any-pointer: coarse)').matches) screen.orientation?.lock?.('landscape').catch(() => {});
});
full.onclick = async () => {
  try {
    if (document.fullscreenElement) await document.exitFullscreen();
    else {
      await document.documentElement.requestFullscreen();
      if (matchMedia('(any-pointer: coarse)').matches) screen.orientation?.lock?.('landscape').catch(() => {});
    }
    if (loading.hidden) runtime.getCanvas().focus();
  } catch (e) { console.warn('เปิดโหมดเต็มจอไม่ได้', e); }
};
document.addEventListener('fullscreenchange', () => {
  const active = !!document.fullscreenElement;
  full.setAttribute('aria-pressed', String(active));
  updateLanguage();
});
$('retry').onclick = () => location.reload();

const start = performance.now();
const timer = setInterval(() => {
  if (runtime.assets?.hits && !stopped && tip !== 'กำลังใช้ไฟล์เกมที่บันทึกไว้ในเครื่อง') {
    tip = 'กำลังใช้ไฟล์เกมที่บันทึกไว้ในเครื่อง';
    updateLanguage();
  }
  const seconds = Math.floor((performance.now() - start) / 1000);
  $('time').textContent = [Math.floor(seconds / 60), seconds % 60].map(n => String(n).padStart(2, '0')).join(':');
}, 1000);

let percent = 0, stopped = false;
function progress(value, message) {
  if (stopped || value <= percent) return;
  percent = value;
  $('loadBar').style.width = value + '%';
  $('loadBar').parentNode.setAttribute('aria-valuenow', value);
  $('loadPct').textContent = value + '%';
  detail = status.textContent = message;
  updateLanguage();
}

function stop(message, error, code = 'fatal') {
  if (stopped) return;
  stopped = true;
  clearInterval(timer);
  if (error) console.error(error);
  document.body.classList.remove('playing');
  loading.hidden = false;
  loading.classList.add('stopped');
  status.textContent = code;
  $('loadTitle').textContent = error ? 'ERROR' : 'EXIT';
  detail = message;
  tip = error ? 'เปิดบันทึกระบบที่มุมขวาบนเพื่อดูรายละเอียด' : 'กดปุ่มเพื่อเปิดเกมใหม่';
  updateLanguage();
  $('retry').hidden = false;
}

// Keep the probe's text log and follow live output only when already at the bottom.
const debug = new URLSearchParams(location.search).has('debug');
for (const key of ['log', 'warn', 'error']) {
  const original = console[key].bind(console);
  console[key] = (...args) => {
    original(...args);
    let text;
    try { text = args.map(String).join(' ').trimEnd(); } catch { return; }
    if (!text) return;
    if (text.startsWith('ROOMWATCH watching ')) { joinText = 'กำลังโหลดตัวละคร…'; updateLanguage(); }
    const follow = !logPanel.hidden && log.scrollTop + log.clientHeight >= log.scrollHeight - 4;
    const line = document.createElement('div');
    line.textContent = text;
    log.appendChild(line);
    if (log.childElementCount > 500) log.firstChild.remove();
    if (follow) log.scrollTop = log.scrollHeight;
    if (debug && /^\[(kwtg|trace|web|gl|dump|beacon)\]/.test(text)) {
      fetch('./__log?m=' + encodeURIComponent(text.slice(0, 240))).catch(() => {});
    }
    // Milestones reflect boot stages, not bytes downloaded.
    if (text.startsWith('[web] loading GetFlix2')) progress(35, 'กำลังโหลดข้อมูลเกม');
    if (text.startsWith('[Localization]')) progress(72, 'กำลังโหลดข้อมูลตัวละคร');
    if (text.startsWith('NPCLOBBY tournament loaded:')) progress(55, 'กำลังเตรียมสนามต่อสู้');
    if (text.startsWith('file conf/us/style/')) progress(72, 'กำลังโหลดข้อมูลตัวละคร');
    if (text.startsWith('file conf/us/npc/')) progress(82, 'กำลังเตรียมเมนูเกม');
  };
}

window.addEventListener('ga2-window-created', () => progress(95, 'กำลังวาดภาพแรก'));
window.addEventListener('ga2-first-frame', () => {
  if (stopped) return;
  console.log('[web] game cache', JSON.stringify(runtime.assets), 'ready ms', Math.round(performance.now()));
  clearInterval(timer);
  progress(100, 'พร้อมเล่น');
  status.textContent = 'ready';
  setTimeout(() => {
    if (stopped) return;
    loading.hidden = true;
    document.body.classList.add('playing');
    if (logPanel.hidden) runtime.getCanvas().focus();
  }, 360);
}, { once: true });
window.addEventListener('error', e => {
  if (!loading.hidden) stop('เปิดเกมไม่สำเร็จ', e.error || e.message || 'window error', 'error');
});
window.addEventListener('unhandledrejection', e => {
  if (!loading.hidden) stop('เปิดเกมไม่สำเร็จ', e.reason || 'unhandled rejection', 'error');
});

function loadCheerpJ() {
  return new Promise((resolve, reject) => {
    const script = document.createElement('script');
    script.src = 'https://cjrtnc.leaningtech.com/4.3/loader.js';
    script.onload = resolve;
    script.onerror = () => reject(new Error('โหลด CheerpJ ไม่สำเร็จ กรุณาตรวจสอบอินเทอร์เน็ต'));
    document.head.appendChild(script);
  });
}

try {
  progress(5, 'กำลังโหลดฟอนต์และระบบเกม');
  runtime.assets = await rememberAssets();
  const fontPromise = runtime.preloadFonts();
  const [response, build] = await Promise.all([fetch('./glweb-natives.json'), fetch('./game/build-manifest.json').then(r => r.json()), loadCheerpJ()]);
  if (build.dataFlavor !== 'GetFlix2' || build.java !== 17 || build.main !== 'ga2.client.WebClient')
    throw new Error('Run build.ps1 to install GetFlix2');
  if (!response.ok) throw new Error('glweb-natives.json HTTP ' + response.status);
  runtime.installGL(await response.json());
  progress(14, 'กำลังเริ่มระบบเกม');
  await cheerpjInit({ version: build.java, natives: runtime.natives, status: 'none', enableInputMethods: false, javaProperties: ['user.dir=/files'] });
  try { cheerpjCreateDisplay(1, 1, $('awt')); } catch (e) { console.warn(e); }
  progress(24, 'กำลังเตรียมไฟล์เกม');
  await fontPromise;
  const code = await cheerpjRunMain(build.main, build.entries.map(jar => '/app/game/' + jar).join(':'));
  stop(code === 0 ? 'ปิดเกมแล้ว' : 'เกมหยุดทำงาน', code && build.main + ' exited with ' + code, 'exit ' + code);
} catch (e) {
  stop(e.message?.startsWith('โหลด CheerpJ') ? e.message : 'เปิดเกมไม่สำเร็จ', e.stack || String(e));
}
