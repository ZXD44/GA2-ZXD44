// GA2-ZXD44 browser runtime (CheerpJ natives for ga2web.WebRuntime + GLWeb dispatcher)
import { createGL } from './webgl.js';
import { createFonts } from './font.js';
import { createLabels } from './labels.js';
import { createAudio } from './audio.js';
import { roomNatives } from './rooms.js';
import { GAME_BASE_URL, CLOUD_AUTH } from './config.js';
import { cloudSignIn, cloudClear, cloudLoadSave, cloudSaveData, cloudLoadSkin, cloudSaveSkin } from './cloud.js';

export function createRuntime(container, statusEl) {
  const q = [];                 // input event queue: 6 ints per record
  let canvas = null, glx = null;
  let gameW = 800, gameH = 600, focused = true;
  let mx = 0, my = 0;
  let swapCount = 0;
  let measuredAt = 0, measuredFrames = 0;
  const fps = document.getElementById('fps');
  let poster = 0, lobbyDrawn = false, presented = false;
  let pendingSkinBytes = null, pendingChatText = null, pendingEmoteId = 0;
  const fonts = createFonts(GAME_BASE_URL);
  const labels = createLabels(() => glx);
  const audio = createAudio(GAME_BASE_URL);

  const push = (...r) => { while (r.length < 6) r.push(0); q.push(r); if (q.length > 4096) q.splice(0, q.length - 4096); };

  const modBits = e => (e.shiftKey ? 1 : 0) | (e.ctrlKey ? 2 : 0) | (e.metaKey ? 4 : 0) | (e.altKey ? 8 : 0);
  const buttonBit = b => b === 0 ? 64 : b === 1 ? 128 : b === 2 ? 256 : 512; // BUTTON1..4_MASK
  const buttonsBits = e => ((e.buttons & 1) ? 64 : 0) | ((e.buttons & 2) ? 256 : 0) | ((e.buttons & 4) ? 128 : 0) | ((e.buttons & 8) ? 512 : 0);

  function pos(e) {
    const r = canvas.getBoundingClientRect();
    return [
      Math.round((e.clientX - r.left) * gameW / Math.max(1, r.width)),
      Math.round((e.clientY - r.top) * gameH / Math.max(1, r.height)),
    ];
  }

  // browser keyCode -> AWT VK (AWT: VK_ENTER=10, BACK_SPACE=8, TAB=9, ESCAPE=27; rest same as keyCode)
  function vkOf(e) {
    if (e.key === 'Enter') return 10;
    if (e.key === 'Backspace') return 8;
    if (e.key === 'Tab') return 9;
    if (e.key === 'Escape') return 27;
    const k = e.keyCode || 0;
    return k === 229 ? 0 : k;
  }
  function charOf(e) {
    if (e.key && e.key.length === 1) return e.key.charCodeAt(0);
    if (e.key === 'Enter') return 10;
    if (e.key === 'Backspace') return 8;
    if (e.key === 'Tab') return 9;
    if (e.key === 'Escape') return 27;
    return 0xFFFF;
  }

  function attach() {
    const onKey = (e, down) => {
      if (down) audio.unlock();
      if (document.activeElement !== canvas || e.metaKey) return;
      const code = vkOf(e); if (!code) return;
      const m = modBits(e), ch = charOf(e);
      push(1, down ? 401 : 402, m, code, ch, 0);
      if (down && ch !== 0xFFFF && ch > 0x1f && !e.ctrlKey && !e.metaKey) push(1, 400, m, 0, ch, 0);
      if (!(e.metaKey)) e.preventDefault();
    };
    window.addEventListener('keydown', e => onKey(e, true));
    window.addEventListener('keyup', e => onKey(e, false));
    const held = new Map();
    const keyCounts = new Map();
    const pressKey = code => {
      const c = (keyCounts.get(code) || 0) + 1;
      keyCounts.set(code, c);
      if (c === 1) push(1, 401, 0, code, 0xFFFF, 0);
    };
    const releaseKey = code => {
      const c = (keyCounts.get(code) || 0) - 1;
      if (c <= 0) { keyCounts.delete(code); push(1, 402, 0, code, 0xFFFF, 0); }
      else keyCounts.set(code, c);
    };
    const setPointerKeys = (id, nextCodes) => {
      const prev = held.get(id) || [];
      for (const k of nextCodes) if (!prev.includes(k)) pressKey(k);
      for (const k of prev) if (!nextCodes.includes(k)) releaseKey(k);
      if (nextCodes.length) held.set(id, nextCodes);
      else held.delete(id);
    };
    const dpad = document.querySelector('#controls .pad.dpad');
    const syncDpadVisual = () => {
      if (!dpad) return;
      for (const b of dpad.querySelectorAll('button[data-key]')) {
        b.classList.toggle('pressed', (keyCounts.get(Number(b.dataset.key)) || 0) > 0);
      }
    };
    const dpadCodes = e => {
      const r = dpad.getBoundingClientRect();
      const dx = (e.clientX - (r.left + r.width / 2)) / (r.width / 2);
      const dy = (e.clientY - (r.top + r.height / 2)) / (r.height / 2);
      const dist = Math.hypot(dx, dy);
      if (dist < 0.18) return [];
      const angle = Math.atan2(dy, dx);
      const codes = [];
      if (Math.cos(angle) > 0.38) codes.push(39);
      else if (Math.cos(angle) < -0.38) codes.push(37);
      if (Math.sin(angle) > 0.38) codes.push(40);
      else if (Math.sin(angle) < -0.38) codes.push(38);
      return codes;
    };
    if (dpad) {
      let dpadPtr = null;
      dpad.onpointerdown = e => {
        e.preventDefault();
        audio.unlock();
        canvas.focus();
        dpadPtr = e.pointerId;
        dpad.setPointerCapture(e.pointerId);
        setPointerKeys(e.pointerId, dpadCodes(e));
        syncDpadVisual();
      };
      dpad.onpointermove = e => {
        if (e.pointerId !== dpadPtr) return;
        e.preventDefault();
        setPointerKeys(e.pointerId, dpadCodes(e));
        syncDpadVisual();
      };
      const endDpad = e => {
        if (e.pointerId !== dpadPtr) return;
        dpadPtr = null;
        setPointerKeys(e.pointerId, []);
        syncDpadVisual();
      };
      dpad.onpointerup = endDpad;
      dpad.onpointercancel = endDpad;
      dpad.onlostpointercapture = endDpad;
    }
    for (const button of document.querySelectorAll('#controls .pad.actions button')) {
      const codes = (button.dataset.keys || button.dataset.key || '').split(',').map(Number).filter(Boolean);
      const down = e => {
        e.preventDefault();
        audio.unlock();
        canvas.focus();
        button.setPointerCapture(e.pointerId);
        button.classList.add('pressed');
        setPointerKeys(e.pointerId, codes);
        syncDpadVisual();
      };
      const up = e => {
        button.classList.remove('pressed');
        setPointerKeys(e.pointerId, []);
        syncDpadVisual();
      };
      button.onpointerdown = down;
      button.onpointerup = up;
      button.onpointercancel = up;
      button.onlostpointercapture = up;
    }
    window.addEventListener('blur', () => {
      for (const id of [...held.keys()]) setPointerKeys(id, []);
      for (const b of document.querySelectorAll('#controls button.pressed')) b.classList.remove('pressed');
    });
    canvas.addEventListener('contextmenu', e => e.preventDefault());
    canvas.addEventListener('mousedown', e => {
      audio.unlock();
      canvas.focus();
      const [x, y] = pos(e);
      push(2, 501, modBits(e) | buttonsBits(e), x, y, 0);
      e.preventDefault();
    });
    window.addEventListener('mouseup', e => {
      if (document.activeElement !== canvas) return;
      const [x, y] = pos(e);
      push(2, 502, modBits(e) | buttonsBits(e), x, y, 0);
      if (e.target === canvas) push(2, 500, modBits(e) | buttonBit(e.button), x, y, 0);
      e.preventDefault();
    });
    canvas.addEventListener('mousemove', e => {
      const [x, y] = pos(e);
      push(2, e.buttons ? 504 : 503, modBits(e) | buttonsBits(e), x, y, 0);
    });
    canvas.addEventListener('mouseenter', e => { const [x, y] = pos(e); push(2, 506, 0, x, y, 0); });
    canvas.addEventListener('mouseleave', e => { const [x, y] = pos(e); push(2, 507, 0, x, y, 0); });
    canvas.addEventListener('wheel', e => {
      const [x, y] = pos(e);
      push(2, 505, modBits(e), x, y, e.deltaY > 0 ? -1 : 1);
      e.preventDefault();
    }, { passive: false });

    // ---- mobile / touch support: single-finger tap/drag maps to MOUSE events (buttons are clickable by touch) ----
    let touchActive = false;
    canvas.addEventListener('touchstart', e => {
      audio.unlock();
      e.preventDefault();
      const t = e.changedTouches[0]; if (!t) return;
      const [x, y] = pos(t); touchActive = true;
      canvas.focus();
      push(2, 506, 0, x, y, 0);
      push(2, 501, 64, x, y, 0);
    }, { passive: false });
    canvas.addEventListener('touchmove', e => {
      e.preventDefault();
      const t = e.changedTouches[0]; if (!t) return;
      const [x, y] = pos(t);
      push(2, touchActive ? 504 : 503, touchActive ? 64 : 0, x, y, 0);
    }, { passive: false });
    const tEnd = e => {
      e.preventDefault();
      const t = e.changedTouches[0]; if (!t) return;
      const [x, y] = pos(t);
      if (touchActive) { push(2, 502, 0, x, y, 0); push(2, 500, 64, x, y, 0); }
      touchActive = false;
      push(2, 507, 0, x, y, 0);
    };
    canvas.addEventListener('touchend', tEnd, { passive: false });
    canvas.addEventListener('touchcancel', () => { touchActive = false; push(2, 502, 0, -1, -1); }, { passive: false });

    window.addEventListener('blur', () => { focused = false; push(3, 2103, 0, 0, 0, 0); });
    window.addEventListener('focus', () => { focused = true; push(3, 2102, 0, 0, 0, 0); });
  }

  function fit() {
    if (!canvas) return;
    const cw = container.clientWidth || gameW, ch = container.clientHeight || gameH;
    if (cw >= ch) {
      canvas.style.width = cw + 'px';
      canvas.style.height = ch + 'px';
    } else {
      const s = Math.min(cw / gameW, ch / gameH) || 1;
      canvas.style.width = Math.floor(gameW * s) + 'px';
      canvas.style.height = Math.floor(gameH * s) + 'px';
    }
  }

  let slot = '';
  const jpegCanvas = document.createElement('canvas');
  const jpegCtx = jpegCanvas.getContext('2d', { willReadFrequently: true });
  const natives = {
    Java_ga2_client_WebClient_profile: () => slot,
    Java_ga2_client_WebClient_returnToLogin: () => { location.reload(); },
    Java_ga2_client_WebClient_cloudLoadSave: () => cloudLoadSave(),
    Java_ga2_client_WebClient_cloudSaveData: (_, name, bytes) => { cloudSaveData(name, bytes); },
    Java_ga2_client_WebClient_cloudLoadSkin: (_, sid) => cloudLoadSkin(sid),
    Java_ga2_client_WebClient_cloudSaveSkin: (_, sid, bytes) => { cloudSaveSkin(sid, bytes); },
    Java_ga2_client_WebClient_machine: (_,id,price,currency) => {
      const group = document.getElementById('machines');
      if (!id) group.replaceChildren();
      group.append(new Option('Gacha ' + id + ' · ' + price + (currency ? ' RM' : ' GM'), 200+id));
    },
    ...roomNatives(),
    Java_kotori_gfx_MovieTexture_decodeJpeg: async (_, encoded, w, h, rgb) => {
      const image = await createImageBitmap(new Blob([encoded.slice()], {type:'image/jpeg'}));
      try {
        if (jpegCanvas.width !== w) jpegCanvas.width = w;
        if (jpegCanvas.height !== h) jpegCanvas.height = h;
        jpegCtx.save();
        jpegCtx.clearRect(0, 0, w, h);
        jpegCtx.translate(0, h);
        jpegCtx.scale(1, -1);
        jpegCtx.drawImage(image, 0, 0);
        jpegCtx.restore();
        const pixels = jpegCtx.getImageData(0, 0, w, h).data;
        for (let i = 0, out = 0; i < pixels.length; i += 4) {
          rgb[out++] = pixels[i];
          rgb[out++] = pixels[i+1];
          rgb[out++] = pixels[i+2];
        }
      } finally { image.close(); }
    },
    Java_ga2_client_WebClient_stageReady: (_, mode, players, alive) => {
      const menu = document.getElementById('destinations');
      menu.hidden = false;
      menu.dataset.mode = mode;
      document.body.dataset.mode = String(mode);
      menu.dataset.players = players;
      menu.dataset.alive = alive;
      document.getElementById('roomPill').hidden = false;
      document.getElementById('hudActions').hidden = false;
      document.getElementById('menuAreas').hidden = false;
      document.getElementById('chatDock').hidden = false;
      document.getElementById('controls').hidden = false;
      for (const option of menu.options) option.disabled = !option.value || Number(option.value) === mode;
      window.dispatchEvent(new Event('ga2-stage-ready'));
    },
    Java_ga2_client_WebClient_pendingChat: () => {
      const text = pendingChatText;
      pendingChatText = null;
      return text;
    },
    Java_ga2_client_WebClient_pendingEmote: () => {
      const id = pendingEmoteId;
      pendingEmoteId = 0;
      return id;
    },
    Java_ga2_client_WebClient_onChat: (_, sender, text) => {
      window.dispatchEvent(new CustomEvent('ga2-chat', { detail: { sender: String(sender || ''), text: String(text || '') } }));
    },
    Java_ga2_client_WebClient_pendingSkin: () => {
      const data = pendingSkinBytes;
      pendingSkinBytes = null;
      return data ? new Int8Array(data.buffer, data.byteOffset, data.byteLength) : null;
    },
    Java_ga2_client_WebClient_skinStatus: (_, ok) => {
      const en = document.documentElement.lang === 'en';
      const msg = ok ? (en ? 'Skin equipped!' : 'สวมใส่สกิน .skin2 เรียบร้อยแล้ว')
        : (en ? 'Invalid or unsupported .skin2 file' : 'ไฟล์ .skin2 ไม่ถูกต้องหรือไม่รองรับ');
      window.dispatchEvent(new CustomEvent('ga2-toast', { detail: msg }));
    },
    Java_ga2_client_WebClient_destination: () => new Promise(resolve => {
      const menu = document.getElementById('destinations');
      const skinInput = document.getElementById('skinFile');
      const skinBtn = document.getElementById('btnSkin');
      const quickBtns = [...document.querySelectorAll('[data-dest]')];
      menu.disabled = false;
      for (const b of quickBtns) b.disabled = false;
      if (skinBtn) skinBtn.disabled = false;
      const fire = mode => {
        if (Number(menu.dataset.mode) === mode && mode < 100) return;
        menu.value = '';
        menu.disabled = true;
        for (const b of quickBtns) b.disabled = true;
        if (skinBtn) skinBtn.disabled = true;
        document.getElementById('moreMenu').hidden = true;
        document.getElementById('menuToggle').setAttribute('aria-expanded', 'false');
        for (const [popId, btnId] of [['modesPopover','btnModes'],['gearPopover','btnGear']]) {
          const pop = document.getElementById(popId), btn = document.getElementById(btnId);
          if (pop) pop.hidden = true;
          if (btn) btn.setAttribute('aria-expanded', 'false');
        }
        canvas.focus();
        resolve(mode);
      };
      menu.onchange = () => fire(Number(menu.value));
      for (const b of quickBtns) b.onclick = () => fire(Number(b.dataset.dest));
      if (skinBtn && skinInput) {
        skinBtn.onclick = () => { skinInput.value = ''; skinInput.click(); };
        skinInput.onchange = async () => {
          const f = skinInput.files?.[0];
          if (!f) return;
          if (f.size === 0 || f.size > 512 * 1024) {
            const en = document.documentElement.lang === 'en';
            window.dispatchEvent(new CustomEvent('ga2-toast', { detail: en ? 'Skin file too large (max 512 KB)' : 'ไฟล์สกินใหญ่เกิน 512 KB' }));
            return;
          }
          pendingSkinBytes = new Uint8Array(await f.arrayBuffer());
          fire(105);
        };
      }
      const chatForm = document.getElementById('chatForm');
      const chatInput = document.getElementById('chatInput');
      if (chatForm && chatInput) {
        chatForm.onsubmit = e => {
          e.preventDefault();
          const text = chatInput.value.trim();
          if (!text) return;
          chatInput.value = '';
          pendingChatText = text;
          fire(106);
        };
      }
      for (const b of document.querySelectorAll('#emoteMenu [data-emo]')) {
        b.onclick = () => {
          document.getElementById('emoteMenu').hidden = true;
          document.getElementById('btnEmote').setAttribute('aria-expanded', 'false');
          pendingEmoteId = Number(b.dataset.emo);
          fire(107);
        };
      }
    }),
    Java_ga2_client_WebClient_pick: (_, name) => new Promise(resolve => {
      const form = document.getElementById('character');
      form.hidden = false;
      const mode = document.getElementById('account'), password = document.getElementById('secret');
      const error = document.getElementById('authError');
      mode.onchange = () => {
        error.hidden = true;
        password.hidden = password.disabled = !mode.value;
        password.autocomplete = mode.value === 'register' ? 'new-password' : 'current-password';
        password.value = '';
      };
      form.onsubmit = async e => {
        e.preventDefault();
        if (form.inert) return;
        const value = document.getElementById('playerName').value;
        slot = '';
        if (mode.value) {
          form.inert = true;
          try {
            if (CLOUD_AUTH) {
              slot = await cloudSignIn(value, password.value, mode.value === 'register');
            } else {
              cloudClear();
              const { signIn } = await import('./profile.js');
              slot = await signIn(value, password.value, mode.value === 'register');
            }
          } catch (err) {
            error.hidden = false;
            error.textContent = err.message;
            return;
          } finally { form.inert = false; password.value = ''; }
        } else {
          cloudClear();
        }
        name.fill(0);
        for (let i = 0; i < value.length; i++) name[i] = value.charCodeAt(i);
        form.hidden = true;
        const exit = document.getElementById('logout');
        exit.hidden = false;
        exit.onclick = () => location.reload();
        canvas.focus();
        audio.unlock();
        resolve(document.getElementById('appearance').selectedIndex + (e.submitter?.id === 'joinGame' ? 2 : 0));
      };
    }),
    // ---- ga2web.WebRuntime ----
    Java_ga2web_WebRuntime_log: (lib, s) => console.log('[java]', s),
    Java_ga2web_WebRuntime_labelTexture: (lib, ...args) => labels(...args),
    Java_ga2web_WebRuntime_joining: (lib, active) => {
      document.getElementById('joining').hidden = !active;
      window.dispatchEvent(new Event('ga2-joining'));
    },
    Java_ga2web_WebRuntime_posterTexture: () => {
      lobbyDrawn = true;
      if (poster) return poster;
      const image = document.querySelector('.poster img');
      if (!image.naturalWidth) return 0;
      const { gl, N, state } = glx;
      poster = N.n_kglCreateTexture();
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image);
      glx.stats.texUploads++;
      Object.assign(state.textures.get(poster), { w: image.naturalWidth, h: image.naturalHeight, loaded: true });
      return poster;
    },
    Java_ga2web_WebRuntime_createWindow: (lib, title, w, h, fullscreen) => {
      gameW = w; gameH = h;
      if (!canvas) {
        canvas = document.createElement('canvas');
        canvas.tabIndex = 0; canvas.id = 'game';
        canvas.setAttribute('aria-label', 'GetAmped 2');
        canvas.draggable = false;              // no native image drag
        canvas.style.touchAction = 'none';     // no pan / pinch on the game surface
        container.appendChild(canvas);
        new ResizeObserver(fit).observe(container);
        attach();
      }
      if (canvas.width !== w) canvas.width = w;
      if (canvas.height !== h) canvas.height = h;
      canvas.style.cursor = 'default';
      fit();
      // KWT reads the display size only on ApplicationEvent.RESIZED.
      push(3, 2104);
      if (!glx) { glx = createGL(canvas); window.__glx = glx; }
      glx.resize();
      glx.gl.viewport(0, 0, w, h);
      document.title = title || 'GetAmped 2';
      window.dispatchEvent(new Event('ga2-window-created'));
    },
    Java_ga2web_WebRuntime_disposeWindow: () => {},
    Java_ga2web_WebRuntime_setTitle: (lib, t) => { document.title = t || 'GetAmped 2'; },
    Java_ga2web_WebRuntime_swapBuffers: () => {
      glx.present();
      swapCount++;
      const now = performance.now();
      if (!measuredAt) measuredAt = now;
      if (now - measuredAt >= 1000) {
        fps.textContent = Math.round((swapCount - measuredFrames)*1000/(now-measuredAt)) + ' FPS';
        measuredFrames = swapCount;
        measuredAt = now;
      }
      // The desktop window positions its controls after two layout frames.
      if (lobbyDrawn && !presented) {
        presented = true;
        window.dispatchEvent(new Event('ga2-first-frame'));
      }
    },
    // No fixed 30/60 Hz cap. A background host still needs to service guests.
    Java_ga2web_WebRuntime_waitFrame: () => new Promise(resolve => {
      if (document.hidden) { setTimeout(resolve, 100); return; }
      requestAnimationFrame(() => resolve());
    }),
    Java_ga2web_WebRuntime_pollEvents: (lib, buf) => {
      const max = Math.floor(buf.length / 6);
      let n = 0;
      while (n < max && q.length) {
        const r = q.shift();
        if (r[0] === 2) { mx = r[3]; my = r[4]; }
        for (let i = 0; i < 6; i++) buf[n * 6 + i] = r[i] | 0;
        n++;
        // KWT samples button state once per frame. Keep both edges of a quick tap.
        if (r[0] === 2 && (r[1] === 501 || r[1] === 502)) break;
      }
      return n;
    },
    Java_ga2web_WebRuntime_getTimeMillis: () => Date.now(),
    Java_ga2web_WebRuntime_hasFocus: () => focused,
    Java_ga2web_WebRuntime_setCursorVisible: (lib, b) => { if (canvas) canvas.style.cursor = b ? 'default' : 'none'; },
    Java_ga2web_WebRuntime_setMousePos: (lib, x, y) => { mx = x | 0; my = y | 0; },
    Java_ga2web_WebRuntime_getMousePos: (lib, out) => { out[0] = mx | 0; out[1] = my | 0; },
    Java_ga2web_WebRuntime_requestFullscreen: (lib, b) => {
      try {
        if (b && document.documentElement.requestFullscreen) document.documentElement.requestFullscreen().catch(() => {});
        else if (!b && document.fullscreenElement && document.exitFullscreen) document.exitFullscreen().catch(() => {});
      } catch (e) {}
    },
    Java_ga2web_WebRuntime_exit: (lib, code) => { console.log('[java] exit', code); if (statusEl) statusEl.textContent = 'exit ' + code; },
  };

  // font backend natives (kotori.gfx.font.FontWeb)
  for (const k of Object.keys(fonts.N)) natives['Java_kotori_gfx_font_FontWeb_' + k] = fonts.N[k];
  // audio backend natives (kotori.app.WebAudioManager)
  for (const k of Object.keys(audio.N)) {
    const type = ['open','copy','close'].includes(k) ? 'VorbisSong' : 'WebAudioManager';
    natives['Java_kotori_app_' + type + '_' + k] = audio.N[k];
  }

  function installGL(names) {
    if (typeof names === 'string') names = JSON.parse(names);
    const warned = new Set();
    const trace = new URLSearchParams(location.search).has('debug');
    const glCounts = {};
    for (const name of names) {
      const mangled = name.replace(/_/g, '_1');
      if (trace) {
        natives['Java_kotori_gfx_GLWeb_' + mangled] = (lib, ...args) => {
          if (!glCounts[name]) { glCounts[name] = 1; console.log('[gl] ' + name + ' #1'); }
          if (!glx) return undefined;
          const f = glx.N[name];
          if (f) return f(...args);
          if (!warned.has(name)) { warned.add(name); console.warn('[GLWeb] not implemented:', name); }
          return name.startsWith('n_kglGetString') ? '' : 0;
        };
      } else {
        let fn = null, missing = false;
        natives['Java_kotori_gfx_GLWeb_' + mangled] = (lib, a0, a1, a2, a3, a4, a5, a6, a7, a8, a9) => {
          if (fn) return fn(a0, a1, a2, a3, a4, a5, a6, a7, a8, a9);
          if (missing || !glx) return missing ? (name.startsWith('n_kglGetString') ? '' : 0) : undefined;
          fn = glx.N[name];
          if (fn) return fn(a0, a1, a2, a3, a4, a5, a6, a7, a8, a9);
          missing = true;
          if (!warned.has(name)) { warned.add(name); console.warn('[GLWeb] not implemented:', name); }
          return name.startsWith('n_kglGetString') ? '' : 0;
        };
      }
    }
  }

  return { natives, installGL, preloadFonts: fonts.preload, getGL: () => glx, getCanvas: () => canvas, setMuted: audio.setMuted, getAudioState: audio.getAudioState };
}
