// GetFlix2: two isolated Chrome profiles, one private room. Never print the invite code.
// node tools/flow_check.mjs [url] [outDir] [--move] [--market] [--panels] [--gpu] [--reuse-profiles]
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const CHROME = process.env.CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const URL_ = process.argv[2] || 'http://127.0.0.1:8777/';
const OUT = path.resolve(process.argv[3] || '.build/test2p');
const USE_GPU = process.argv.includes('--gpu');
const KEEP_PROFILES = process.argv.includes('--reuse-profiles');
const MOVE_TEST = process.argv.includes('--move');
fs.mkdirSync(OUT, { recursive: true });

const sleep = ms => new Promise(r => setTimeout(r, ms));

async function launchBrowser(name, port, profileDir) {
  if (!KEEP_PROFILES) fs.rmSync(profileDir, { recursive: true, force: true });
  fs.mkdirSync(profileDir, { recursive: true });
  const logStream = fs.createWriteStream(path.join(OUT, `${name}.log`), { flags: 'a' });
  const lines = [];
  const emit = (s) => {
    const line = new Date().toISOString().slice(11, 19) + ' ' + s;
    lines.push(line);
    logStream.write(line + '\n');
    if (/(Room CCE|Room expected|Room UI|ClassCast|errorLogout|GAME_READY|PLAYER_READY|STAGE_SETUP|character select|local connection|joined port|game cache|Exception|FPS|NPCLOBBY|myid:|exit|fatal)/i.test(s)) {
      console.log(`[${name}] ${line}`);
    }
  };
  const chrome = spawn(CHROME, [
    '--headless=new',
    ...(USE_GPU ? [] : ['--disable-gpu', '--enable-unsafe-swiftshader']),
    '--no-first-run', '--no-default-browser-check', '--mute-audio',
    `--remote-debugging-port=${port}`, `--user-data-dir=${profileDir}`,
    '--window-size=1280,760', 'about:blank',
  ], { stdio: 'ignore' });

  let target = null;
  for (let i = 0; i < 150; i++) {
    try {
      const list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
      target = list.find(t => t.type === 'page');
      if (target) break;
    } catch {}
    await sleep(200);
  }
  if (!target) throw new Error(`${name}: devtools unreachable`);
  const ws = new WebSocket(target.webSocketDebuggerUrl);
  await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });

  let nextId = 1;
  const pending = new Map();
  ws.onmessage = ev => {
    const m = JSON.parse(ev.data);
    if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); return; }
    if (m.method === 'Runtime.consoleAPICalled') {
      const t = m.params.args.map(a => a.value !== undefined ? (typeof a.value === 'string' ? a.value : JSON.stringify(a.value)) : (a.description || a.type)).join(' ');
      emit(`[console.${m.params.type}] ${t.slice(0, 2000)}`);
    } else if (m.method === 'Runtime.exceptionThrown') {
      const ex = m.params.exceptionDetails;
      emit(`[exception] ${ex.text} ${ex.exception?.description || ''}`.slice(0, 2000));
    } else if (m.method === 'Log.entryAdded') {
      emit(`[log.${m.params.entry.level}] ${m.params.entry.text}`.slice(0, 1200));
    }
  };
  const send = (method, params = {}, timeoutMs = 15000) => new Promise(res => {
    const id = nextId++;
    const t = setTimeout(() => { if (pending.has(id)) { pending.delete(id); res({ __timeout: true }); } }, timeoutMs);
    pending.set(id, m => { clearTimeout(t); res(m); });
    ws.send(JSON.stringify({ id, method, params }));
  });
  const evalVal = async (expr) => {
    const r = await send('Runtime.evaluate', { expression: expr, returnByValue: true, awaitPromise: true, userGesture: true });
    return r?.result?.result?.value;
  };
  const clickCanvas = async (gx, gy) => {
    const xy = await evalVal(`(() => { const c = GA2.getCanvas(), b = c.getBoundingClientRect(); return { x: b.left + b.width * ${gx} / c.width, y: b.top + b.height * ${gy} / c.height }; })()`);
    await send('Input.dispatchMouseEvent', { type: 'mouseMoved', ...xy });
    await sleep(120);
    await send('Input.dispatchMouseEvent', { type: 'mousePressed', button: 'left', buttons: 1, clickCount: 1, ...xy });
    await sleep(120);
    await send('Input.dispatchMouseEvent', { type: 'mouseReleased', button: 'left', buttons: 0, clickCount: 1, ...xy });
  };
  const holdKey = async (key, vk, ms) => {
    await send('Input.dispatchKeyEvent', { type: 'keyDown', key, windowsVirtualKeyCode: vk });
    await sleep(ms);
    await send('Input.dispatchKeyEvent', { type: 'keyUp', key, windowsVirtualKeyCode: vk });
  };
  const shot = async (tag) => {
    // GAME_READY may precede the end of the black stage transition.
    for (let attempt=0; attempt<12; attempt++) {
      const r = await send('Page.captureScreenshot', { format: 'png' }, 10000);
      if (r?.result?.data) {
        if (!tag.endsWith('-error')) {
          const visible = await evalVal(`(async () => {
            const image = new Image();
            image.src = 'data:image/png;base64,${r.result.data}';
            await image.decode();
            const rect = GA2.getCanvas().getBoundingClientRect();
            const scratch = document.createElement('canvas');
            scratch.width = 24;
            scratch.height = 16;
            const ctx = scratch.getContext('2d');
            ctx.drawImage(image, rect.x, rect.y, rect.width, rect.height, 0, 0, 24, 16);
            const rgba = ctx.getImageData(0,0,24,16).data;
            let bright = 0;
            for (let i=0; i<rgba.length; i+=4) if (rgba[i]+rgba[i+1]+rgba[i+2] > 90) bright++;
            return bright > 60;
          })()`);
          if (!visible) { await sleep(650); continue; }
        }
        const p = path.join(OUT, `${tag}.png`);
        fs.writeFileSync(p, Buffer.from(r.result.data, 'base64'));
        return p;
      }
    }
    throw new Error(name + ' missing visible frame for ' + tag);
  };
  const waitStatus = async (want, sec = 260) => {
    const t0 = Date.now();
    while ((Date.now() - t0) / 1000 < sec) {
      await sleep(1500);
      const st = await evalVal("document.getElementById('status')?.textContent || ''");
      if (st === want) return st;
      if (st && (st.startsWith('exit') || st === 'fatal' || st.startsWith('error'))) throw new Error(`${name} failed: ${st}`);
    }
    throw new Error(`${name} timeout waiting for ${want}`);
  };
  await send('Runtime.enable');
  await send('Log.enable');
  await send('Page.enable');
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    const play = HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play = function(...args) {
      this.addEventListener('playing', () => console.log('[audio] playing', this.currentSrc), {once:true});
      return play.apply(this, args);
    };` });
  await send('Page.navigate', { url: name === 'guest' && process.env.GF2_GUEST_URL || URL_ });

  return {
    name, chrome, ws, lines, emit, send, evalVal, clickCanvas, holdKey, shot, waitStatus,
    close: () => { try { logStream.end(); } catch {} try { ws.close(); } catch {} try { chrome.kill(); } catch {} },
  };
}

const hostProf = path.join(OUT, 'prof-host');
const guestProf = path.join(OUT, 'prof-guest');
const port = Number(process.env.CDP_PORT || 9345);
const host = await launchBrowser('host', port, hostProf);
const guest = await launchBrowser('guest', port+2, guestProf);

async function checkGetFlix() {
  const enter = async (client, button, name) => {
    if (!await client.evalVal(`(async () => {
      const form = document.getElementById('character');
      if (form.hidden) return false;
      document.getElementById('playerName').value = '${name}';
      if (${process.argv.includes('--account')} && window.crypto?.subtle) {
        const {signIn} = await import('./profile.js');
        await signIn('${name}', 'test-profile-01', true);
        document.querySelector('#account').value='login';
        document.querySelector('#account').dispatchEvent(new Event('change'));
        document.querySelector('#secret').value='test-profile-01';
      }
      document.getElementById('${button}').click();
      for(let i=0;i<80 && !form.hidden;i++) await new Promise(r=>setTimeout(r,50));
      return form.hidden;
    })()`)) throw new Error(client.name + ' could not submit character');
  };
  const inStage = async (client, mode, count) => {
    const deadline = Date.now() + 150000;
    while (Date.now() < deadline) {
      const state = await client.evalVal(`(() => {
        const menu = document.getElementById('destinations');
        return [Number(menu.dataset.mode), Number(menu.dataset.players), GA2.getGL().stats.draws];
      })()`);
      if (client.lines.some(l => /error client disconencted|TCPConnection.addData\(\) caused|errorLogout|remote-client timeout|StageSetup Timeout|NoClassDefFoundError|NoSuchMethodError|WebClient exited|command timeout|\[HangWatch\]/.test(l)))
        throw new Error(client.name + ' lost the stage connection');
      if (state?.[0] === mode && state[1] === count) {
        await sleep(2700);
        if (await client.evalVal(`GA2.getGL().stats.draws > ${state[2]} && document.getElementById('joining').hidden`)) return;
      }
      await sleep(750);
    }
    throw new Error(client.name + ' timeout at mode ' + mode + ' players=' + count);
  };
  const travel = async (browser, mode) => {
    await browser.evalVal(`(() => {
      const menu = document.getElementById('destinations');
      menu.value = '${mode}';
      menu.dispatchEvent(new Event('change'));
    })()`);
  };
  await sleep(900);
  await host.shot('title');
  await enter(host, 'startGame', 'HostAlpha');
  await inStage(host, 14, 1);
  await host.shot('host-in-room');
  await host.evalVal("document.getElementById('invite').click()");
  for (let i=0;i<50 && !await host.evalVal("document.querySelector('#roomDialog').open");i++) await sleep(200);
  const code = await host.evalVal("document.getElementById('roomCode').value");
  await host.evalVal("document.getElementById('roomNo').click()");
  if (!/^[\w-]{12}$/.test(code)) throw new Error('No room key');
  const channel = await host.evalVal("document.querySelector('#invite').dataset.channel");
  await enter(guest, 'joinGame', 'GuestBeta');
  for (let i=0; i<50; i++) {
    if (await guest.evalVal("document.getElementById('roomDialog').open")) break;
    await sleep(200);
  }
  if (!await guest.evalVal(`(() => {
    const list = document.querySelector('#channels');
    list.value = ${JSON.stringify(channel)};
    if (list.hidden || !list.selectedOptions[0]?.text.includes('HostAlpha')) return false;
    document.getElementById('roomCode').value = ${JSON.stringify(code)};
    document.getElementById('roomYes').click();
    return true;
  })()`)) throw Error('Host unavailable in channel list');
  const both = async mode => {
    await Promise.all([host, guest].map(c => inStage(c, mode, 2)));
    await host.shot('host-' + mode);
    await guest.shot('guest-' + mode);
    console.log('[check] PASS mode=' + mode + ' players=2 in both browsers');
  };
  await both(14);
  if (process.argv.includes('--chat')) {
    await host.evalVal(`(() => {
      const input = document.getElementById('chatInput');
      input.value = 'สวัสดีเพื่อน!';
      document.getElementById('chatForm').dispatchEvent(new Event('submit', { cancelable: true }));
    })()`);
    await sleep(2200);
    const guestFeed = await guest.evalVal("document.getElementById('chatFeed').textContent");
    if (!guestFeed || !guestFeed.includes('สวัสดีเพื่อน!'))
      throw new Error('Guest did not receive chat message: ' + guestFeed);
    // Test all 8 emotes + mute/unmute toggle + Room Badge state.
    for (let emo = 1; emo <= 8; emo++) {
      await host.evalVal(`(() => {
        document.getElementById('btnEmote').click();
        document.querySelector('#emoteMenu [data-emo="${emo}"]').click();
      })()`);
      await sleep(350);
    }
    const audioTest = await host.evalVal(`(() => {
      const btn = document.getElementById('btnMute');
      btn.click();
      const on = GA2.getAudioState();
      btn.click();
      const off = GA2.getAudioState();
      return { on, off, badgeHidden: document.getElementById('roomBadge').hidden, badgeTitle: document.getElementById('rbTitle').textContent };
    })()`);
    if (!audioTest.on.muted || !audioTest.on.bgmMuted || audioTest.on.gain !== 0)
      throw new Error('Mute failed: ' + JSON.stringify(audioTest));
    if (audioTest.off.muted || audioTest.off.bgmMuted || audioTest.off.gain <= 0)
      throw new Error('Unmute failed: ' + JSON.stringify(audioTest));
    if (audioTest.badgeHidden || !audioTest.badgeTitle.includes('HostAlpha'))
      throw new Error('Room badge missing: ' + JSON.stringify(audioTest));
    await host.shot('host-chat');
    await guest.shot('guest-chat');
    console.log('[check] PASS Thai chat, 8 emotes, mute/unmute and Room Badge:', audioTest.badgeTitle);
  }
  const skinIdx = process.argv.indexOf('--skin');
  if (skinIdx > 0 && process.argv[skinIdx + 1]) {
    const b64 = fs.readFileSync(process.argv[skinIdx + 1]).toString('base64');
    await host.evalVal(`(() => {
      const bin = atob(${JSON.stringify(b64)});
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      const dt = new DataTransfer();
      dt.items.add(new File([bytes], 'Tom_Cat.skin2'));
      const input = document.getElementById('skinFile');
      input.files = dt.files;
      input.dispatchEvent(new Event('change'));
    })()`);
    await sleep(4500);
    await host.shot('host-skin');
    await guest.shot('guest-sees-skin');
    console.log('[check] imported .skin2 and captured host + guest views');
  }
  if (process.argv.includes('--equip')) {
    await travel(host, 100);
    await sleep(3500);
    await host.shot('equip');
    // Click STYLE slot, pick a different class from the unlocked list, then close Player Equipment.
    await host.clickCanvas(705, 232);
    await sleep(1800);
    await host.shot('equip-styles');
    await host.clickCanvas(650, 252);
    await sleep(1000);
    await host.clickCanvas(785, 225);
    await sleep(1200);
    await host.clickCanvas(580, 260);
    await sleep(1000);
    await host.clickCanvas(1115, 340);
    await sleep(3000);
    await host.shot('host-after-equip');
    await guest.shot('guest-sees-equip');
    console.log('[check] captured equip panel, style picker and synced result');
  }
  if (process.argv.includes('--tournament')) {
    await travel(host,2);
    await inStage(host,2,1);
    await travel(guest,2);
    await both(2);
    if (process.argv.includes('--ready')) {
      await guest.clickCanvas(683,24);
      await sleep(1000);
      await host.clickCanvas(683,24);
      await sleep(5500);
      await host.shot('after-ready');
      await both(1);
      await guest.holdKey('ArrowRight',39,900);
      await guest.holdKey('c',67,150);
      await sleep(2000);
      await guest.shot('tournament-play');
    }
  }
  if (MOVE_TEST) {
    await Promise.all([host,guest].map(c => travel(c,4)));
    await both(4);
    await Promise.all([host,guest].map(c => c.clickCanvas(470,499)));
    const spawned = await Promise.all([host, guest].map(async c => {
      for (let attempt=0; attempt<40; attempt++) {
        await sleep(750);
        if (await c.evalVal("document.getElementById('destinations').dataset.alive === '2'")) return true;
      }
      return false;
    }));
    if (!spawned.every(Boolean)) throw new Error('Players did not spawn');
    console.log('[check] PASS both players alive on the field');
    await sleep(2400);
    await host.shot('street-fight');
    await guest.holdKey('ArrowRight',39,900);
    await guest.holdKey('c',67,150);
    await sleep(400);
    await guest.shot('guest-move');
    for (const c of [host,guest]) {
      const [fps,error] = await c.evalVal("[document.getElementById('fps').textContent,GA2.getGL().gl.getError()]");
      console.log('[check]',c.name,fps,'GL',error);
      if (error || !parseInt(fps)) throw Error('Frame presentation failed');
    }
  }
  if (process.argv.includes('--market')) {
    await Promise.all([host,guest].map(c => travel(c,11)));
    await both(11);
  }
  if (process.argv.includes('--panels')) {
    await travel(host,103);
    await sleep(3200);
    await host.shot('quest');
    await Promise.all([travel(host,101), travel(guest,207)]);
    await sleep(20000);
    await host.shot('shop');
    await guest.shot('gacha');
    console.log('[check] captured quests, shop and gacha for visual review');
  }
  for (const client of [host, guest]) {
    if (!client.lines.some(l => l.includes('[audio] playing') && (l.includes('/game/music/') || l.includes('/ga2/music/'))))
      throw new Error(client.name + ' no music playback');
    if (client.lines.some(l => /Exception|Error:|timeout\.\.\.\.|Voice decode failed|\[font\] fetch failed|\[log\.error\]/.test(l)))
      throw new Error(client.name + ' reported a runtime or resource error');
  }
}

try {
  console.log('[driver] waiting for both browsers to reach character select...');
  await Promise.all([host.waitStatus('ready', 300), guest.waitStatus('ready', 300)]);
  console.log('[driver] both ready!');
  const renderer = await host.evalVal("(() => { const g = GA2.getGL()?.gl; if (!g) return 'none'; const ext = g.getExtension('WEBGL_debug_renderer_info'); return ext ? g.getParameter(ext.UNMASKED_RENDERER_WEBGL) : g.getParameter(g.RENDERER); })()");
  console.log('[driver] WebGL renderer:', renderer);

  await checkGetFlix();
  console.log('[check] PASS audio playback and GetFlix2 browser flow');
} catch (e) {
  await Promise.all([host.shot('host-error'),guest.shot('guest-error')]);
  throw e;
} finally {
  host.close();
  guest.close();
}



