// Deployment endpoints. Uses local ./game/ on localhost/127.0.0.1, Cloudflare R2 on hosted domains.
const local = typeof location !== 'undefined' && (location.hostname === '127.0.0.1' || location.hostname === 'localhost');
export const GAME_BASE_URL = local ? './game/' : 'https://pub-e4c653dc3f0c409394686d08f6a87a0a.r2.dev/ga2/';
export const CHANNEL_URL = '';
export const SUPABASE_URL = '';
export const SUPABASE_KEY = 'sb_publishable_dB8fD9oCpliNbZA8Svk4Mw_XqcJPL7j';
