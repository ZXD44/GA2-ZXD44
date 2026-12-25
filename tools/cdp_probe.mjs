// CDP probe: run the GA2-ZXD44 page in headless Chrome, capture console/errors live,
// wait for the JVM to finish (status text "exit ...") or detect a hung page, save summary.
//
// usage: node tools/cdp_probe.mjs [url] [waitSec] [outDir] [--check]
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';

const URL_ = process.argv[2] || 'http://127.0.0.1:8777/';
const WAIT_SEC = parseInt(process.argv[3] || '120', 10);
const OUT = path.resolve(process.argv[4] || '.build/cdp');
const CHROME = process.env.CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PORT = Number(process.env.CDP_PORT || 9333);
const replay = process.argv.includes('--replay');
const enter = process.argv.includes('--enter');
const mobile = process.argv.includes('--mobile');
const check = replay || process.argv.includes('--check');
fs.mkdirSync(OUT, { recursive: true });
const evlog = fs.createWriteStream(path.join(OUT, 'events.log'), { flags: 'w' });
function emit(line) {
  const s = new Date().toISOString().slice(11, 19) + ' ' + line;
  console.log(s);
  evlog.write(s + '\n');
}

const profile = path.join(os.tmpdir(), 'ga2e2e_' + Date.now());
const chrome = spawn(CHROME, [
  '--headless=new', ...(process.argv.includes('--gpu') ? [] : ['--disable-gpu', '--enable-unsafe-swiftshader']),
  '--no-first-run', '--no-default-browser-check', '--mute-audio',
  `--remote-debugging-port=${PORT}`, `--user-data-dir=${profile}`,
  '--window-size=1280,760', 'about:blank',
], { stdio: 'ignore' });

const sleep = ms => new Promise(r => setTimeout(r, ms));
async function getJSON(u) { const r = await fetch(u); return r.json(); }

async function findTarget() {
  for (let i = 0; i < 150; i++) {
    try {
      const list = await getJSON(`http://127.0.0.1:${PORT}/json/list`);
      const page = list.find(t => t.type === 'page');
      if (page) return page;
    } catch {}
    await sleep(200);
  }
  throw new Error('chrome devtools not reachable');
}

const target = await findTarget();
const ws = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });

let nextId = 1;
const pending = new Map();
const events = [];
ws.onmessage = ev => {
  const m = JSON.parse(ev.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); return; }
  if (m.method) { events.push(m); handleEvent(m); }
};
function handleEvent(e) {
  if (e.method === 'Runtime.consoleAPICalled') {
    const type = e.params.type;
    const text = e.params.args.map(a => a.value !== undefined ? (typeof a.value === 'string' ? a.value : JSON.stringify(a.value)) : (a.description || a.unserializableValue || a.type)).join(' ');
    emit(`[console.${type}] ${text.slice(0, 3000)}`);
  } else if (e.method === 'Runtime.exceptionThrown') {
    const ex = e.params.exceptionDetails;
    emit(`[exception] ${ex.text} ${ex.exception?.description || ''}`.slice(0, 3000));
  } else if (e.method === 'Log.entryAdded') {
    const en = e.params.entry;
    emit(`[log.${en.level}] ${en.text}`.slice(0, 1500));
  } else if (e.method === 'Network.responseReceived') {
    const r = e.params.response;
    if (r.status >= 400) emit(`[http ${r.status}] ${r.url}`);
  } else if (e.method === 'Network.loadingFailed') {
    emit(`[netfail] ${e.params.errorText} ${e.params.requestId}`);
  }
}
function send(method, params = {}, timeoutMs = 8000) {
  const id = nextId++;
  return new Promise(res => {
    const t = setTimeout(() => { if (pending.has(id)) { pending.delete(id); res({ __timeout: true }); } }, timeoutMs);
    pending.set(id, m => { clearTimeout(t); res(m); });
    try { ws.send(JSON.stringify({ id, method, params })); } catch (e) { clearTimeout(t); pending.delete(id); res({ __error: e.message }); }
  });
}

await send('Runtime.enable');
await send('Log.enable');
await send('Page.enable');
await send('Network.enable');
if (mobile) {
  await send('Emulation.setDeviceMetricsOverride', { width:844, height:390, deviceScaleFactor:1, mobile:true });
  await send('Emulation.setTouchEmulationEnabled', { enabled:true, maxTouchPoints:5 });
}
emit(`[probe] navigating ${URL_}`);
await send('Page.navigate', { url: URL_ });

