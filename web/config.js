// Deployment endpoints. Local server.mjs serves ./game/; production loads directly from Cloudflare R2 (CORS enabled).
const isLocal = /^(localhost|127\.0\.0\.1|\[::1\])$/.test(globalThis.location?.hostname || '');
export const GAME_BASE_URL = isLocal
  ? './game/'
  : 'https://pub-e4c653dc3f0c409394686d08f6a87a0a.r2.dev/ga2/';
export const CHANNEL_URL = isLocal
  ? ''
  : 'wss://ga2-rooms.gonhackergamer.workers.dev/channel';
export const SUPABASE_URL = 'https://mbdgrzzukzgfukmjpdft.supabase.co';
export const SUPABASE_KEY = 'sb_publishable_dB8fD9oCpliNbZA8Svk4Mw_XqcJPL7j';
export const CLOUD_AUTH = Boolean(
  SUPABASE_URL && SUPABASE_KEY
  && (!isLocal || new URLSearchParams(globalThis.location?.search || '').has('cloud'))
);
