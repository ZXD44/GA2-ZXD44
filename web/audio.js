// WebAudio + HTML5 <audio> backend for kotori.app.WebAudioManager (M4).
// Keeps lazy AudioContext creation and retries blocked BGM on the first user gesture.
export function createAudio(basePath = './game/') {
  let ctx = null, masterGain = null, masterVol = 1, muted = false;
  let bgmVol = 0.8, bgmLoop = false, bgmSrc = '', bgmPending = false, bgmActive = false;
  const bgm = new Audio();
  bgm.preload = 'auto';
  bgm.addEventListener('ended', () => { if (!bgm.loop) bgmActive = false; });

  const clips = new Map(); // id -> { bytes, freq, bits, ch, buffer }
  const songs = new Map();
  let nextSong = 1;
  const voices = new Map(); // id -> { clipId, vol, pan, rate, src, gain, panner, playing }
  let nextClip = 1, nextVoice = 1;

  function ensureCtx() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return null;
      ctx = new AC();
      masterGain = ctx.createGain();
      masterGain.gain.value = masterVol;
      masterGain.connect(ctx.destination);
    }
    return ctx;
  }

  function clamp01(v) { return Math.max(0, Math.min(1, Number.isFinite(v) ? v : 0)); }

  function applyBgmVol() {
    bgm.muted = muted;
    bgm.volume = clamp01(bgmVol * masterVol);
  }

  function setMuted(m) {
    muted = !!m;
    applyBgmVol();
    if (masterGain) masterGain.gain.value = muted ? 0 : masterVol;
  }

  function tryPlayBgm() {
    if (!bgmSrc) return;
    applyBgmVol();
    bgm.loop = bgmLoop;
    bgmActive = true;
    const p = bgm.play();
    if (p && p.catch) {
      p.catch(() => { bgmPending = true; });
    }
  }

  function unlock() {
    const c = ensureCtx();
    if (c && c.state === 'suspended') c.resume().catch(() => {});
    if (bgmPending && bgmActive) {
      bgmPending = false;
      tryPlayBgm();
    }
  }

  function decodeClip(entry) {
    if (entry.buffer) return entry.buffer;
    const c = ensureCtx();
    if (!c || !entry.bytes || entry.freq <= 0 || entry.ch <= 0) return null;
    const bps = entry.bits === 8 ? 1 : 2;
    const frames = Math.floor(entry.bytes.byteLength / (bps * entry.ch));
    if (frames <= 0) return null;
    const buf = c.createBuffer(entry.ch, frames, entry.freq);
    const dv = new DataView(entry.bytes.buffer, entry.bytes.byteOffset, entry.bytes.byteLength);
    for (let ch = 0; ch < entry.ch; ch++) {
      const dst = buf.getChannelData(ch);
      for (let i = 0; i < frames; i++) {
        const off = (i * entry.ch + ch) * bps;
        dst[i] = bps === 1 ? (dv.getUint8(off) - 128) / 128 : dv.getInt16(off, true) / 32768;
      }
    }
    entry.buffer = buf;
    entry.bytes = null;
    return buf;
  }

  function stopVoice(v) {
    if (!v || !v.src) return;
    const s = v.src;
    v.src = null;
    v.playing = false;
    try { s.onended = null; s.stop(); } catch {}
    try { s.disconnect(); } catch {}
  }

  const N = {
    open: async (_, data, format) => {
      try {
        const buffer = await ensureCtx().decodeAudioData(data.slice().buffer);
        const id = nextSong++;
        format.set([buffer.sampleRate, buffer.numberOfChannels, buffer.length]);
        songs.set(id, buffer);
        return id;
      } catch (e) {
        console.warn('Voice decode failed', e);
        return 0;
      }
    },
    copy: (_, id, first, volume, pcm) => {
      const buffer = songs.get(id);
      const n = buffer.numberOfChannels;
      const view = new DataView(pcm.buffer, pcm.byteOffset, pcm.byteLength);
      for (let ch = 0; ch < n; ch++) {
        const samples = buffer.getChannelData(ch);
        for (let i = first, p = ch * 2; p < pcm.length; i++, p += 2*n) {
          const v = Math.max(-1, Math.min(1, samples[i] * volume));
          view.setInt16(p, Math.round(v * 32767), true);
        }
      }
    },
    close: (_, id) => songs.delete(id),
    setMasterVolume: (_, v) => {
      masterVol = clamp01(v);
      if (masterGain) masterGain.gain.value = masterVol;
      applyBgmVol();
    },
    bgmLoad: (_, path) => {
      const rel = String(path || '').replace(/^\/+/, '').replace(/^app\/game\//, '');
      const url = basePath + rel;
      if (bgmSrc !== url) {
        bgmSrc = url;
        bgm.src = url;
      }
      return 1;
    },
    bgmPlay: (_, loop) => {
      bgmLoop = !!loop;
      bgmPending = false;
      tryPlayBgm();
      return 1;
    },
    bgmStop: () => {
      bgmPending = false;
      bgmActive = false;
      try { bgm.pause(); bgm.currentTime = 0; } catch {}
    },
    bgmPause: () => {
      bgmPending = false;
      try { bgm.pause(); } catch {}
    },
    bgmPlaying: () => (bgmActive && !bgm.ended ? 1 : 0),
    bgmVolume: (_, v) => { bgmVol = clamp01(v); applyBgmVol(); },
    clipCreate: (_, bytes, freq, bits, ch) => {
      if (!bytes || !bytes.length) return 0;
      const copy = new Uint8Array(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength));
      const id = nextClip++;
      clips.set(id, { bytes: copy, freq: Number(freq) || 22050, bits: bits | 0, ch: Math.max(1, ch | 0), buffer: null });
      return id;
    },
    clipDispose: (_, clipId) => {
      clips.delete(clipId | 0);
      for (const [vid, v] of voices) {
        if (v.clipId === (clipId | 0)) { stopVoice(v); voices.delete(vid); }
      }
    },
    voiceCreate: (_, clipId, vol, pan, rate) => {
      const id = nextVoice++;
      voices.set(id, { clipId: clipId | 0, vol: clamp01(vol), pan: Math.max(-1, Math.min(1, pan || 0)), rate: rate > 0 ? rate : 1, src: null, gain: null, panner: null, playing: false });
      return id;
    },
    voiceDispose: (_, vid) => {
      const v = voices.get(vid | 0);
      if (v) { stopVoice(v); voices.delete(vid | 0); }
    },
    voicePlay: (_, vid, loop) => {
      const v = voices.get(vid | 0);
      const entry = v && clips.get(v.clipId);
      if (!v || !entry) return 0;
      const c = ensureCtx();
      if (!c || c.state !== 'running') return 0;
      const buf = decodeClip(entry);
      if (!buf) return 0;
      stopVoice(v);
      const src = c.createBufferSource();
      src.buffer = buf;
      src.loop = !!loop;
      src.playbackRate.value = Math.max(0.05, Math.min(4, v.rate));
      const gain = c.createGain();
      gain.gain.value = v.vol;
      src.connect(gain);
      if (c.createStereoPanner) {
        const panner = c.createStereoPanner();
        panner.pan.value = v.pan;
        gain.connect(panner);
        panner.connect(masterGain);
        v.panner = panner;
      } else {
        gain.connect(masterGain);
      }
      v.src = src;
      v.gain = gain;
      v.playing = true;
      src.onended = () => { if (v.src === src) { v.src = null; v.playing = false; } };
      try { src.start(0); return 1; } catch { v.src = null; v.playing = false; return 0; }
    },
    voiceStop: (_, vid) => { stopVoice(voices.get(vid | 0)); },
    voicePlaying: (_, vid) => {
      const v = voices.get(vid | 0);
      return v && v.playing ? 1 : 0;
    },
    voiceSetParam: (_, vid, id, val) => {
      const v = voices.get(vid | 0);
      if (!v) return;
      if (id === 1000) { v.vol = clamp01(val); if (v.gain) v.gain.gain.value = v.vol; }
      else if (id === 1001) { v.pan = Math.max(-1, Math.min(1, val * 2 - 1)); if (v.panner) v.panner.pan.value = v.pan; }
      else if (id === 1002) { v.rate = val > 0 ? val : 1; if (v.src) v.src.playbackRate.value = Math.max(0.05, Math.min(4, v.rate)); }
    },
  };

  return { N, unlock, setMuted, getAudioState: () => ({ muted, bgmMuted: bgm.muted, gain: masterGain ? masterGain.gain.value : (muted ? 0 : masterVol) }) };
}