let lastStatus = '';
let firstLoad;
const t0 = Date.now();
let stuck = 0, hung = false;
while ((Date.now() - t0) / 1000 < WAIT_SEC) {
  await sleep(2000);
  const r = await send('Runtime.evaluate', { expression: "document.getElementById('status')?.textContent || ''", returnByValue: true }, 6000);
  if (r.__timeout || r.__error) {
    stuck++;
    emit(`[probe] evaluate timeout #${stuck}`);
    if (stuck >= 3) { hung = true; emit('[probe] page appears hung/busy (main thread blocked)'); break; }
    continue;
  }
  stuck = 0;
  const st = r?.result?.result?.value || '';
  if (st !== lastStatus) { lastStatus = st; emit(`[status] ${st}`); }
  if (st === 'ready' && replay && !firstLoad) {
    const before = await send('Runtime.evaluate',{expression:'window.GA2.assets', returnByValue:true});
    firstLoad = before.result.result.value;
    await send('Page.reload');
    lastStatus = '';
    continue;
  }
  if (st === 'ready' && (check || enter)) break;
  if (st.startsWith('exit') || st === 'fatal' || st.startsWith('error')) break;
}

if (hung) {
  try {
    await send('Debugger.enable', {}, 5000);
    const before = events.length;
    await send('Debugger.pause', {}, 5000);
    const t1 = Date.now();
    let paused = null;
    while (Date.now() - t1 < 8000) {
      await sleep(200);
      paused = events.slice(before).find(e => e.method === 'Debugger.paused');
      if (paused) break;
    }
    if (paused) {
      const cf = paused.params.callFrames || [];
      emit('[pause] frames=' + cf.length);
      for (let i = 0; i < Math.min(cf.length, 48); i++) {
        const f = cf[i];
        emit('[pause] #' + i + ' ' + (f.functionName || '(anon)') + ' @ ' + (f.url || '') + ':' + (f.location ? f.location.lineNumber : '?'));
      }
      await send('Debugger.resume', {}, 3000);
    } else {
      emit('[pause] no Debugger.paused event (main thread may be in wasm/compiled code)');
    }
  } catch (e) { emit('[pause] err ' + e.message); }
}

