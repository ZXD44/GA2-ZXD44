import { CHANNEL_URL } from './config.js';

const $ = id => document.getElementById(id);
const t = (th,en) => document.documentElement.lang === 'th' ? th : en;

export function roomNatives() {
  const dialog = $('roomDialog'), code = $('roomCode'), invite = $('invite');
  const queue = [], channels = $('channels');
  let hostName;
  let socket, room = '', hosting = false, queued = 0, owner = 0;
  function ask(title, message, confirm, field, readOnly = false) {
    if (dialog.open) return Promise.resolve(false);
    $('roomTitle').textContent = title;
    $('roomMessage').textContent = message;
    $('roomYes').textContent = confirm || t('ตกลง','OK');
    $('roomNo').textContent = t('ยกเลิก','Cancel');
    $('roomNo').hidden = !confirm;
    $('roomNo').onclick = () => dialog.close('cancel');
    code.hidden = field === undefined;
    channels.hidden = code.hidden || readOnly;
    code.required = !channels.hidden;
    code.placeholder = t('รหัสห้องจากเจ้าห้อง','Room key from host');
    code.readOnly = readOnly;
    code.value = field || '';
    dialog.returnValue = '';
    dialog.showModal();
    if (!code.hidden) { code.focus(); code.select(); }
    return new Promise(resolve => dialog.addEventListener('close', () => {
      $('game')?.focus();
      resolve(dialog.returnValue === 'ok');
    }, {once:true}));
  }
  function failure() {
    return ask(t('เชื่อมต่อห้องไม่ได้','Room unavailable'),t(
      'ตรวจสอบรหัสห้องและเปิดเกมจากเซิร์ฟเวอร์เดียวกับเพื่อน เจ้าห้องต้องเปิดเกมค้างไว้',
      'Check the code and use the same server as your friend. The host must keep the game open.'));
  }
  function connect(request) {
    return new Promise((resolve,reject) => {
      const url = CHANNEL_URL ? new URL(CHANNEL_URL) : new URL('./channel',location.href);
      if (!CHANNEL_URL) url.protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
      const ws = new WebSocket(url);
      ws.binaryType = 'arraybuffer';
      const timeout = setTimeout(() => ws.close(),8000);
      ws.onopen = () => ws.send(JSON.stringify(request));
      ws.onmessage = e => {
        if (typeof e.data === 'string') {
          clearTimeout(timeout);
          const hello = JSON.parse(e.data);
          if (request.action === 'list') {
            ws.onclose = null;
            ws.close();
            resolve(hello);
            return;
          }
          socket = ws;
          room = hello.key;
          owner = hello.owner;
          hosting = hello.id === 0;
          if (hosting) {
            invite.dataset.channel = hello.channel;
            invite.textContent = t('ห้องของฉัน','My channel');
            window.dispatchEvent(new Event('ga2-room-changed'));
          }
          resolve();
        } else {
          queued += e.data.byteLength;
          if (queued > 8 * 2 ** 20 || queue.length > 4096) { ws.close(); return; }
          queue.push(new Uint8Array(e.data));
        }
      };
      ws.onclose = () => {
        clearTimeout(timeout);
        if (socket !== ws) { reject(new Error('Room unavailable')); return; }
        room = ''; socket = null;
        for (let id=1; id <= (hosting ? 7 : 1); id++) queue.push(Uint8Array.of(id,0,3,0));
        delete invite.dataset.channel;
        invite.textContent = t('สร้างห้อง','Create room');
        window.dispatchEvent(new Event('ga2-room-changed'));
        failure();
      };
    });
  }
  invite.onclick = async () => {
    invite.disabled = true;
    try {
      if (!socket) await connect({action:'host',owner,name:hostName});
      if (await ask('#' + invite.dataset.channel + ' · ' + hostName, t(
        'ให้เพื่อนเลือกชื่อห้องนี้ในรายการ LAN แล้วใส่รหัสด้านล่าง ส่งรหัสให้เพื่อนที่ไว้ใจเท่านั้น เปิดหน้านี้ค้างไว้',
        'Friends can select this LAN room and enter the key below. Share only with trusted friends and keep this tab open.'),
        t('คัดลอกรหัส','Copy code'),room,true)) {
        try { await navigator.clipboard.writeText(room); }
        catch { await ask(t('เลือกและคัดลอกรหัส','Select and copy'),'',null,room,true); }
      }
    } catch { await failure(); }
    finally { invite.disabled = false; }
  };
  return {
    Java_ga2web_WebRuntime_confirmCharacter: async () => Number(await ask(
      t('ยืนยันตัวละคร','Confirm character'),t('สร้างตัวละครด้วยชื่อและสายต่อสู้ที่เลือกไว้หรือไม่','Create this character with the selected name and fighting style?'),t('สร้างตัวละคร','Create'))),
    Java_ga2web_WebRuntime_saveWarning: async () => { await ask(t('โหลดเซฟไม่ได้','Could not load save'),
      t('เกมหยุดการเข้าเล่นเพื่อรักษาเซฟเดิมไว้ ตรวจสอบพื้นที่จัดเก็บและบันทึกระบบก่อนลองอีกครั้ง อย่าล้างข้อมูลเว็บไซต์',
        'The original save was kept. Check browser storage and the system log before retrying. Do not clear site data.')); },
    Java_kotori_net_LocalTransport_allowInvites: (_,uid,name) => {
      owner = uid;
      hostName = String(name);
      invite.dataset.host = hostName;
      invite.hidden = false;
      window.dispatchEvent(new Event('ga2-room-changed'));
    },
    Java_kotori_net_LocalTransport_noMatch: () => ask('Tournament',t('ให้เจ้าห้องเปิด Tournament ก่อน หรือรอที่ว่าง','Wait for the host to open Tournament or for a free slot.')),
    Java_kotori_net_LocalTransport_owner: () => owner,
    Java_kotori_net_LocalTransport_leaveRoom: () => {
      invite.hidden = true;
      if (socket) {
        socket.onmessage = socket.onclose = null;
        socket.close();
      }
      socket = null;
      room = '';
      hosting = false;
      queued = queue.length = 0;
    },
    Java_kotori_net_LocalTransport_joinRoom: async () => {
      try {
        const rooms = await connect({action:'list'});
        channels.replaceChildren();
        for (const r of rooms) {
          const option = new Option('#' + r.id + ' · ' + r.name + '   ' + r.players + '/' + r.max, r.id);
          option.disabled = r.players >= r.max;
          channels.append(option);
        }
        if (!rooms.some(r=>r.players < r.max)) {
          await ask('LAN', t('ไม่มีห้องว่าง ให้เพื่อนกดสร้างห้องแล้วลองใหม่','No open room. Ask a friend to create one and retry.'));
          return 0;
        }
        if (!await ask(t('ห้องในเครือข่าย','LAN rooms'),t(
          'เลือกห้องแล้วใส่รหัสให้ตรงตัวพิมพ์ คุณจะเล่นด้วยตัวละครแขกชั่วคราว',
          'Choose a room and enter its case-sensitive key to play as a guest.'),t('เข้าร่วม','Join'),'')) return 0;
        const key = code.value.trim();
        code.value = '';
        const selected = channels.selectedOptions[0]?.textContent || '';
        const match = selected.match(/·\s*(.+?)\s+\d+\/\d+$/);
        if (match) invite.dataset.host = match[1].trim();
        await connect({action:'join',id:Number(channels.value),key});
        window.dispatchEvent(new Event('ga2-room-changed'));
        return 1;
      } catch { await failure(); return 0; }
    },
    Java_kotori_net_LocalTransport_nextPacket: () => queue[0]?.length || 0,
    Java_kotori_net_LocalTransport_readPacket: (_, bytes) => {
      const packet = queue.shift(); bytes.set(packet); queued = Math.max(0,queued-packet.length);
    },
    Java_kotori_net_LocalTransport_sendPacket: (_,route,op,port,bytes) => {
      if (socket?.readyState !== WebSocket.OPEN || socket.bufferedAmount > 4 * 2 ** 20) return 0;
      const packet = new Uint8Array(4+(bytes?.length || 0));
      packet.set([route >> 8,route & 255,op,port]);
      if (bytes) packet.set(bytes,4);
      socket.send(packet);
      return 1;
    }
  };
}
