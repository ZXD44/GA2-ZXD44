// Canvas2D glyph backend for kotori.gfx.font.FontWeb (replaces the GDI native rasterizer).
// Provides measureText/fillText based metrics + alpha bitmaps for the game's bitmap fonts.

export function createFonts(basePath = './game/') {
  const state = new Map();       // ref -> {family, altFamily, size, flags}
  const alias = new Map();       // normalized name -> css family
  const loaded = [];             // css family names in load order
  const pending = new Map();     // normalized file name -> Promise
  let seq = 0;
  let nextRef = 1;

  const mcanvas = document.createElement('canvas');
  const mctx = mcanvas.getContext('2d', { willReadFrequently: true });
  const gcanvas = document.createElement('canvas');
  const gctx = gcanvas.getContext('2d', { willReadFrequently: true });

  const norm = s => String(s || '').toLowerCase().replace(/[^a-z0-9+]/g, '');

  function readTtfNames(buf) {
    try {
      const dv = new DataView(buf);
      if (buf.byteLength < 12) return [];
      const numTables = dv.getUint16(4);
      let nameOff = 0;
      for (let i = 0; i < numTables; i++) {
        const o = 12 + i * 16;
        if (o + 16 > buf.byteLength) break;
        const tag = String.fromCharCode(dv.getUint8(o), dv.getUint8(o + 1), dv.getUint8(o + 2), dv.getUint8(o + 3));
        if (tag === 'name') { nameOff = dv.getUint32(o + 8); break; }
      }
      if (!nameOff || nameOff + 6 > buf.byteLength) return [];
      const count = dv.getUint16(nameOff + 2);
      const strOff = nameOff + dv.getUint16(nameOff + 4);
      const names = new Set();
      for (let i = 0; i < count; i++) {
        const r = nameOff + 6 + i * 12;
        if (r + 12 > buf.byteLength) break;
        const platform = dv.getUint16(r), nameId = dv.getUint16(r + 6), len = dv.getUint16(r + 8), off = dv.getUint16(r + 10);
        if (!(nameId === 1 || nameId === 4 || nameId === 6 || nameId === 16)) continue;
        let s = '';
        if (platform === 3 || platform === 0) {
          for (let k = 0; k + 1 < len; k += 2) s += String.fromCharCode(dv.getUint16(strOff + off + k));
        } else if (platform === 1) {
          for (let k = 0; k < len; k++) s += String.fromCharCode(dv.getUint8(strOff + off + k));
        }
        s = s.replace(/\0/g, '').trim();
        if (s) names.add(s);
      }
      return [...names];
    } catch (e) { return []; }
  }

  async function loadFont(file) {
    const key = norm(file);
    if (pending.has(key)) return pending.get(key);
    const p = (async () => {
      try {
        const res = await fetch(basePath + file);
        if (!res.ok) { console.warn('[font] fetch failed', file, res.status); return; }
        const buf = await res.arrayBuffer();
        const family = 'GA2F' + (seq++);
        const face = new FontFace(family, buf);
        await face.load();
        document.fonts.add(face);
        loaded.push(family);
        const names = readTtfNames(buf);
        const keys = new Set(names.map(norm));
        keys.add(norm(file.split('/').pop().replace(/\.[a-z0-9]+$/i, '')));
        for (const k of keys) if (k) alias.set(k, family);
        console.log('[font] loaded ' + file + ' as ' + family + ' names: ' + names.join(' | '));
      } catch (e) {
        console.warn('[font] load failed', file, e && e.message);
      }
    })();
    pending.set(key, p);
    return p;
  }

  async function preload() {
    const files = ['bin/msyh.ttf', 'bin/msyhbd.ttf', 'bin/mingliu.ttc'];
    await Promise.all(files.map(loadFont));
    console.log('[font] preload done, loaded=' + loaded.length + ', aliases=' + alias.size);
  }

  function resolveFamily(name) {
    const k = norm(name);
    if (alias.has(k)) return alias.get(k);
    for (const [k2, fam] of alias) {
      if (k2 && k && (k2.includes(k) || k.includes(k2))) return fam;
    }
    return alias.get('msyh') || loaded[0] || 'sans-serif';
  }

  function cssFont(s) {
    const bold = (s.flags & 1) ? 'bold ' : '';
    const alt = s.altFamily && s.altFamily !== s.family ? `, "${s.altFamily}"` : '';
    return `${bold}${s.size}px "${s.family}"${alt}, sans-serif`;
  }

  function activateFont(file) {
    const key = norm(String(file).split('/').pop());
    // The bundled YaHei face supports synthetic bold via cssFont().
    if (key === 'msyhbdttf' && alias.has('msyh')) {
      alias.set('msyhbd', alias.get('msyh'));
      return 1;
    }
    // Some KWT layouts request optional desktop fonts. Use the packaged fallback.
    return loaded.length ? 1 : 0;
  }

  function init(fontname, size, flags) {
    const ref = nextRef++;
    const family = resolveFamily(fontname);
    state.set(ref, { family, altFamily: null, size: size | 0, flags: flags | 0, fontname });
    return ref;
  }

  function setAltFont(ref, fontname, size, flags, xoffs, yoffs) {
    const s = state.get(ref);
    if (s) s.altFamily = resolveFamily(fontname);
  }

  function lineMetrics(ref, out) {
    const s = state.get(ref);
    if (!s) return;
    mctx.font = cssFont(s);
    const m = mctx.measureText('Hg\u3042');
    let asc = m.fontBoundingBoxAscent, desc = m.fontBoundingBoxDescent;
    if (asc === undefined || desc === undefined || !isFinite(asc) || !isFinite(desc) || asc <= 0) {
      asc = Math.round(s.size * 0.86 * 10) / 10;
      desc = Math.round(s.size * 0.24 * 10) / 10;
    }
    out[0] = asc;
    out[1] = desc;
    out[2] = asc + desc;
  }

  function measure(ref, ch, out) {
    const s = state.get(ref);
    if (!s) return;
    const str = String.fromCharCode(ch);
    mctx.font = cssFont(s);
    const m = mctx.measureText(str);
    const adv = m.width || 0;
    const L = m.actualBoundingBoxLeft || 0, R = m.actualBoundingBoxRight || 0;
    const A = m.actualBoundingBoxAscent || 0, D = m.actualBoundingBoxDescent || 0;
    let cw = Math.ceil(L + R), chh = Math.ceil(A + D);
    let lsb = Math.round(-L), cy = -Math.round(A);
    if (!(cw > 0 && chh > 0)) { cw = 0; chh = 0; lsb = 0; cy = 0; }
    out[0] = cw;
    out[1] = chh;
    out[2] = A;
    out[3] = D;
    out[4] = adv;
    out[5] = lsb;
    out[6] = cy;
    out[7] = 0; // usealt
  }

  function renderGlyph(ref, ch, cw, chh, cy, lsb, usealt, out) {
    const s = state.get(ref);
    if (!s || cw <= 0 || chh <= 0) return;
    if (gcanvas.width < cw) gcanvas.width = cw;
    if (gcanvas.height < chh) gcanvas.height = chh;
    gctx.clearRect(0, 0, cw, chh);
    gctx.font = cssFont(s);
    gctx.textBaseline = 'alphabetic';
    gctx.fillStyle = '#fff';
    gctx.fillText(String.fromCharCode(ch), -lsb, -cy);
    const img = gctx.getImageData(0, 0, cw, chh).data;
    const n = Math.min(cw * chh, out.length);
    for (let i = 0; i < n; i++) out[i] = img[i * 4 + 3];
  }

  // CheerpJ JS natives: (lib, ...args)
  const N = {
    activateFont: (lib, file) => activateFont(String(file)),
    init: (lib, name, size, flags) => init(String(name), size | 0, flags | 0),
    setAltFont: (lib, ref, name, size, flags, xo, yo) => setAltFont(ref | 0, String(name), size | 0, flags | 0, xo | 0, yo | 0),
    lineMetrics: (lib, ref, out) => lineMetrics(ref | 0, out),
    measure: (lib, ref, ch, out) => measure(ref | 0, ch | 0, out),
    renderGlyph: (lib, ref, ch, cw, chh, cy, lsb, usealt, out) => renderGlyph(ref | 0, ch | 0, cw | 0, chh | 0, cy | 0, lsb, !!usealt, out),
  };

  return { N, preload };
}
