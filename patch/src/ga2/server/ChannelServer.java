package ga2.server;

import ga2.data.*;
import ga2.data.net.*;
import ga2.stage.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.*;
import kotori.io.ExternalizerInputStream;
import kotori.io.ExternalizerOutputStream;
import kotori.net.*;
import kotori.util.Clock;
import kotori.util.ThreadPool;

/** A room is hosted inside one browser. Only its owner's local character is persisted. */
public final class ChannelServer extends WebStages {
    public static final int ROOM = 1;
    private static final int ARENA = 8000;
    private static final int GUARDIAN = 8100;
    private final GameRoomList tournaments = new GameRoomList();
    private final GameRoomList guardians = new GameRoomList();
    private final Map<Integer,ChannelServerEntry> players = new HashMap<>();
    private final Map<Integer,byte[]> skins = new HashMap<>();
    private final TCPConnectionServer channel;
    private final StageServer room = new StageServer(new Stage());
    private int nextId;
    private int owner;
    private static File directory = new File("server/userdb/getflix2");

    public interface CloudSync {
        byte[] loadSave();
        void saveData(String name, byte[] data);
        byte[] loadSkin(int sid);
        void saveSkin(int sid, byte[] data);
    }
    public static volatile CloudSync cloud;

    public static void selectProfile(String id) throws IOException {
        if (id.isEmpty()) return;
        if (!id.matches("[a-f0-9]{32}")) throw new IOException("Invalid profile");
        directory = new File("server/userdb/getflix2", id);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot open profile");
    }

    private static void persist(UserData user) throws IOException {
        File save = new File(directory, "player-" + user.info.name + ".dat");
        File pending = new File(save.getPath() + ".tmp");
        File previous = new File(save.getPath() + ".bak");
        ByteArrayOutputStream buf = new ByteArrayOutputStream(32768);
        try (var out = new ExternalizerOutputStream(buf)) {
            out.writeObject(user);
        }
        byte[] raw = buf.toByteArray();
        java.nio.file.Files.write(pending.toPath(), raw);
        if (previous.exists() && !previous.delete()) throw new IOException("Cannot rotate character backup");
        if (!save.renameTo(previous)) throw new IOException("Cannot back up character");
        if (!pending.renameTo(save)) {
            if (!previous.renameTo(save)) throw new IOException("Character recovery needed from .bak");
            throw new IOException("Cannot update character");
        }
        if (cloud != null) {
            try { cloud.saveData(user.info.name, raw); }
            catch (Throwable ignored) {}
        }
    }

    public ChannelServer(ConnectionEngine engine) throws IOException {
        super(engine);
        setChannelServer(this);
        setThreadPool(new ThreadPool("GetFlix2 stages", 4));
        channel = new TCPConnectionServer(engine);
        channel.addConnectionServerListener(event -> {
            TCPConnection connection = (TCPConnection)event.getConnection();
            if (event.getID() == ConnectionServerEvent.ID_CONNECTED) {
                Terminal terminal = new Terminal();
                terminal.addCommandHandler(new Session(connection));
                terminal.setConnection(connection);
            } else if (connection.getAttachment() instanceof ChannelServerEntry entry) {
                synchronized (this) {
                    players.remove(entry.getEntryID());
                }
            }
        });
        channel.bind(new InetSocketAddress("127.0.0.1", 8000));
    }

    public synchronized ChannelServerEntry getEntry(int id) { return players.get(id); }
    public synchronized ChannelServerEntry getEntryUserHash(int id) {
        for (var p : players.values()) if (p.getUserData().info.useridhash == id) return p;
        return null;
    }
    public int getLastEventClock() { return Clock.time(); }
    @Override public void writeUserLog(UserLog log) {}

