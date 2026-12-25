package ga2.server;

import ga2.android.AndroidPaths;
import ga2.data.*;
import ga2.data.net.*;
import ga2.stage.*;
import java.io.*;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.*;
import kotori.io.ExternalizerInputStream;
import kotori.io.ExternalizerOutputStream;
import kotori.net.*;
import kotori.util.Clock;
import kotori.util.ThreadPool;

/**
 * Embedded GetFlix2 66334 server listening natively on TCP 0.0.0.0:{7000,8000,8001}
 * so the authentic 2008 TitleScene Login -> ChannelSelect -> MyRoom works directly
 * over localhost, LAN, or Tailscale.
 */
public final class ChannelServer extends AndroidStages {
    public static final int ROOM = 1;
    public static final int ENTRANCE_PORT = 7000;
    public static final int CHANNEL_PORT = 8000;
    private static final int ARENA = 8000;
    private static final int GUARDIAN = 8100;

    private final GameRoomList tournaments = new GameRoomList();
    private final GameRoomList guardians = new GameRoomList();
    private final Map<Integer, ChannelServerEntry> players = new HashMap<>();
    private final Map<Integer, byte[]> skins = new HashMap<>();
    private final TCPConnectionServer entranceServer;
    private final TCPConnectionServer channelServer;
    private final StageServer room = new StageServer(new Stage());
    private int nextId;
    private int owner;
    private final String advertisedHost;

