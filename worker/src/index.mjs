// Cloudflare Worker + Durable Object WebSocket relay matching server/rooms.mjs protocol.
// Deploy: cd worker && npx wrangler deploy
// Then set CHANNEL_URL = 'wss://ga2-rooms.<account>.workers.dev/channel' in web/config.js.

function makeKey() {
  const bytes = new Uint8Array(9);
  crypto.getRandomValues(bytes);
  let s = '';
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export class RoomLobby {
  constructor() {
    this.rooms = new Map();
    this.nextId = 0;
  }

  fetch(request) {
    if (request.headers.get('Upgrade') !== 'websocket') {
      return new Response('Expected WebSocket', { status: 426 });
    }
    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);
    server.accept();
    this.handle(server);
    return new Response(null, { status: 101, webSocket: client });
  }

  handle(client) {
    let room = null;
    let id = 0;
    let closed = false;

    const send = (to, data) => {
      if (!to) return;
      try { to.send(data); } catch {}
    };

    const cleanup = () => {
      if (closed) return;
      closed = true;
      clearTimeout(timeout);
      if (!room) return;
      if (id) {
        room.guests.delete(id);
        send(room.host, new Uint8Array([id, 0, 3, 0]));
      } else {
        this.rooms.delete(room.id);
        for (const guest of room.guests.values()) {
          try { guest.close(1001); } catch {}
        }
      }
      room = null;
    };

    const timeout = setTimeout(() => {
      try { client.close(1008); } catch {}
      cleanup();
    }, 8000);

    client.addEventListener('error', cleanup);
    client.addEventListener('close', cleanup);
    client.addEventListener('message', event => {
      const payload = event.data;
      if (!room) {
        if (typeof payload !== 'string' || payload.length > 512) {
          try { client.close(1008); } catch {}
          return cleanup();
        }
        let req;
        try { req = JSON.parse(payload); } catch {
          try { client.close(1008); } catch {}
          return cleanup();
        }
        if (req?.action === 'list') {
          send(client, JSON.stringify([...this.rooms.values()].map(r => ({
            id: r.id, name: r.name, players: r.guests.size + 1, max: 8,
          }))));
          clearTimeout(timeout);
          try { client.close(1000); } catch {}
          return;
        }
        if (req?.action === 'host' && this.rooms.size < 32 && Number.isInteger(req.owner)
            && (req.owner | 0) === req.owner && typeof req.name === 'string'
            && /^[\p{L}\p{M}0-9_]{1,16}$/u.test(req.name)) {
          room = {
            id: ++this.nextId,
            name: req.name,
            owner: req.owner,
            key: makeKey(),
            host: client,
            guests: new Map(),
          };
          this.rooms.set(room.id, room);
          id = 0;
        } else {
          const target = this.rooms.get(req?.id);
          if (!target || req.action !== 'join' || req.key !== target.key
              || target.host.readyState !== 1 || target.guests.size >= 7) {
            try { client.close(1008); } catch {}
            return cleanup();
          }
          room = target;
          id = 1;
          while (room.guests.has(id)) id++;
          room.guests.set(id, client);
        }
        clearTimeout(timeout);
        send(client, JSON.stringify({ id, channel: room.id, owner: room.owner, key: id ? undefined : room.key }));
        return;
      }

      // [guest id, connection id, operation, channel/stage offset, ...payload]
      if (!(payload instanceof ArrayBuffer) || payload.byteLength > 2 ** 20) {
        try { client.close(1008); } catch {}
        return cleanup();
      }
      const data = new Uint8Array(payload);
      if (data.length < 4 || data[1] === 0 || data[2] > 2 || data[3] > 4
          || (data[2] !== 1 && data.length !== 4) || (!id && data[2] === 0)) {
        try { client.close(1008); } catch {}
        return cleanup();
      }
      if (id) {
        data[0] = id;
        send(room.host, data);
      } else {
        send(room.guests.get(data[0]), data);
      }
    });
  }
}

export default {
  fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === '/channel') {
      const stub = env.LOBBY.get(env.LOBBY.idFromName('global'));
      return stub.fetch(request);
    }
    return new Response('GA2-ZXD44 Room Relay', { status: 200 });
  },
};
