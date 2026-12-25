import { randomBytes } from 'node:crypto';
import { BlockList } from 'node:net';
import { WebSocketServer, WebSocket } from 'ws';

// The game protocol assumes trusted players. Only admit loopback, private LAN
// and shared IPv4 addresses (e.g. a private Tailscale network).
const local = new BlockList();
for (const [network, prefix] of [['127.0.0.0',8],['10.0.0.0',8],['172.16.0.0',12],
                                ['192.168.0.0',16],['100.64.0.0',10]]) {
  local.addSubnet(network, prefix);
}
local.addAddress('::1','ipv6');
export function localClient(socket) {
  return local.check(socket.remoteAddress, socket.remoteFamily === 'IPv6' ? 'ipv6' : 'ipv4');
}

// A temporary room carries game frames only. No files, arbitrary target addresses or database ports.
export function serveRooms(server) {
  const rooms = new Map();
  let nextId = 0;
  const ws = new WebSocketServer({ server, path:'/channel', maxPayload: 2 ** 20,
    verifyClient: ({ origin, req }) => localClient(req.socket) &&
      (origin === 'http://' + req.headers.host || origin === 'https://' + req.headers.host) });
  ws.on('connection', client => {
    let room, id;
    const timeout = setTimeout(() => client.terminate(), 8000);
    const send = (to, data) => {
      if (to?.readyState !== WebSocket.OPEN) return;
      if (to.bufferedAmount > 4 * 2 ** 20) to.terminate();
      else to.send(data);
    };
    client.on('error', () => client.terminate());
    client.on('message', (data, binary) => {
      if (!room) {
        if (binary || data.length > 512) return client.close(1008);
        let request;
        try { request = JSON.parse(data.toString()); } catch { return client.close(1008); }
        if (request?.action === 'list') {
          send(client,JSON.stringify([...rooms.values()].map(r => ({
            id:r.id, name:r.name, players:r.guests.size+1, max:8
          }))));
          return client.close();
        }
        if (request?.action === 'host' && rooms.size < 32 && Number.isInteger(request.owner)
            && (request.owner|0) === request.owner && typeof request.name === 'string'
            && /^[\p{L}\p{M}0-9_]{1,16}$/u.test(request.name)) {
          room = { id:++nextId, name:request.name, owner:request.owner,
            key:randomBytes(9).toString('base64url'), host:client, guests:new Map() };
          rooms.set(room.id,room);
          id = 0;
        } else {
          const target = rooms.get(request?.id);
          if (!target || request.action !== 'join' || request.key !== target.key ||
              target.host.readyState !== WebSocket.OPEN || target.guests.size >= 7) return client.close(1008);
          room = target;
          id = 1;
          while (room.guests.has(id)) id++;
          room.guests.set(id,client);
        }
        clearTimeout(timeout);
        send(client, JSON.stringify({ id, channel:room.id, owner:room.owner, key:id ? undefined : room.key }));
        return;
      }
      // [guest id, connection id, operation, channel/stage offset, ...payload]
      if (!binary || data.length < 4 || data[1] === 0 || data[2] > 2 || data[3] > 4 ||
          (data[2] !== 1 && data.length !== 4) || (!id && data[2] === 0)) return client.close(1008);
      if (id) { data[0] = id; send(room.host,data); }
      else send(room.guests.get(data[0]),data);
    });
    client.on('close', () => {
      clearTimeout(timeout);
      if (!room) return;
      if (id) {
        room.guests.delete(id);
        send(room.host,Buffer.from([id,0,3,0]));
      } else {
        rooms.delete(room.id);
        for (const guest of room.guests.values()) guest.close(1001);
      }
    });
  });
}
