package kotori.net;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.util.HashMap;

/** The host uses local channels. Invited guests use the same framing over a room socket. */
public final class LocalTransport {
    private static final HashMap<Integer, TCPConnectionServer> servers = new HashMap<Integer, TCPConnectionServer>();
    private static final HashMap<TCPConnection, TCPConnection> peers = new HashMap<TCPConnection, TCPConnection>();
    private static int nextPort = 49152;
    private static final HashMap<Integer, TCPConnection> remote = new HashMap<Integer, TCPConnection>();
    private static final HashMap<TCPConnection, Integer> routes = new HashMap<TCPConnection, Integer>();
    private static boolean guest, running;
    private static int sequence;
    private static native int nextPacket();
    private static native void readPacket(byte[] bytes);
    private static native boolean sendPacket(int route, int op, int port, byte[] bytes);
    public static native boolean joinRoom();
    public static native void noMatch();
    public static native void allowInvites(int owner, String name);
    public static native int owner();
    private static native void leaveRoom();

    public static synchronized void leave() {
        leaveRoom();
        guest = false;
        TCPConnection[] clients = remote.values().toArray(new TCPConnection[remote.size()]);
        remote.clear();
        routes.clear();
        for (TCPConnection c : clients) closeAfterData(c);
    }

    public static synchronized void start(boolean asGuest) {
        guest = asGuest;
        if (running) return;
        running = true;
        Thread pump = new Thread("Room packets") {
            public void run() {
                while (true) {
                    int size = nextPacket();
                    try {
                        if (size < 4) { Thread.sleep(10); continue; }
                        byte[] packet = new byte[size];
                        readPacket(packet);
                        receive(packet);
                    } catch (Exception error) { error.printStackTrace(); }
                }
            }
        };
        pump.setDaemon(true);
        pump.start();
    }

    private static void route(int id, TCPConnection client) {
        remote.put(id, client);
        routes.put(client, id);
    }

    public static synchronized boolean connectGuest(TCPConnection client) throws IOException {
        if (!guest) return false;
        int port = ((InetSocketAddress)client.addr).getPort() - 8000;
        if (port < 0 || port > 4) throw new IOException("Not a game channel");
        int id = sequence = sequence % 255 + 1;
        if (remote.containsKey(id) || !sendPacket(id, 0, port, null)) throw new IOException("Room is unavailable");
        route(id, client);
        System.out.println("[web] joined port " + (port + 8000));
        return true;
    }

    private static synchronized void receive(byte[] bytes) throws IOException {
        int player = bytes[0] & 255;
        int id = (guest ? 0 : player << 8) | (bytes[1] & 255);
        int op = bytes[2];
        if (op == 3) {
            Integer[] ids = remote.keySet().toArray(new Integer[remote.size()]);
            for (Integer key : ids) if (guest || (key >> 8) == player) {
                TCPConnection closed = remote.remove(key);
                routes.remove(closed);
                closeAfterData(closed);
            }
            return;
        }
        TCPConnection c = remote.get(id);
        if (!guest && op == 0 && c == null && bytes[3] >= 0 && bytes[3] <= 4) {
            int port = 8000 + bytes[3];
            TCPConnectionServer server = servers.get(port);
            if (server == null) { sendPacket(id, 2, 0, null); return; }
            TCPConnection proxy = new TCPConnection(server.engine);
            proxy.addr = new InetSocketAddress("127.0.0.1", port);
            proxy.attachment = Integer.valueOf(id);
            proxy.connect();
        } else if (c != null && op == 1) {
            deliver(c, ByteBuffer.wrap(bytes,4,bytes.length-4));
        } else if (c != null && op == 2) {
            remote.remove(id);
            routes.remove(c);
            closeAfterData(c);
        }
    }

    public static synchronized void bind(TCPConnectionServer server, SocketAddress address) throws IOException {
        int port = ((InetSocketAddress)address).getPort();
        if (servers.containsKey(port)) throw new IOException("Local port already in use: " + port);
        server.addr = address;
        servers.put(port, server);
        System.out.println("[web] local listener " + port);
    }

