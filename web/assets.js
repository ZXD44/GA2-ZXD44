import { GAME_BASE_URL } from './config.js';

const BLOCK = 2 * 1024 * 1024;
const MAX_RAM_BLOCKS = 24;

// CheerpJ fetches partial archives (HTTP 206). CacheStorage rejects 206, and
// service workers are unavailable on plain HTTP LAN addresses. Coalesce small
// .ga2 range reads into 2 MB aligned blocks in a 48 MB RAM LRU + IndexedDB,
// and store exact reads for other versioned game files.
export async function rememberAssets() {
  const stats = { hits:0, savedBytes:0, downloaded:0 };
  const network = window.fetch.bind(window);
  const remoteBase = new URL(GAME_BASE_URL, location.href);
  const useRemote = remoteBase.origin !== location.origin || remoteBase.pathname !== '/game/';
  const rewrite = input => {
    if (!useRemote) return input;
    const raw = input instanceof Request ? input.url : String(input);
    const url = new URL(raw, location.href);
    if (url.origin !== location.origin || !url.pathname.startsWith('/game/')) return input;
    const target = new URL(url.pathname.slice(6), remoteBase).href + url.search;
    return input instanceof Request ? new Request(target, input) : target;
  };
  const result = request => new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  const ram = new Map();
  const inflight = new Map();
  const ramGet = (key, version) => {
    const entry = ram.get(key);
    if (!entry) return null;
    if (entry.version !== version) { ram.delete(key); return null; }
    ram.delete(key);
    ram.set(key, entry);
    return entry;
  };
  const ramSet = (key, entry) => {
    if (ram.has(key)) ram.delete(key);
    else if (ram.size >= MAX_RAM_BLOCKS) ram.delete(ram.keys().next().value);
    ram.set(key, entry);
  };
  const parseRange = header => {
    const m = header && /^bytes=(\d+)-(\d+)$/.exec(header.trim());
    if (!m) return null;
    const start = Number(m[1]);
    const end = Number(m[2]);
    if (!Number.isSafeInteger(start) || !Number.isSafeInteger(end) || start > end) return null;
    return { start, end };
  };
  const parseContentRange = header => {
    const m = header && /^bytes\s+(\d+)-(\d+)\/(\d+)$/i.exec(header.trim());
    if (!m) return null;
    const start = Number(m[1]);
    const end = Number(m[2]);
    const total = Number(m[3]);
    if (!Number.isSafeInteger(start) || !Number.isSafeInteger(end) || !Number.isSafeInteger(total)) return null;
    if (end < start || total <= 0) return null;
    return { start, end, total };
  };
  const sliceFromBlock = (entry, start, end) => {
    const actualEnd = Math.min(end, entry.total - 1);
    if (start < entry.bStart || start > actualEnd) {
      return new Response(null, {
        status: 416,
        headers: { 'Content-Range': `bytes */${entry.total}`, 'Accept-Ranges': 'bytes' }
      });
    }
    const localStart = start - entry.bStart;
    const localEnd = actualEnd - entry.bStart + 1;
    if (localEnd > entry.bytes.byteLength) return null;
    const slice = entry.bytes.subarray(localStart, localEnd);
    return new Response(slice, {
      status: 206,
      statusText: 'Partial Content',
      headers: {
        'Content-Range': `bytes ${start}-${actualEnd}/${entry.total}`,
        'Content-Length': String(slice.byteLength),
        'Accept-Ranges': 'bytes',
        'Content-Type': 'application/octet-stream'
      }
    });
  };
  try {
    let versions = {};
    try {
      const res = await network('./game-versions.json', {cache:'no-store'});
      if (res.ok) versions = await res.json();
    } catch {}
    const open = indexedDB.open('ga2-game-assets',1);
    open.onupgradeneeded = () => open.result.createObjectStore('files');
    const db = await result(open);
    db.onversionchange = () => db.close();
    let writable = true;
    const canonicalPath = url => {
      if (url.origin === location.origin && url.pathname.startsWith('/game/')) return url.pathname;
      if (useRemote && url.origin === remoteBase.origin && url.pathname.startsWith(remoteBase.pathname)) {
        return '/game/' + url.pathname.slice(remoteBase.pathname.length);
      }
      return null;
    };
    const loadBlock = async (targetUrl, blkKey, bStart, bEnd, version) => {
      const hot = ramGet(blkKey, version);
      if (hot) return { entry: hot, hit: true };
      try {
        const cached = await result(db.transaction('files').objectStore('files').get(blkKey));
        if (cached?.version === version && cached.bytes && cached.total > 0) {
          const bytes = cached.bytes instanceof Uint8Array ? cached.bytes : new Uint8Array(cached.bytes);
          const entry = { version, bStart: cached.bStart ?? bStart, total: cached.total, bytes };
          ramSet(blkKey, entry);
          return { entry, hit: true };
        }
      } catch {}
      let pending = inflight.get(blkKey);
      if (pending) {
        const entry = await pending;
        return { entry, hit: Boolean(entry) };
      }
      pending = (async () => {
        try {
          const res = await network(targetUrl, { method: 'GET', headers: { Range: `bytes=${bStart}-${bEnd}` } });
          if (res.status !== 206) return null;
          const cr = parseContentRange(res.headers.get('content-range'));
          if (!cr || cr.start !== bStart) return null;
          const buf = await res.arrayBuffer();
          if (buf.byteLength !== cr.end - cr.start + 1) return null;
          const bytes = new Uint8Array(buf);
          stats.downloaded += bytes.byteLength;
          const entry = { version, bStart, total: cr.total, bytes };
          ramSet(blkKey, entry);
          if (writable) {
            try {
              const tx = db.transaction('files','readwrite');
              tx.onabort = () => { writable = false; };
              tx.onerror = () => { writable = false; };
              tx.objectStore('files').put({ version, bStart, total: cr.total, bytes }, blkKey);
            } catch { writable = false; }
          }
          return entry;
        } catch {
          return null;
        } finally {
          inflight.delete(blkKey);
        }
      })();
      inflight.set(blkKey, pending);
      const entry = await pending;
      return { entry, hit: false };
    };
    window.fetch = async (input,options) => {
      const url = new URL(input instanceof Request ? input.url : input, location.href);
      const pathKey = canonicalPath(url);
      const version = pathKey && versions[pathKey];
      if (!version || url.search) return network(rewrite(input),options);
      const request = new Request(rewrite(input),options);
      if (request.method !== 'GET' || request.signal.aborted) return network(request);
      const rangeHeader = request.headers.get('Range') || '';
      if (pathKey.endsWith('.ga2')) {
        const range = parseRange(rangeHeader);
        if (range && Math.floor(range.start / BLOCK) === Math.floor(range.end / BLOCK)) {
          const bStart = Math.floor(range.start / BLOCK) * BLOCK;
          const bEnd = bStart + BLOCK - 1;
          const blkKey = `${pathKey}@b${bStart}-${bEnd}`;
          const { entry, hit } = await loadBlock(request.url, blkKey, bStart, bEnd, version);
          if (entry) {
            const sliced = sliceFromBlock(entry, range.start, range.end);
            if (sliced) {
              if (hit && sliced.status === 206) {
                stats.hits++;
                stats.savedBytes += Number(sliced.headers.get('Content-Length')) || 0;
              }
              return sliced;
            }
          }
        }
      }
      const key = pathKey + '|' + rangeHeader;
      let cached;
      try { cached = await result(db.transaction('files').objectStore('files').get(key)); }
      catch { return network(request); }
      if (cached?.version === version) {
        stats.hits++;
        stats.savedBytes += cached.bytes.byteLength;
        return new Response(cached.bytes, cached.init);
      }
      const response = await network(request);
      if (response.status !== 200 && response.status !== 206) return response;
      const length = Number(response.headers.get('content-length'));
      stats.downloaded += length;
      if (writable && length > 0 && length <= 32 * 1024 * 1024) {
        const init = {status:response.status, statusText:response.statusText, headers:[...response.headers]};
        response.clone().arrayBuffer().then(bytes => {
          if (bytes.byteLength !== length || !writable) return;
          const tx = db.transaction('files','readwrite');
          tx.onabort = () => { writable = false; };
          tx.objectStore('files').put({version,bytes,init}, key);
        }).catch(() => { writable = false; });
      }
      return response;
    };
  } catch (e) {
    console.warn('[web] Game cache unavailable',e);
  }
  return stats;
}
