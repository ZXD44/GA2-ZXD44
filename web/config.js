// Deployment endpoints. Defaults work locally with `node server/server.mjs`.
// For Cloudflare Pages + R2 + Worker, set GAME_BASE_URL to your R2 public URL (with trailing slash)
// and CHANNEL_URL to your Worker WebSocket URL (e.g. 'wss://ga2-rooms.<account>.workers.dev/channel').
export const GAME_BASE_URL = './game/';
export const CHANNEL_URL = '';