    public static UserData character(String name, int style, boolean local) throws Exception {
        if (!name.matches("[\\p{L}\\p{M}0-9_]{1,16}") || style < 0 || style > 1)
            throw new IllegalArgumentException("Invalid character");
        File save = new File(directory, "player-" + name + ".dat");
        if (local && cloud != null) {
            try {
                byte[] remote = cloud.loadSave();
                if (remote != null && remote.length > 0) {
                    try (var in = new ExternalizerInputStream(new ByteArrayInputStream(remote))) {
                        UserData loaded = (UserData)in.readObject();
                        if (name.equals(loaded.info.name)) {
                            unlockWardrobe(loaded.items);
                            applyGender(loaded, style);
                            File pending = new File(save.getPath() + ".tmp");
                            ByteArrayOutputStream buf = new ByteArrayOutputStream(32768);
                            try (var out = new ExternalizerOutputStream(buf)) { out.writeObject(loaded); }
                            java.nio.file.Files.write(pending.toPath(), buf.toByteArray());
                            File previous = new File(save.getPath() + ".bak");
                            if (previous.exists()) previous.delete();
                            if (save.exists()) save.renameTo(previous);
                            if (!pending.renameTo(save)) pending.delete();
                            return loaded;
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (local && !save.exists() && new File(save.getPath() + ".bak").exists())
            throw new IOException("Previous character backup present");
        if (local && save.exists()) {
            UserData loaded;
            try (var in = new ExternalizerInputStream(new BufferedInputStream(new FileInputStream(save), 32768))) {
                loaded = (UserData)in.readObject();
            }
            if (!name.equals(loaded.info.name)) throw new IOException("Character name mismatch");
            unlockWardrobe(loaded.items);
            if (applyGender(loaded, style)) persist(loaded);
            return loaded;
        }
        UserData user = UserData.getInitial((local ? "local-" : "guest-") + name, "", style, null);
        user.info.name = name;
        user.info.weapon = 0;
        unlockWardrobe(user.items);
        user.talkflags.setFlag(11, true);
        if (local) {
            File pending = new File(save.getPath() + ".tmp");
            ByteArrayOutputStream buf = new ByteArrayOutputStream(32768);
            try (var out = new ExternalizerOutputStream(buf)) { out.writeObject(user); }
            byte[] raw = buf.toByteArray();
            java.nio.file.Files.write(pending.toPath(), raw);
            if (save.exists() || !pending.renameTo(save)) throw new IOException("Cannot save character");
            if (cloud != null) {
                try { cloud.saveData(user.info.name, raw); }
                catch (Throwable ignored) {}
            }
        }
        return user;
    }

    private static boolean applyGender(UserData user, int sex) {
        if (user.sex == sex) return false;
        var preset = ga2.setting.GameSetting.getSetting().getNPCInfo(sex == 0 ? 0 : 1);
        if (preset != null) {
            user.info.style = preset.style;
            user.info.head = preset.head;
            user.info.face = preset.face;
            user.info.body = preset.body;
            user.info.skin = 0;
        }
        user.sex = sex;
        return true;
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

    private Object importSkin(UserData player, byte[] raw) throws AmpedException {
        if (raw.length == 0 || raw.length > 512 * 1024) throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        PlayerSkinCipherData pscd;
        try (var in = new ExternalizerInputStream(new ByteArrayInputStream(raw))) {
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
                next.style = (short)pscd.styleid();
            next.skin = sid;
            next.setPlayerSkinData(pscd);
            player.items = afterItems;
            player.info = next;
            if (player.info.useridhash == owner) {
                try {
                    File dir = new File(directory, "skins");
                    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot open skins dir");
                    java.nio.file.Files.write(new File(dir, sid + ".bin").toPath(), packed);
                    persist(player);
                    if (cloud != null) {
                        try { cloud.saveSkin(sid, packed); }
                        catch (Throwable ignored) {}
                    }
                } catch (IOException failure) {
                    player.items = beforeItems;
                    player.info = beforeInfo;
                    throw new AmpedException(AmpedException.ERR_IO);
                }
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
                File f = new File(new File(directory, "skins"), sid + ".bin");
                if (f.isFile()) {
                    try {
                        data = java.nio.file.Files.readAllBytes(f.toPath());
                        synchronized (skins) { skins.put(sid, data); }
                    } catch (IOException ignored) {}
                } else if (cloud != null) {
                    try {
                        byte[] remote = cloud.loadSkin(sid);
                        if (remote != null && remote.length > 0 && remote.length <= 512 * 1024) {
                            File dir = f.getParentFile();
                            if (!dir.isDirectory()) dir.mkdirs();
                            java.nio.file.Files.write(f.toPath(), remote);
                            data = remote;
                            synchronized (skins) { skins.put(sid, data); }
                        }
                    } catch (Throwable ignored) {}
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
            UserInfo beforeInfo = player.info;
            UserShortcuts.AvatorShortcut[] beforeSc = player.shortcuts == null ? null : player.shortcuts.avatorsc;
            UserQuest beforeQuest = player.quest;
            UserInfo updatedInfo = null;
            UserShortcuts updatedSc = null;
            UserQuest updatedQuest = null;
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
                } else if (part instanceof UserShortcuts.AvatorShortcut[] sc && sc.length <= 32) {
                    if (player.shortcuts == null) player.shortcuts = new UserShortcuts();
                    player.shortcuts.avatorsc = sc;
                    updatedSc = player.shortcuts;
                } else if (part instanceof UserQuest req) {
                    UserQuest next = (UserQuest)req.clone();
                    next.checkAllQuest();
                    updatedQuest = next;
                }
            }
            if (updatedInfo != null) player.info = updatedInfo;
            if (updatedQuest != null) player.quest = updatedQuest;
            if ((updatedInfo != null || updatedSc != null || updatedQuest != null) && player.info.useridhash == owner) {
                try {
                    persist(player);
                } catch (IOException failure) {
                    player.info = beforeInfo;
                    player.quest = beforeQuest;
                    if (player.shortcuts != null) player.shortcuts.avatorsc = beforeSc;
                    throw new AmpedException(AmpedException.ERR_IO);
                }
            }
            int count = (updatedInfo != null ? 1 : 0) + (updatedSc != null ? 1 : 0) + (updatedQuest != null ? 1 : 0);
            if (count > 1) {
                var list = new java.util.ArrayList<Object>(count);
                if (updatedInfo != null) list.add(updatedInfo);
                if (updatedSc != null) list.add(updatedSc);
                if (updatedQuest != null) list.add(updatedQuest);
                return list.toArray();
            }
            return updatedInfo != null ? updatedInfo : updatedSc != null ? updatedSc : updatedQuest != null ? updatedQuest : player.info;
        }
    }

    @Override protected boolean canJoin(int peer, RemoteLoginInfo login) {
        var player = getEntry(login.entryid);
        if (player == null || player.peer != peer || login.conid != player.getConnectID()
                || login.uid != player.getUserData().info.useridhash) return false;
        if (login.stageserverid < ARENA) return true;
        var arena = getStageServer(login.stageserverid);
        return arena != null && arena.roominfo.state == GameRoomInfo.STATE_MATCHING
                && (arena.roominfo.isMember(login.entryid) || arena.roominfo.getMembersNum() < arena.roominfo.maxnum);
    }

    private synchronized ChannelServerEntry enter(String request, int peer) throws Exception {
        if (request.length() < 2 || players.size() >= 8) throw new IOException("Invalid room request");
        boolean host = owner == 0;
        if (peer < 0 || host && peer != 0) throw new IOException("Invalid room peer");
        UserData user = character(request.substring(1), request.charAt(0) - '0', host);
        if (getEntryUserHash(user.info.useridhash) != null) throw new IOException("Name in use");
        user.info.entryid = ++nextId;
        if (host) {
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
        var entry = new ChannelServerEntry(user, peer);
        players.put(nextId, entry);
        return entry;
    }

    // StageServerRunner.Basic emits GetFlix2 membership, master, settings and round events.
    public void updateGameRoom(ChannelEvent event) {
        if (event.roomlistid == GameRoomList.LISTID_TOURNAMENT) tournaments.sendChannelEvent(event);
        else if (event.roomlistid == GameRoomList.LISTID_GUARDIAN) guardians.sendChannelEvent(event);
    }

    private ChannelEvent[] roomEvents(Object arg) throws AmpedException {
        if (!(arg instanceof int[] ids) || ids.length > 16 || ids.length % 2 != 0)
            throw new AmpedException(AmpedException.ERR_INVALID_DATA);
        for (int i = 0; i < ids.length; i += 2) {
            if (ids[i] != 2) continue;
            var events = new ChannelEvent[101];
            return Arrays.copyOf(events, tournaments.getDiff(ids[i+1], events, 0));
        }
        return new ChannelEvent[0];
    }

    // One private room per mode (ARENA + gameid). Only the host creates them.
    private synchronized GameRoomInfo tournament(ChannelServerEntry entry, boolean create, Object arg)
            throws AmpedException {
        int ssid;
        int gameId = 0;
        if (create) {
            if (entry.peer != 0 || entry.getUserData().info.useridhash != owner || !(arg instanceof GameRoomInfo req))
                throw new AmpedException(AmpedException.ERR_INVALID_DATA);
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
                    var info = new GameRoomInfo();
                    info.gametype = GameRoomInfo.GAME_GUARDIAN;
                    info.addr = getAddressString();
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
                    var added = new ChannelEvent(ChannelEvent.ROOM_ADDED);
                    added.srcid = ssid;
                    added.argv = info;
                    added.roomlistid = arena.roomlistid;
                    updateGameRoom(added);
                }
            } else {
                if (req.gametype != GameRoomInfo.GAME_TOURNAMENT || req.subid != 0)
                    throw new AmpedException(AmpedException.ERR_INVALID_DATA);
                gameId = req.gameid;
                var td = ga2.setting.GameSetting.getSetting().getTournament(gameId);
                if (td == null || (gameId != 0 && gameId != 1 && gameId != 2 && gameId != 8 && gameId != 9))
                    throw new AmpedException(AmpedException.ERR_INVALID_DATA);
                ssid = ARENA + gameId;
                StageServer arena = getStageServer(ssid);
                if (arena == null) {
                    var info = new GameRoomInfo();
                    info.addr = getAddressString();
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
                    var added = new ChannelEvent(ChannelEvent.ROOM_ADDED);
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
        if (info.state != GameRoomInfo.STATE_MATCHING) return null;
        if (!info.isMember(entry.getEntryID()) && info.getMembersNum() >= info.maxnum) return null;
        return info;
    }

    private final class Session implements Terminal.CommandHandler {
        private final TCPConnection connection;
        private ChannelServerEntry entry;
        Session(TCPConnection connection) { this.connection = connection; }

        public int handleCommand(Terminal terminal, boolean immediate, int cmd, Object arg, Object[] ret) throws Exception {
            if (cmd == 3 && entry == null && arg instanceof String request) {
                entry = enter(request, LocalTransport.roomPeer(connection));
                connection.setAttachment(entry);
                ret[0] = entry.getUserData();
                return 1;
            }
            if (entry == null) throw new IOException("No character");
            entry.receiveCommand();
            UserData player = entry.getUserData();
            switch (cmd) {
                case 135 -> {
                    var machines = ga2.setting.FluidSetting.getSetting().gacha;
                    ret[0] = arg instanceof Integer id && id >= 0 && id < machines.length &&
                            machines[id] != null && machines[id].make(id).isFree(player);
                }
                case 120, 124 -> {
                    synchronized (player) {
                        UserItems before = player.items;
                        int lastFree = player.talkflags.getValue(139);
                        UserItems after = before.clone();
                        ret[0] = ShopTransactions.apply(player, after, cmd, arg);
                        player.items = after;
                        try {
                            if (player.info.useridhash == owner) persist(player);
                        } catch (IOException failure) {
                            player.items = before;
                            player.talkflags.setValue(139, lastFree);
                            throw new AmpedException(AmpedException.ERR_IO);
                        }
                    }
                }
                case 13 -> ret[0] = getSkins(arg);
                case 21 -> ret[0] = writeMyData(player, arg);
                case 26 -> {
                    synchronized (player) {
                        if (player.quest != null) player.quest.checkAllQuest();
                        if (player.info.useridhash == owner) {
                            try { persist(player); }
                            catch (IOException failure) { throw new AmpedException(AmpedException.ERR_IO); }
                        }
                        ret[0] = new Object[]{player.items, player.quest};
                    }
                }
                case 241 -> ret[0] = 0;
                case 248 -> {
                    synchronized (player) {
                        if (arg instanceof Integer floor && floor > player.talkflags.getValue(248)) {
                            player.talkflags.setValue(248, floor);
                            if (player.info.useridhash == owner) {
                                try { persist(player); }
                                catch (IOException failure) { throw new AmpedException(AmpedException.ERR_IO); }
                            }
                        }
                        ret[0] = Boolean.TRUE;
                    }
                }
                case 280 -> {
                    if (player.quest != null) player.quest.checkAllQuest();
                    ret[0] = player.quest;
                }
                case 283 -> ret[0] = new Object[0];
                case -7 -> ret[0] = System.currentTimeMillis();
                case -20 -> ret[0] = entry.getUserData();
                case -30 -> ret[0] = roomEvents(arg);
                case -33 -> ret[0] = destinations();
                case 128, 129 -> ret[0] = new Object[]{1};
                case 40, 271 -> ret[0] = tournament(entry, cmd == 40, arg);
                case 41 -> {
                    GameRoomInfo info = new GameRoomInfo();
                    info.gametype = GameRoomInfo.GAME_MYROOM;
                    info.ssid = ROOM;
                    info.addr = getAddressString();
                    info.name = getEntryUserHash(owner).getUserData().info.name;
                    info.maxnum = 8;
                    synchronized (ChannelServer.this) {
                        info.members = players.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
                    }
                    ret[0] = info;
                }
                default -> { return -1; }
            }
            return 1;
        }
    }
}
