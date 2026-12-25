// GA2-ZXD44 static server for CheerpJ:
//  - HTTP Range for files (CheerpJ reads the virtual /app filesystem with Range)
//  - directory stat: requesting a directory without trailing slash -> 301 to slash
//  - directory listing: GET <dir>/index.list -> newline separated names (or listing text)
//
// usage: node server/server.mjs [--web <web dir>] [--port 8777]
import http from 'node:http';
import { serveRooms, localClient } from './rooms.mjs';
import fs from 'node:fs';
import fsp from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);
function arg(name, def) { const i = args.indexOf(name); return i >= 0 ? args[i + 1] : def; }
const WEB_DIR = path.resolve(arg('--web', path.join(__dirname, '..', 'web')));
const PORT = parseInt(arg('--port', process.env.PORT || '8777'), 10);

// CheerpJ reads only parts of the large game archives. Recheck versions once
// per launch so an updated file invalidates just its own cached byte ranges.
function gameVersions(dir, prefix = '/game/') {
  const versions = {};
  for (const entry of fs.readdirSync(dir, {withFileTypes:true})) {
    const file = path.join(dir,entry.name), key = prefix + encodeURIComponent(entry.name);
    if (entry.isDirectory()) Object.assign(versions, gameVersions(file,key+'/'));
    else if (entry.isFile()) {
      const stat = fs.statSync(file);
      versions[key] = stat.size + '-' + stat.mtimeMs;
    }
  }
  return versions;
}

function safeJoin(root, urlPath) {
  const p = path.join(root, urlPath);
  if (p !== root && !p.startsWith(root + path.sep)) return null;
  return p;
}

function listing(dir) {
  try {
    const names = fs.readdirSync(dir).filter(n => n !== 'index.list').sort();
    return names.join('\n') + (names.length ? '\n' : '');
  } catch { return ''; }
}

function rangeSlice(req, bytes) {
  const r = req.headers.range;
  const len = bytes.length;
  if (!r) return null;
  const m = /^bytes=(\d*)-(\d*)$/.exec(r);
  if (!m) return null;
  let start, end;
  if (m[1] === '') { const n = parseInt(m[2] || '0', 10); start = Math.max(0, len - n); end = len - 1; }
  else { start = parseInt(m[1], 10); end = m[2] === '' ? len - 1 : Math.min(len - 1, parseInt(m[2], 10)); }
  if (isNaN(start) || start > end || start >= len) return { start: 0, end: -1 };
  return { start, end };
}

function sendText(req, res, body, status = 200) {
  const bytes = Buffer.from(body, 'utf8');
  const rg = rangeSlice(req, bytes);
  if (rg) {
    if (rg.end < rg.start) { res.writeHead(416, { 'Content-Range': `bytes */${bytes.length}` }); res.end(); return; }
    const slice = bytes.subarray(rg.start, rg.end + 1);
    res.writeHead(206, {
      'Content-Type': 'text/plain; charset=utf-8', 'Accept-Ranges': 'bytes',
      'Content-Range': `bytes ${rg.start}-${rg.end}/${bytes.length}`, 'Content-Length': slice.length,
      'Cache-Control': 'no-store',
    });
    res.end(slice); return;
  }
  res.writeHead(status, { 'Content-Type': 'text/plain; charset=utf-8', 'Accept-Ranges': 'bytes', 'Content-Length': bytes.length, 'Cache-Control': 'no-store' });
  res.end(bytes);
}

function sendFile(req, res, file, stat) {
  const mime = file.endsWith('.html') ? 'text/html; charset=utf-8'
    : file.endsWith('.css') ? 'text/css; charset=utf-8'
    : file.endsWith('.png') ? 'image/png'
    : file.endsWith('.ttf') ? 'font/ttf'
    : file.endsWith('.ogg') ? 'audio/ogg'
    : file.endsWith('.js') || file.endsWith('.mjs') ? 'text/javascript; charset=utf-8'
    : file.endsWith('.json') ? 'application/json; charset=utf-8'
    : 'application/octet-stream';
  const range = req.headers.range;
  if (range) {
    const m = /^bytes=(\d*)-(\d*)$/.exec(range);
    if (m) {
      let start, end;
      if (m[1] === '') { const n = parseInt(m[2] || '0', 10); start = Math.max(0, stat.size - n); end = stat.size - 1; }
      else { start = parseInt(m[1], 10); end = m[2] === '' ? stat.size - 1 : Math.min(stat.size - 1, parseInt(m[2], 10)); }
      if (isNaN(start) || start > end || start >= stat.size) {
        res.writeHead(416, { 'Content-Range': `bytes */${stat.size}` }); res.end(); return;
      }
      res.writeHead(206, {
        'Content-Type': mime, 'Accept-Ranges': 'bytes', 'Content-Length': end - start + 1,
        'Content-Range': `bytes ${start}-${end}/${stat.size}`, 'Cache-Control': 'no-store',
      });
      fs.createReadStream(file, { start, end }).pipe(res);
      return;
    }
  }
  res.writeHead(200, { 'Content-Type': mime, 'Accept-Ranges': 'bytes', 'Content-Length': stat.size, 'Cache-Control': 'no-store' });
  if (req.method === 'HEAD') { res.end(); return; }
  fs.createReadStream(file).pipe(res);
}

const server = http.createServer(async (req, res) => {
  if (!localClient(req.socket)) { res.writeHead(403); res.end(); return; }
  const t0 = Date.now();
  res.on('finish', () => { if (process.env.REQUEST_LOG !== '0') console.log(`${new Date().toISOString().slice(11, 23)} ${req.method} ${req.url} -> ${res.statusCode} (${Date.now() - t0}ms)`); });
  try {
    const url = new URL(req.url, 'http://x');
    let urlPath = decodeURIComponent(url.pathname);
    if (urlPath === '/game-versions.json') {
      res.writeHead(200, {'Content-Type':'application/json','Cache-Control':'no-store'});
      res.end(JSON.stringify(gameVersions(path.join(WEB_DIR,'game'))));
      return;
    }
    if (urlPath === '/__log') { res.writeHead(204); res.end(); return; }
    const target = safeJoin(WEB_DIR, urlPath);
    if (!target) { res.writeHead(403); res.end('forbidden'); return; }
    // virtual directory listing file expected by CheerpJ: <dir>/index.list
    if (urlPath.endsWith('/index.list')) {
      const dir = path.dirname(target);
      let isDir = false;
      try { isDir = (await fsp.stat(dir)).isDirectory(); } catch {}
      if (isDir) return sendText(req, res, listing(dir));
      sendText(req, res, '', 404); return;
    }
    let st;
    try { st = await fsp.stat(target); } catch { res.writeHead(404); res.end('not found'); return; }

    if (st.isDirectory()) {
      if (!urlPath.endsWith('/')) {
        res.writeHead(301, { Location: urlPath + '/' + url.search }); res.end(); return;
      }
      const idx = path.join(target, 'index.html');
      try {
        const ist = await fsp.stat(idx);
        if (ist.isFile() && !req.headers.range) { sendFile(req, res, idx, ist); return; }
      } catch {}
      return sendText(req, res, listing(target));
    }
    sendFile(req, res, target, st);
  } catch (e) {
    res.writeHead(500); res.end('error: ' + e.message);
  }
});
serveRooms(server);
server.listen(PORT, '0.0.0.0', () => {
  console.log(`GA2-ZXD44 static server: http://localhost:${PORT}/  (web dir: ${WEB_DIR})`);
});