let failed = false;
if (enter) {
  const account = process.argv.includes('--account');
  if (account) {
    const auth = await send('Runtime.evaluate',{awaitPromise:true,expression:`(async()=>{
      const {signIn}=await import('./profile.js');
      await signIn('HostAlpha','test-account-01',true);
      document.querySelector('#account').value='login';
      document.querySelector('#account').dispatchEvent(new Event('change'));
      document.querySelector('#secret').value='test-account-01';
    })()`});
    if(auth.result?.exceptionDetails) throw Error('registration failed');
  }
  await sleep(700);
  const title = await send('Page.captureScreenshot', {format:'png'});
  if (title.result?.data) fs.writeFileSync(path.join(OUT, 'title.png'), Buffer.from(title.result.data, 'base64'));
  const response = await send('Runtime.evaluate', {returnByValue:true, userGesture:true, expression:`(() => {
    const form = document.getElementById('character');
    if (form.hidden || document.getElementById('loading').hidden === false) return false;
    document.getElementById('playerName').value = 'HostAlpha';
    const button = document.getElementById('startGame');
    if (${mobile}) {
      const rect = button.getBoundingClientRect();
      return {x:rect.left + rect.width/2, y:rect.top + rect.height/2};
    }
    button.click();
    return form.hidden || ${account};
  })()`});
  const result = response.result?.result?.value;
  failed = mobile ? !(result?.x > 0 && result.x < 844 && result.y > 0 && result.y < 390) : result !== true;
  if (mobile && !failed) {
    await send('Input.dispatchTouchEvent', {type:'touchStart', touchPoints:[result]});
    await sleep(100);
    await send('Input.dispatchTouchEvent', {type:'touchEnd', touchPoints:[]});
  }
  let ready = false;
  while (!failed && (Date.now()-t0)/1000 < WAIT_SEC) {
    const state = await send('Runtime.evaluate', {returnByValue:true, expression:`[
      !document.getElementById('invite').hidden, document.getElementById('roomDialog').open,
      document.getElementById('log').textContent.includes('GAME_READY mode=14')
    ]`});
    const [invite, error, room] = state.result?.result?.value || [];
    if (invite && room) { ready = true; break; }
    if (error || events.some(e => e.params?.args?.some(a => /TCPConnection.addData\(\) caused|disconencted/.test(String(a.value))))) break;
    await sleep(1000);
  }
  await sleep(3500);
  if (mobile && ready) {
    const pad = await send('Runtime.evaluate',{returnByValue:true,expression:`(() => {
      const button = document.querySelector('#controls [data-key="39"]');
      const rect = button.getBoundingClientRect();
      const x = rect.x + rect.width / 2, y = rect.y + rect.height / 2;
      return document.elementFromPoint(x,y) === button ? {x,y} : null;
    })()`});
    const key = pad.result?.result?.value;
    failed ||= !key;
    if (key) {
      await send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[key]});
      await sleep(750);
      await send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});
      await sleep(600);
      emit('[check] touch right dispatched');
    }
  }
  failed ||= !ready || events.some(e => e.params?.args?.some(a => /Exception|Error:|disconencted/.test(String(a.value))));
  emit('[check] GetFlix2 My Room ' + (failed ? 'FAIL' : 'PASS'));
}
if (check) {
  const test = await send('Runtime.evaluate',{awaitPromise:true, returnByValue:true,expression:`(async()=>{
    const {createGL}=await import('./webgl.js');
    const canvas=document.createElement('canvas');
    canvas.width=canvas.height=64;
    const g=createGL(canvas);
    g.resize();
    const gl=g.gl;
    const dst=document.createElement('canvas').getContext('2d');
    const pixel=()=>{
      dst.drawImage(canvas,0,0);
      return [...dst.getImageData(0,0,1,1).data].join(',');
    };
    gl.clearColor(1,0,0,1);
    gl.clear(gl.COLOR_BUFFER_BIT);
    g.present();
    const a=pixel();
    gl.clearColor(0,1,0,1);
    gl.clear(gl.COLOR_BUFFER_BIT);
    const b=pixel();
    g.present();
    return a==='255,0,0,255' && b===a && pixel()==='0,255,0,255' && !gl.getError();
  })()`});
  const published = test.result?.result?.value === true;
  emit('[check] complete frames only ' + (published ? 'PASS' : 'FAIL'));
  failed ||= !published;
  // A canvas can exist while Java is stuck, or with a 1x1 viewport and a NaN projection.
  const result = await send('Runtime.evaluate', { awaitPromise: true, returnByValue: true, expression: `(async () => {
    const gfx = window.GA2?.getGL();
    if (!gfx) return false;
    const { gl, stats, state } = gfx;
    const draws = stats.draws;
    await new Promise(r => setTimeout(r, 1500));
    const [, , w, h] = gl.getParameter(gl.VIEWPORT);
    return document.getElementById('loading').hidden &&
      document.getElementById('log').textContent.includes('[web] character select') &&
      w === gl.canvas.width && h === gl.canvas.height && w > 1 && h > 1 &&
      state.mvp.every(Number.isFinite) && stats.texUploads > 0 &&
      (stats.draws > draws || (stats.draws > 0 && !document.getElementById('character')?.hidden));
  })()` });
  failed ||= hung || lastStatus !== 'ready' || result.result?.result?.value !== true;
  emit('[check] character select + WebGL ' + (failed ? 'FAIL' : 'PASS'));
  if (replay && !failed) {
    const after = await send('Runtime.evaluate',{expression:'window.GA2.assets', returnByValue:true});
    const cached = after.result.result.value;
    failed = !firstLoad || !cached.hits || cached.downloaded >= firstLoad.downloaded;
    emit('[check] game assets after reload ' + (failed ? 'FAIL' : 'PASS'));
  }
}
const rlog = await send('Runtime.evaluate', { expression: "document.getElementById('log')?.innerText || ''", returnByValue: true }, 5000);
const logText = rlog?.result?.result?.value || '';
try {
  const shot = await send('Page.captureScreenshot', { format: 'png' }, 8000);
  if (shot.result?.data) fs.writeFileSync(path.join(OUT, 'shot.png'), Buffer.from(shot.result.data, 'base64'));
  else emit('[probe] screenshot failed/timeout');
} catch (e) { emit('[probe] shot error ' + e.message); }
try { fs.writeFileSync(path.join(OUT, 'pagelog.txt'), logText); } catch {}
emit(`[probe] done hung=${hung} status="${lastStatus}" events=${events.length}`);
evlog.end();
try { ws.close(); } catch {}
try { chrome.kill(); } catch {}
setTimeout(() => process.exit(failed ? 1 : 0), 500);