    public static void closeServer(TCPConnectionServer server) {
        synchronized (LocalTransport.class) {
            if (server.addr == null) return;
            servers.remove(((InetSocketAddress)server.addr).getPort());
            server.addr = null;
        }
        Object[] clients;
        synchronized (server.clients) { clients = server.clients.toArray(); }
        for (Object c : clients) ((TCPConnection)c).close();
    }

    @SuppressWarnings("unchecked")
    public static synchronized TCPConnection connect(TCPConnection client) throws IOException {
        InetSocketAddress address = (InetSocketAddress)client.addr;
        TCPConnectionServer server = servers.get(address.getPort());
        if (server == null || address.getAddress() == null || !address.getAddress().isLoopbackAddress())
            throw new IOException("No local listener at " + address);
        TCPConnection accepted = new TCPConnection(server.engine);
        accepted.addr = new InetSocketAddress("127.0.0.1", nextPort++);
        if (nextPort > 65535) nextPort = 49152;
        accepted.initDataIO();
        synchronized (server.transeivers) {
            int[] channels = new int[server.transeivers.size()];
            server.transeivers.keys(channels);
            for (int ch : channels) accepted.registerTranseiver(ch, (Transeiver)server.transeivers.get(ch));
        }
        accepted.addConnectionListener(server.listener);
        synchronized (server.clients) { server.clients.add(accepted); }
        peers.put(client, accepted);
        peers.put(accepted, client);
        if (client.engine == server.engine && client.attachment instanceof Integer)
            route((Integer)client.attachment, accepted);
        return accepted;
    }

    public static void accept(TCPConnection endpoint) {
        TCPConnectionServer server;
        synchronized (LocalTransport.class) {
            server = servers.get(((InetSocketAddress)peers.get(endpoint).addr).getPort());
        }
        server.postEvent(0, endpoint);
        System.out.println("[web] local connection " + server.addr);
    }

    public static synchronized SocketAddress localAddress(TCPConnection c) {
        TCPConnection peer = peers.get(c);
        if (peer != null) return peer.addr;
        return routes.containsKey(c) ? new InetSocketAddress("127.0.0.1", 49152 + routes.get(c)) : null;
    }

    // The relay assigns a slot to each guest and reserves slot zero for the host.
    public static synchronized int roomPeer(NetConnection c) {
        if (!(c instanceof TCPConnection tc)) return -1;
        Integer route = routes.get(tc);
        return route != null ? route >>> 8 : peers.containsKey(tc) ? 0 : -1;
    }

    public static void disconnect(TCPConnection c) {
        TCPConnection peer;
        synchronized (LocalTransport.class) {
            Integer id = routes.remove(c);
            if (id != null) {
                remote.remove(id);
                sendPacket(id, 2, 0, null);
            }
            peer = peers.remove(c);
            if (peer != null) peers.remove(peer);
        }
        if (peer != null && peer.bbos != null) closeAfterData(peer);
    }

    // StageServer.testLogin writes its reply and immediately closes the connection.
    // Preserve FIFO order so the pending reply can reach TCPConnection.read first.
    private static void closeAfterData(final TCPConnection peer) {
        peer.engine.enqueue(new Runnable() {
            public void run() { if (peer.isConnected()) peer.closeInternal(); }
        });
    }

    // Preserve the original framing and serialization, including channel switches.
    // Deliver on the receiving engine, never recursively inside a sender's lock.
    public static int send(TCPConnection c, ByteBuffer buf) throws IOException {
        TCPConnection peer;
        Integer route;
        synchronized (LocalTransport.class) { peer = peers.get(c); route = routes.get(c); }
        if (peer == null && route == null) throw new IOException("Local connection closed");
        byte[] bytes = new byte[buf.remaining()];
        buf.get(bytes);
        if (route == null) deliver(peer, ByteBuffer.wrap(bytes));
        else if (!sendPacket(route, 1, 0, bytes)) throw new IOException("Room connection lost");
        return bytes.length;
    }

    private static void deliver(final TCPConnection peer, final ByteBuffer bytes) {
        peer.engine.enqueue(new Runnable() {
            public void run() {
                if (!peer.isConnected()) return;
                try { peer.addData(bytes); }
                catch (Exception error) { error.printStackTrace(); peer.close(); }
            }
        });
    }
}
