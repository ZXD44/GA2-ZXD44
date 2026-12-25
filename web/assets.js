import { GAME_BASE_URL } from './config.js';

// CheerpJ fetches partial archives (HTTP 206). CacheStorage rejects 206, and
// service workers are unavailable on plain HTTP LAN addresses. Store only
// exact reads of versioned game files, independently of the JVM's save volume.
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
