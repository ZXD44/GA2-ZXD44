import { GAME_BASE_URL } from './config.js';

const MAX_RAM_BYTES = 32 * 1024 * 1024;

// CheerpJ fetches partial archives (HTTP 206). CacheStorage rejects 206, and
// service workers are unavailable on plain HTTP LAN addresses. Store exact
// reads of versioned game files in a 32 MB RAM LRU + IndexedDB with inflight
// deduplication, independently of the JVM's save volume.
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
  let ramBytes = 0;
  const ramGet = (key, version) => {
    const entry = ram.get(key);
    if (!entry) return null;
    if (entry.version !== version) {
      ramBytes -= entry.bytes.byteLength;
      ram.delete(key);
      return null;
    }
    ram.delete(key);
    ram.set(key, entry);
    return entry;
  };
  const ramSet = (key, entry) => {
    const size = entry.bytes?.byteLength || 0;
    if (size <= 0 || size > MAX_RAM_BYTES) return;
    if (ram.has(key)) {
      ramBytes -= ram.get(key).bytes.byteLength;
      ram.delete(key);
    }
    while (ramBytes + size > MAX_RAM_BYTES && ram.size > 0) {
      const oldest = ram.keys().next().value;
      ramBytes -= ram.get(oldest).bytes.byteLength;
      ram.delete(oldest);
    }
    ram.set(key, entry);
    ramBytes += size;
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
    window.fetch = async (input,options) => {
      const url = new URL(input instanceof Request ? input.url : input, location.href);
      const pathKey = canonicalPath(url);
      const version = pathKey && versions[pathKey];
      if (!version || url.search) return network(rewrite(input),options);
      const request = new Request(rewrite(input),options);
      if (request.method !== 'GET' || request.signal.aborted) return network(request);
      const key = pathKey + '|' + (request.headers.get('Range') || '');
      const hot = ramGet(key, version);
      if (hot) {
        stats.hits++;
        stats.savedBytes += hot.bytes.byteLength;
        return new Response(hot.bytes, hot.init);
      }
      let cached;
      try { cached = await result(db.transaction('files').objectStore('files').get(key)); }
      catch { return network(request); }
      if (cached?.version === version && cached.bytes) {
        ramSet(key, cached);
        stats.hits++;
        stats.savedBytes += cached.bytes.byteLength;
        return new Response(cached.bytes, cached.init);
      }
      if (inflight.has(key)) {
        const shared = await inflight.get(key);
        if (shared) {
          stats.hits++;
          stats.savedBytes += shared.bytes.byteLength;
          return new Response(shared.bytes, shared.init);
        }
        return network(request);
      }
      let resolveInflight;
      inflight.set(key, new Promise(r => { resolveInflight = r; }));
      try {
        const response = await network(request);
        if (response.status !== 200 && response.status !== 206) {
          resolveInflight(null);
          return response;
        }
        const length = Number(response.headers.get('content-length'));
        if (length > 0) stats.downloaded += length;
        if (length > 0 && length <= MAX_RAM_BYTES) {
          const init = {status:response.status, statusText:response.statusText, headers:[...response.headers]};
          const bytes = await response.arrayBuffer();
          if (bytes.byteLength === length) {
            const entry = { version, bytes, init };
            ramSet(key, entry);
            if (writable) {
              try {
                const tx = db.transaction('files','readwrite');
                tx.onabort = () => { writable = false; };
                tx.onerror = () => { writable = false; };
                tx.objectStore('files').put(entry, key);
              } catch { writable = false; }
            }
            resolveInflight(entry);
            return new Response(bytes, init);
          }
          resolveInflight(null);
          return new Response(bytes, init);
        }
        resolveInflight(null);
        return response;
      } catch (e) {
        resolveInflight(null);
        throw e;
      } finally {
        inflight.delete(key);
      }
    };
  } catch (e) {
    console.warn('[web] Game cache unavailable',e);
  }
  return stats;
}