    private static File directory() {
        File dir = AndroidPaths.resolveFile("server/userdb/getflix2");
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    private static void persist(UserData user) throws IOException {
        File dir = directory();
        File save = new File(dir, "player-" + sanitizeName(user.info.name) + ".dat");
        File pending = new File(save.getPath() + ".tmp");
        File previous = new File(save.getPath() + ".bak");
        ByteArrayOutputStream buf = new ByteArrayOutputStream(32768);
        try (ExternalizerOutputStream out = new ExternalizerOutputStream(buf)) {
            out.writeObject(user);
        }
        java.nio.file.Files.write(pending.toPath(), buf.toByteArray());
        if (previous.exists()) previous.delete();
        if (save.exists() && !save.renameTo(previous)) {
            throw new IOException("Cannot back up character");
        }
        if (!pending.renameTo(save)) {
            if (previous.exists()) previous.renameTo(save);
            throw new IOException("Cannot update character");
        }
    }

    private static String sanitizeName(String raw) {
        if (raw == null || raw.isEmpty()) return "player";
        String clean = raw.replaceAll("[^\\p{L}\\p{M}0-9_\\-]", "_");
        return clean.length() > 16 ? clean.substring(0, 16) : clean;
    }

    public ChannelServer(ConnectionEngine engine, String advertisedHost) throws IOException {
        super(engine, advertisedHost != null && !advertisedHost.isEmpty() ? advertisedHost : "127.0.0.1");
        this.advertisedHost = advertisedHost != null && !advertisedHost.isEmpty() ? advertisedHost : "127.0.0.1";
        setChannelServer(this);
        setThreadPool(new ThreadPool("GetFlix2 stages", 4));

        ConnectionServerListener listener = event -> {
            TCPConnection connection = (TCPConnection) event.getConnection();
            if (event.getID() == ConnectionServerEvent.ID_CONNECTED) {
                Terminal terminal = new Terminal();
                terminal.addCommandHandler(new Session(connection));
                terminal.setConnection(connection);
            } else if (connection.getAttachment() instanceof ChannelServerEntry entry) {
                synchronized (ChannelServer.this) {
                    players.remove(entry.getEntryID());
                }
            }
        };

        entranceServer = new TCPConnectionServer(engine);
        entranceServer.addConnectionServerListener(listener);
        entranceServer.bind(new InetSocketAddress("0.0.0.0", ENTRANCE_PORT));

        channelServer = new TCPConnectionServer(engine);
        channelServer.addConnectionServerListener(listener);
        channelServer.bind(new InetSocketAddress("0.0.0.0", CHANNEL_PORT));

        System.out.println("[ChannelServer] Listening TCP 0.0.0.0:" + ENTRANCE_PORT
                + " / " + CHANNEL_PORT + " / 8001 (default host " + this.advertisedHost + ")");
    }

    @Override
    public void close() {
        try { entranceServer.close(); } catch (Throwable ignored) {}
        try { channelServer.close(); } catch (Throwable ignored) {}
        super.close();
    }

    private String localHostFor(TCPConnection c) {
        try {
            SocketAddress sa = c.getLocalSocketAddress();
            if (sa instanceof InetSocketAddress isa && isa.getAddress() != null) {
                String h = isa.getAddress().getHostAddress();
                if (h != null && !h.isEmpty() && !"0.0.0.0".equals(h) && !"::".equals(h)) {
                    return h;
                }
            }
        } catch (Throwable ignored) {}
        return advertisedHost;
    }

    private String remoteHostFor(TCPConnection c) {
        try {
            SocketAddress sa = c.getRemoteSocketAddress();
            if (sa instanceof InetSocketAddress isa && isa.getAddress() != null) {
                return isa.getAddress().getHostAddress();
            }
        } catch (Throwable ignored) {}
        return "127.0.0.1";
    }

    public synchronized ChannelServerEntry getEntry(int id) { return players.get(id); }

    public synchronized ChannelServerEntry getEntryUserHash(int id) {
        for (ChannelServerEntry p : players.values()) {
            if (p.getUserData().info.useridhash == id) return p;
        }
        return null;
    }

    public int getLastEventClock() { return Clock.time(); }

    @Override
    public void writeUserLog(UserLog log) {}

    public static UserData loadOrCreateUser(String userid, int style) throws Exception {
        String name = sanitizeName(userid);
        File save = new File(directory(), "player-" + name + ".dat");
        if (save.isFile()) {
            try (ExternalizerInputStream in = new ExternalizerInputStream(
                    new BufferedInputStream(new FileInputStream(save), 32768))) {
                UserData loaded = (UserData) in.readObject();
                unlockWardrobe(loaded.items);
                loaded.setTestFlags(loaded.talkflags);
                return loaded;
            } catch (Throwable t) {
                System.err.println("[ChannelServer] save load failed, recreating " + name + ": " + t);
            }
        }
        UserData user = UserData.getInitial(userid, "", style < 0 || style > 1 ? 0 : style, null);
        user.info.name = name;
        user.info.weapon = 0;
        unlockWardrobe(user.items);
        user.setTestFlags(user.talkflags);
        persist(user);
        return user;
    }

    private static void unlockWardrobe(UserItems items) {
        if (items.getSkinStock() < 50) items.putParam(UserItems.PRM_SKINSTOCK, 50);
        var set = ga2.setting.GameSetting.getSetting();
        unlockKind(items, UserItems.ITEM_STYLE, set.style);
        unlockKind(items, UserItems.ITEM_HEAD, set.head);
        unlockKind(items, UserItems.ITEM_FACE, set.face);
        unlockKind(items, UserItems.ITEM_BODY, set.body);
        unlockKind(items, UserItems.ITEM_DECORATION, set.deco);
        unlockKind(items, UserItems.ITEM_ACCESSORY, set.accs);
        unlockKind(items, UserItems.ITEM_WEAPON, set.weapon);
        unlockKind(items, UserItems.ITEM_EMOTION, set.emo);
    }

    private static void unlockKind(UserItems items, byte kind, AmpedItem[] catalog) {
        if (catalog == null) return;
        int num = UserItems.hasNumber(kind) ? 50 : 0;
        for (int i = 0; i < catalog.length; i++) {
            if (catalog[i] == null || catalog[i].isPrivately() || items.hasItem(kind, i)) continue;
            try { items.addItem(new UserItems.Item(kind, i, num)); } catch (Exception ignored) {}
        }
    }

    private synchronized ChannelServerEntry bindEntry(UserData user, String remoteAddr) throws IOException {
        ChannelServerEntry existing = getEntryUserHash(user.info.useridhash);
        if (existing != null) {
            return existing;
        }
        if (players.size() >= 8) throw new IOException("Server full");
        user.info.entryid = ++nextId;
        if (owner == 0) {
            MyRoomData.WithUserData data = new MyRoomData.WithUserData();
            data.userdata = user;
            data.myroomdata = new MyRoomData();
            data.myroomdata.owneruid = user.info.useridhash;
            data.myroomdata.setting.mycomment = user.info.name;
            room.setupMyRoom(data);
            room.setAutoShutdown(0);
            room.bindServer(this, ROOM);
            owner = user.info.useridhash;
        }
        ChannelServerEntry entry = new ChannelServerEntry(user, remoteAddr);
        players.put(user.info.entryid, entry);
        return entry;
    }

    @Override
    protected boolean canJoin(RemoteLoginInfo login) {
        ChannelServerEntry player = getEntry(login.entryid);
        if (player == null || login.conid != player.getConnectID()
                || login.uid != player.getUserData().info.useridhash) return false;
        if (login.stageserverid < ARENA) return true;
        StageServer arena = getStageServer(login.stageserverid);
        return arena != null && arena.roominfo.state == GameRoomInfo.STATE_MATCHING
                && (arena.roominfo.isMember(login.entryid) || arena.roominfo.getMembersNum() < arena.roominfo.maxnum);
    }

    public void updateGameRoom(ChannelEvent event) {
        if (event.roomlistid == GameRoomList.LISTID_TOURNAMENT) tournaments.sendChannelEvent(event);
        else if (event.roomlistid == GameRoomList.LISTID_GUARDIAN) guardians.sendChannelEvent(event);
    }

    private ChannelEvent[] roomEvents(Object arg) {
        if (!(arg instanceof int[] ids) || ids.length > 16 || ids.length % 2 != 0) {
            return new ChannelEvent[0];
        }
        ArrayList<ChannelEvent> combined = new ArrayList<>();
        ChannelEvent[] buf = new ChannelEvent[101];
        for (int i = 0; i < ids.length; i += 2) {
            int listId = ids[i];
            int seq = ids[i + 1];
            int count = 0;
            if (listId == 2) count = tournaments.getDiff(seq, buf, 0);
            else if (listId == 3) count = guardians.getDiff(seq, buf, 0);
            for (int j = 0; j < count; j++) {
                if (buf[j] != null) combined.add(buf[j]);
            }
        }
        return combined.toArray(new ChannelEvent[0]);
    }

    private Object handleGetMyData(UserData player, Object arg) {
        if (arg instanceof int[] masks) {
            Object[] out = new Object[masks.length];
            for (int i = 0; i < masks.length; i++) {
                out[i] = myDataPart(player, masks[i]);
            }
            return out;
        }
        if (arg instanceof Integer mask) {
            if (mask == 0) return player.info;
            return myDataPart(player, mask);
        }
        return player;
    }

    private Object myDataPart(UserData player, int mask) {
        switch (mask) {
            case -1: return player.info;
            case 0: return player;
            case 1: return player.items;
            case 11: return Boolean.TRUE;
            case 12: return player.talkflags;
            case 13: return new Object[]{Boolean.FALSE, ""};
            default: return player;
        }
    }

    private Object importSkin(UserData player, byte[] raw) throws AmpedException {
        if (raw.length == 0 || raw.length > 512 * 1024) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        PlayerSkinCipherData pscd;
        try (ExternalizerInputStream in = new ExternalizerInputStream(new ByteArrayInputStream(raw))) {
            Object obj = in.readObject();
            if (obj instanceof byte[] b) obj = kotori.util.KotoriUtil.uncompress(b);
            if (obj instanceof PlayerSkinData psd) pscd = PlayerSkinCipherData.getPlayerSkinCipherData(psd);
            else if (obj instanceof PlayerSkinCipherData c) pscd = c;
            else throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        } catch (AmpedException e) {
            throw e;
        } catch (Exception e) {
            throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        }
        if (pscd == null || pscd.isPrivately()) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        byte[] packed = kotori.util.KotoriUtil.compress(pscd);
        int sid = 100000 + (Arrays.hashCode(packed) & 0x0FFFFFFF);
        synchronized (skins) { skins.put(sid, packed); }
        synchronized (player) {
            UserInfo beforeInfo = player.info;
            UserItems beforeItems = player.items;
            UserItems afterItems = beforeItems.clone();
            if (afterItems.getSkinStock() < 50) afterItems.putParam(UserItems.PRM_SKINSTOCK, 50);
            if (!afterItems.hasItem(UserItems.ITEM_SKIN, sid))
                afterItems.addItem(new UserItems.Item(UserItems.ITEM_SKIN, sid, 0));
            UserInfo next = beforeInfo.clone();
            if (pscd.styleid() > 0 && afterItems.hasItem(UserItems.ITEM_STYLE, pscd.styleid()))
                next.style = (short) pscd.styleid();
            next.skin = sid;
            next.setPlayerSkinData(pscd);
            player.items = afterItems;
            player.info = next;
            try {
                File dir = new File(directory(), "skins");
                if (!dir.isDirectory()) dir.mkdirs();
                java.nio.file.Files.write(new File(dir, sid + ".bin").toPath(), packed);
                persist(player);
            } catch (IOException failure) {
                player.items = beforeItems;
                player.info = beforeInfo;
                throw new AmpedException(AmpedException.ERR_IO);
            }
            return new Object[]{player.items, player.info};
        }
    }

    private byte[][] getSkins(Object arg) throws AmpedException {
        if (!(arg instanceof int[] ids) || ids.length > 32)
            throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        byte[][] out = new byte[ids.length][];
        for (int i = 0; i < ids.length; i++) {
            int sid = ids[i];
            byte[] data;
            synchronized (skins) { data = skins.get(sid); }
            if (data == null && sid >= 100000) {
                File f = new File(new File(directory(), "skins"), sid + ".bin");
                if (f.isFile()) {
                    try {
                        data = java.nio.file.Files.readAllBytes(f.toPath());
                        synchronized (skins) { skins.put(sid, data); }
                    } catch (IOException ignored) {}
                }
            }
            out[i] = data;
        }
        return out;
    }

    private Object writeMyData(UserData player, Object arg) throws AmpedException {
        if (arg instanceof byte[] raw) return importSkin(player, raw);
        Object[] parts = arg instanceof Object[] arr ? arr : new Object[]{arg};
        synchronized (player) {
            UserInfo updatedInfo = null;
            UserShortcuts updatedSc = null;
            UserQuest updatedQuest = null;
            boolean dirty = false;
            for (Object part : parts) {
                if (part instanceof UserInfo req) {
                    UserInfo next = player.info.clone();
                    next.style = req.style;
                    next.head = req.head;
                    next.face = req.face;
                    next.body = req.body;
                    next.deco = req.deco;
                    next.accs = req.accs;
                    next.skill0 = req.skill0;
                    next.skill0_pow = req.skill0_pow;
                    next.skill1 = req.skill1;
                    next.skill2 = req.skill2;
                    next.skill3 = req.skill3;
                    next.weapon = req.weapon;
                    next.build = req.build;
                    next.stylelv = req.stylelv;
                    next.skin = req.skin;
                    next.voice = req.voice;
                    next.specialrank = req.specialrank;
                    if (req.comment != null && req.comment.length() <= 255) next.comment = req.comment;
                    if (!next.checkValidUpdate(player.info, player))
                        throw new AmpedException(AmpedException.ERR_INVALID_DATA);
                    updatedInfo = next;
                    dirty = true;
                } else if (part instanceof UserShortcuts.AvatorShortcut[] sc && sc.length <= 32) {
                    if (player.shortcuts == null) player.shortcuts = new UserShortcuts();
                    player.shortcuts.avatorsc = sc;
                    updatedSc = player.shortcuts;
                    dirty = true;
                } else if (part instanceof UserShortcuts.ChatShortcut[] cc && cc.length <= 32) {
                    if (player.shortcuts == null) player.shortcuts = new UserShortcuts();
                    player.shortcuts.chatsc = cc;
                    updatedSc = player.shortcuts;
                    dirty = true;
                } else if (part instanceof int[] emo && emo.length <= 32) {
                    if (player.shortcuts == null) player.shortcuts = new UserShortcuts();
                    player.shortcuts.emotionsc = emo;
                    updatedSc = player.shortcuts;
                    dirty = true;
                } else if (part instanceof UserNavigation navi) {
                    player.navi = navi;
                    dirty = true;
                } else if (part instanceof UserTalkFlags tf) {
                    player.talkflags = tf;
                    dirty = true;
                } else if (part instanceof UserQuest req) {
                    UserQuest next = (UserQuest) req.clone();
                    next.checkAllQuest();
                    updatedQuest = next;
                    dirty = true;
                } else if (part instanceof MyRoomData.Setting) {
                    dirty = true;
                }
            }
            if (updatedInfo != null) player.info = updatedInfo;
            if (updatedQuest != null) player.quest = updatedQuest;
            if (dirty) {
                try { persist(player); }
                catch (IOException failure) { throw new AmpedException(AmpedException.ERR_IO); }
            }
            return updatedInfo != null ? updatedInfo : updatedSc != null ? updatedSc : updatedQuest != null ? updatedQuest : player.info;
        }
    }

    private synchronized GameRoomInfo tournament(ChannelServerEntry entry, String host, boolean create, Object arg)
            throws AmpedException {
        int ssid;
        if (create) {
            if (!(arg instanceof GameRoomInfo req)) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
            if (req.gametype == GameRoomInfo.GAME_GUARDIAN) {
                int endlessEid = -1;
                var eps = ga2.setting.GameSetting.getSetting().getGuardian().episode;
                for (int i = 0; i < eps.length; i++) {
                    if (eps[i] != null && eps[i].isDungeonEndless()) { endlessEid = i; break; }
                }
                if (endlessEid < 0) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
                ssid = GUARDIAN;
                StageServer arena = getStageServer(ssid);
                if (arena == null) {
                    GameRoomInfo info = new GameRoomInfo();
                    info.gametype = GameRoomInfo.GAME_GUARDIAN;
                    info.addr = "tcp:" + host + ":8001";
                    info.ssid = ssid;
                    info.gameid = endlessEid;
                    info.name = entry.getUserData().info.name;
                    info.maxnum = 4;
                    info.setGrade(entry.getUserData().info);
                    arena = new StageServer(new Stage());
                    arena.roominfo = info;
                    arena.roomlistid = GameRoomList.LISTID_GUARDIAN;
                    arena.setupGuardian(endlessEid, false);
                    arena.getStage().roominfo = info;
                    arena.setAutoShutdown(0);
                    arena.bindServer(this, ssid);
                    ChannelEvent added = new ChannelEvent(ChannelEvent.ROOM_ADDED);
                    added.srcid = ssid;
                    added.argv = info;
                    added.roomlistid = arena.roomlistid;
                    updateGameRoom(added);
                }
            } else {
                int gameId = req.gameid;
                var td = ga2.setting.GameSetting.getSetting().getTournament(gameId);
                if (td == null) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
                ssid = ARENA + gameId;
                StageServer arena = getStageServer(ssid);
                if (arena == null) {
                    GameRoomInfo info = new GameRoomInfo();
                    info.addr = "tcp:" + host + ":8001";
                    info.ssid = ssid;
                    info.gameid = gameId;
                    info.name = entry.getUserData().info.name;
                    info.maxnum = Math.min(8, td.maxplayers);
                    info.setGrade(entry.getUserData().info);
                    arena = new StageServer(new Stage());
                    arena.roominfo = info;
                    arena.roomlistid = GameRoomList.LISTID_TOURNAMENT;
                    arena.setupTournament(info.gameid, info.subid, info.maxnum, false, false, null);
                    arena.getStage().roominfo = info;
                    arena.setAutoShutdown(0);
                    arena.bindServer(this, ssid);
                    ChannelEvent added = new ChannelEvent(ChannelEvent.ROOM_ADDED);
                    added.srcid = ssid;
                    added.argv = info;
                    added.roomlistid = arena.roomlistid;
                    updateGameRoom(added);
                }
            }
        } else {
            if (!(arg instanceof Integer id) || id < ARENA) return null;
            ssid = id;
        }
        StageServer arena = getStageServer(ssid);
        if (arena == null) return null;
        GameRoomInfo info = arena.roominfo;
        info.addr = "tcp:" + host + ":8001";
        if (info.state != GameRoomInfo.STATE_MATCHING) return null;
        if (!info.isMember(entry.getEntryID()) && info.getMembersNum() >= info.maxnum) return null;
        return info;
    }

    private final class Session implements Terminal.CommandHandler {
        private final TCPConnection connection;
        private ChannelServerEntry entry;
        private UserData loggedUser;

        Session(TCPConnection connection) {
            this.connection = connection;
        }

        private UserData activeUser() {
            return entry != null ? entry.getUserData() : loggedUser;
        }

        public int handleCommand(Terminal terminal, boolean immediate, int cmd, Object arg, Object[] ret) throws Exception {
            if (entry != null) entry.receiveCommand();
            String host = localHostFor(connection);
            switch (cmd) {
                case 177 -> { // login
                    String uid = arg instanceof Object[] a && a.length > 0 && a[0] instanceof String s ? s : "player";
                    loggedUser = loadOrCreateUser(uid, 0);
                    System.out.println("[ChannelServer] login uid=" + loggedUser.userid + " from " + remoteHostFor(connection));
                    ret[0] = new Object[]{0, loggedUser.userid, 1, 0, 0, null};
                    return 1;
                }
                case 285 -> { // account_registration
                    String uid = arg instanceof Object[] a && a.length > 0 && a[0] instanceof String s ? s : "player";
                    loggedUser = loadOrCreateUser(uid, 0);
                    ret[0] = Boolean.TRUE;
                    return 1;
                }
                case -31 -> { // get_channels
                    ChannelInfo ch = new ChannelInfo();
                    ch.chid = 1;
                    ch.chgroup = 0;
                    ch.chname = "GA2-ZXD44";
                    ch.addr = new InetSocketAddress(InetAddress.getByName(host), CHANNEL_PORT);
                    ch.chrate = Math.min(100, players.size() * 12);
                    ch.enabled = true;
                    ch.automatch_enable = true;
                    ch.guildbattle_enable = true;
                    ret[0] = new ChannelInfo[]{ch};
                    return 1;
                }
                case 3 -> { // enter channel
                    String uid;
                    if (arg instanceof Object[] a && a.length > 0 && a[0] instanceof String s) {
                        uid = s;
                    } else if (arg instanceof String s && s.length() >= 2) {
                        uid = s.substring(1);
                    } else if (loggedUser != null) {
                        uid = loggedUser.userid;
                    } else {
                        uid = "player";
                    }
                    if (loggedUser == null || !uid.equals(loggedUser.userid)) {
                        loggedUser = loadOrCreateUser(uid, 0);
                    }
                    entry = bindEntry(loggedUser, remoteHostFor(connection));
                    connection.setAttachment(entry);
                    ret[0] = new Object[]{entry.getConnectID(), entry.getUserData()};
                    return 1;
                }
                case -20 -> { // get_mydata
                    UserData u = activeUser();
                    if (u == null) return -1;
                    ret[0] = handleGetMyData(u, arg);
                    return 1;
                }
                case 46 -> { // get_myroomsetting
                    ret[0] = new MyRoomData.Setting();
                    return 1;
                }
                case 41 -> { // get_myroom
                    ChannelServerEntry ownerEntry = getEntryUserHash(owner);
                    GameRoomInfo info = new GameRoomInfo();
                    info.gametype = GameRoomInfo.GAME_MYROOM;
                    info.ssid = ROOM;
                    info.addr = "tcp:" + host + ":8001";
                    info.name = ownerEntry != null ? ownerEntry.getUserData().info.name : "MyRoom";
                    info.maxnum = 8;
                    synchronized (ChannelServer.this) {
                        info.members = players.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
                    }
                    ret[0] = info;
                    return 1;
                }
                case -33 -> { ret[0] = destinationsForHost(host); return 1; }
                case -30 -> { ret[0] = roomEvents(arg); return 1; }
                case -7 -> { ret[0] = System.currentTimeMillis(); return 1; }
                case -8 -> { ret[0] = 1; return 1; }
                case -9, 9, -37 -> { ret[0] = null; return 1; }
                case -6, 283 -> { ret[0] = new Object[0]; return 1; }
                case -12 -> { ret[0] = new int[0]; return 1; }
                case 10, 11 -> { ret[0] = new UserInfo[0]; return 1; }
                case 13 -> { ret[0] = getSkins(arg); return 1; }
                case 21 -> {
                    UserData u = activeUser();
                    if (u == null) return -1;
                    ret[0] = writeMyData(u, arg);
                    return 1;
                }
                case 26 -> {
                    UserData u = activeUser();
                    if (u == null) return -1;
                    synchronized (u) {
                        if (u.quest != null) u.quest.checkAllQuest();
                        try { persist(u); } catch (IOException e) { throw new AmpedException(AmpedException.ERR_IO); }
                        ret[0] = new Object[]{u.items, u.quest};
                    }
                    return 1;
                }
                case 40, 271 -> {
                    if (entry == null) return -1;
                    ret[0] = tournament(entry, host, cmd == 40, arg);
                    return 1;
                }
                case 120, 124 -> {
                    UserData u = activeUser();
                    if (u == null) return -1;
                    synchronized (u) {
                        UserItems before = u.items;
                        int lastFree = u.talkflags.getValue(139);
                        UserItems after = before.clone();
                        ret[0] = ShopTransactions.apply(u, after, cmd, arg);
                        u.items = after;
                        try { persist(u); }
                        catch (IOException failure) {
                            u.items = before;
                            u.talkflags.setValue(139, lastFree);
                            throw new AmpedException(AmpedException.ERR_IO);
                        }
                    }
                    return 1;
                }
                case 135 -> {
                    UserData u = activeUser();
                    var machines = ga2.setting.FluidSetting.getSetting().gacha;
                    ret[0] = u != null && arg instanceof Integer id && id >= 0 && id < machines.length
                            && machines[id] != null && machines[id].make(id).isFree(u);
                    return 1;
                }
                case 100 -> { ret[0] = new MailMessage[0]; return 1; }
                case -142 -> { ret[0] = new PartyInfo[0]; return 1; }
                case 131, 132 -> { ret[0] = new Object[0]; return 1; }
                case 253 -> { ret[0] = ""; return 1; }
                case 175 -> { ret[0] = Boolean.TRUE; return 1; }
                case 272 -> { ret[0] = remoteHostFor(connection); return 1; }
                case 300 -> { ret[0] = System.currentTimeMillis(); return 1; }
                case -39 -> {
                    UserData u = activeUser();
                    if (u != null && arg instanceof Integer cond) {
                        synchronized (u) { u.info.condition = cond.byteValue(); }
                    }
                    ret[0] = null;
                    return 1;
                }
                case -50, -53, -57 -> { ret[0] = null; return 1; }
                case 47 -> { ret[0] = Boolean.TRUE; return 1; }
                case 107, 181 -> { ret[0] = Boolean.FALSE; return 1; }
                case 128, 129 -> { ret[0] = new Object[]{1}; return 1; }
                case 176, 4, 5, 23, -49, 182, 241, 254, 257, 258, 261, 278, 289 -> { ret[0] = 0; return 1; }
                case 248 -> {
                    UserData u = activeUser();
                    if (u != null && arg instanceof Integer floor && floor > u.talkflags.getValue(248)) {
                        synchronized (u) {
                            u.talkflags.setValue(248, floor);
                            try { persist(u); } catch (IOException ignored) {}
                        }
                    }
                    ret[0] = Boolean.TRUE;
                    return 1;
                }
                case 280 -> {
                    UserData u = activeUser();
                    if (u != null && u.quest != null) u.quest.checkAllQuest();
                    ret[0] = u != null ? u.quest : null;
                    return 1;
                }
                default -> {
                    System.out.println("[ChannelServer] unhandled cmd=" + cmd);
                    ret[0] = null;
                    return 1;
                }
            }
        }
    }
}
