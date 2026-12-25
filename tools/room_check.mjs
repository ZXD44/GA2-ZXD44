// Run with node tools/room_check.mjs. Only touches an ephemeral loopback server.
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { createServer } from 'node:http';
import { WebSocket } from 'ws';
import { serveRooms, localClient } from '../server/rooms.mjs';

for (const remoteAddress of ['127.0.0.1','10.0.1.2','172.31.1.1','192.168.9.1','100.64.0.1'])
  assert.ok(localClient({remoteAddress}));
for (const remoteAddress of ['203.0.113.1','172.32.1.1','100.128.1.1'])
  assert.ok(!localClient({remoteAddress}));

const server = createServer();
serveRooms(server);
server.listen(0, '127.0.0.1');
await once(server, 'listening');
const origin = 'http://127.0.0.1:' + server.address().port;
const sockets = [];
async function open(key) {
  const s = new WebSocket(origin.replace('http:', 'ws:') + '/channel', { origin });
  sockets.push(s);
  await once(s, 'open');
  s.send(JSON.stringify(key));
  return s;
}
const message = async s => (await once(s, 'message', { signal:AbortSignal.timeout(2500) }))[0];
try {
  const host = await open({action:'host',owner:-123,name:'Player'});
  const {key,channel} = JSON.parse(await message(host));
  const list = async () => JSON.parse(await message(await open({action:'list'})));
  assert.deepEqual(await list(),[{id:channel,name:'Player',players:1,max:8}]);
  const join = {action:'join',id:channel,key};
  const invalid = await open({...join,key:'wrong'});
  assert.equal((await once(invalid,'close'))[0],1008);
  const guest = await open(join);
  assert.deepEqual(JSON.parse(await message(guest)),{id:1,channel,owner:-123});
  assert.equal((await list())[0].players,2);
  guest.send(Buffer.from([7,2,0,0]));
  assert.deepEqual([...await message(host)], [1,2,0,0]);
  host.send(Buffer.from([1,2,1,0,254,0,127]));
  assert.deepEqual([...await message(guest)], [1,2,1,0,254,0,127]);
  guest.send(Buffer.from([0,3,0,5]));
  assert.deepEqual([...await message(host)], [1,0,3,0]);
  const second = await open(join);
  await message(second);
  host.close();
  assert.equal((await once(second,'close'))[0],1001);
  assert.deepEqual(await list(),[]);
  console.log('PASS private directory, membership, key validation, peer isolation, frames, port limits and teardown');
} finally {
  for (const socket of sockets) socket.terminate();
  server.close();
}
