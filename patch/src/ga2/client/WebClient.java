package ga2.client;

import ga2.client.ui.WebLobby;
import ga2.client.ui.ShopBuyPanel;
import ga2.data.ShoppingData;
import ga2.stage.ui.StagePanel;
import ga2.stage.event.BasicAmpedEvent;
import ga2.data.UserData;
import ga2.data.StreetfightData;
import ga2.data.net.LoungeInfo;
import ga2.data.net.GameRoomInfo;
import ga2.data.net.GameRoomList;
import ga2.data.net.ChannelEvent;
import ga2.server.ChannelServer;
import ga2.setting.GameSetting;
import ga2.setting.FluidSetting;
import ga2web.WebRuntime;
import java.io.*;
import kotori.app.Console;
import kotori.data.ScriptModelData;
import kotori.kwt.Container;
import kotori.net.*;
import java.net.InetSocketAddress;
import kotori.scp.CPValue;

public final class WebClient extends GetAmped2 {
    private volatile ChannelServer host;
    private ga2.stage.StageConnector presented;
    private int players;
    private int alive;
    private int lastMode = -1;
    private static native int pick(int[] name);
    private static native void stageReady(int mode, int players, int alive);
    private static native int destination();
    private static native byte[] pendingSkin();
    private static native void skinStatus(boolean ok);
    private static native String pendingChat();
    private static native int pendingEmote();
    private static native void onChat(String sender, String text);
    private static native void returnToLogin();
    private static native String profile();
    private static native byte[] cloudLoadSave();
    private static native void cloudSaveData(String name, byte[] data);
    private static native byte[] cloudLoadSkin(int sid);
    private static native void cloudSaveSkin(int sid, byte[] data);
    private static native void machine(int id, int price, int currency);

    public static void chatReceived(String sender, String text) {
        if (text != null && !text.isEmpty()) onChat(sender == null ? "" : sender, text);
    }

    public static void returnToWebLogin() {
        returnToLogin();
    }

    @Override public void errorLogout(Exception ex) {
        if (ex != null) ex.printStackTrace();
        returnToLogin();
    }

    @Override public int getConnectID() { return entryid; }

    public static void main(String[] args) {
        try {
            System.setProperty("user.home", "/files");
            System.setProperty("ga2.reso", "0");
            System.setProperty("ga2.hangwatch", "off");
            javax.imageio.ImageIO.setUseCache(false);
            for (String path : new String[]{"bin/cache", "doc", "lang", "server/userdb/getflix2"}) {
                File dir = new File("/files", path);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot open " + dir);
            }
            try (var in = new FileInputStream("/app/game/lang/tw.txt");
                 var out = new FileOutputStream("/files/lang/tw.txt")) { in.transferTo(out); }
            ScriptModelData.ignorecompressedsource = true;
            CPValue.usestaticconsts = true;
            ga2 = new WebClient();
            ga2.entranceip = new String[]{"127.0.0.1"};
            System.out.println("[web] loading GetFlix2");
            ga2.appmain(Console.getConsole(), new String[]{"-kxrres", "-kxrgs"});
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    @Override void startUp() {
        userdata = UserData.getEmpty();
        Container panel = new Container();
        panel.setRect(0, 0, root.bnd.w, root.bnd.h);
        WebLobby lobby = new WebLobby();
        lobby.setRect(0, 0, root.bnd.w, root.bnd.h);
        panel.addFigure(lobby);
        root.exchangePanel(panel, 1);
        cons.setCursorVisible(true);
        System.out.println("[web] character select " + screenw + "x" + screenh + " GetFlix2 " + GameSetting.getSetting().version);
        new Thread(this::play, "Character selection").start();
    }

    private void play() {
        try {
            int[] input = new int[16];
            int choice = pick(input);
            while (choice >= 2 && !LocalTransport.joinRoom()) choice = pick(input);
            StringBuilder name = new StringBuilder();
            for (int ch : input) if (ch != 0) name.append((char)ch);
            boolean guest = choice >= 2;
            if (!guest) {
                ChannelServer.selectProfile(profile());
                ChannelServer.cloud = new ChannelServer.CloudSync() {
                    public byte[] loadSave() { return cloudLoadSave(); }
                    public void saveData(String n, byte[] d) { cloudSaveData(n, d); }
                    public byte[] loadSkin(int sid) { return cloudLoadSkin(sid); }
                    public void saveSkin(int sid, byte[] d) { cloudSaveSkin(sid, d); }
                };
            } else {
                ChannelServer.cloud = null;
            }
            var machines = FluidSetting.getSetting().gacha;
            for (int i = 0; i < machines.length; i++) {
                var m = machines[i];
                if (m != null) machine(i, m.price1, m.moneytype);
            }
            WebRuntime.joining(true);
            LocalTransport.start(guest);
            if (!guest) host = new ChannelServer(lanconengine);
            con = TCPConnection.openNewConnection(new InetSocketAddress("127.0.0.1", 8000), tcpconengine);
            con.connect();
            term = new Terminal();
            term.setTimeOut(90000);
            term.setCommandHandlerThreadPool(pool);
            term.addCommandHandler(new ClientCommandHandler(this));
            term.setConnection(con);
            userdata = (UserData)term.command("enter", (choice % 2) + name.toString());
            if (userdata == null || userdata.info == null) throw new IOException("Character unavailable");
            entryid = userdata.info.entryid;
            userid = userdata.userid;
            setLanPlay(true);
            setLoungeList((LoungeInfo[])term.command("get_lounges", null));
            gameroom = (GameRoomInfo)term.command("get_myroom", guest ? LocalTransport.owner() : userdata.info.useridhash);
            connectGameRoom(gameroom);
            while (true) {
                int next = destination();
                if (next >= 100) {
                    if (stagecon != null && stagecon.getStagePanel() instanceof StagePanel panel) {
                        if (next == 100) panel.selectMenu(0);
                        else if (next == 105) {
                            byte[] raw = pendingSkin();
                            if (raw != null && raw.length > 0) {
                                try {
                                    panel.selectMenu(-1);
                                    updateUserData(term.command("write_mydata", raw));
                                    if (stagecon.getPlayer() != null)
                                        stagecon.sendToServer(BasicAmpedEvent.create(stagecon.getPlayer().getID(), 110, userdata.info));
                                    skinStatus(true);
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                    skinStatus(false);
                                }
                            }
                        }
                        else if (next == 106) {
                            String text = pendingChat();
                            if (text != null && !text.isBlank() && stagecon.getPlayer() != null) {
                                String clean = text.trim();
                                if (clean.length() > 120) clean = clean.substring(0, 120);
                                var p = stagecon.getPlayer();
                                var m = new ga2.data.net.ChatMessage((byte)1, p.getEntryID(), clean);
                                stagecon.sendToServer(BasicAmpedEvent.create(p.getID(), 90, m));
                            }
                        }
                        else if (next == 107) {
                            int emo = pendingEmote();
                            if (emo > 0 && stagecon.getController() instanceof ga2.stage.PlayerController pc)
                                pc.setEmotion(emo);
                        }
                        else if (next == 103) panel.selectMenu(6);
                        else if (next >= 200 && next < 200 + machines.length && machines[next-200] != null)
                            panel.showGachaDialog(next-200, 0, next-200);
                        else if (next == 101) {
                            panel.selectMenu(-1);
                            var shop = new ShopBuyPanel(new ShoppingData());
                            shop.setUserData(userdata);
                            shop.init();
                            // shopbuy2.kwt has fixed 1280x720 coordinates, including the cart.
                            shop.p.sx = shop.p.sy = Math.min(1f, LookAndFeel.getLAF().getSizeDimension().x / 1280f);
                            shop.updateMatrix();
                            shop.show(root.getKWTManager());
                        }
                    }
                    continue;
                }
                WebRuntime.joining(true);
                if (next == 2 || next == 21 || next == 22 || next == 28 || next == 29) {
                    int gameId = next == 2 ? 0 : next - 20;
                    GameRoomInfo match;
                    if (guest) {
                        var rooms = getGameRoomList(GameRoomList.LISTID_TOURNAMENT);
                        for (var event : (ChannelEvent[])term.command("get_events", new int[]{2, rooms.getSeq()}))
                            rooms.processChannelEvent(event);
                        var room = rooms.getRoomInfoType(gameId);
                        match = room == null ? null : (GameRoomInfo)term.command("get_gameroominfo", room.ssid);
                    } else {
                        var req = new GameRoomInfo();
                        req.gameid = gameId;
                        match = (GameRoomInfo)term.command("make_room", req);
                    }
                    if (match == null) {
                        WebRuntime.joining(false);
                        LocalTransport.noMatch();
                    } else connectGameRoom(match, true);
                } else if (next == 14) {
                    connectMyRoom(guest ? LocalTransport.owner() : userdata.info.useridhash);
                } else if (next == 4) {
                    for (LoungeInfo info : loungelist) {
                        if (GameSetting.getSetting().getLounge(info.loungeid) instanceof StreetfightData) {
                            connectStreetFight(info);
                            break;
                        }
                    }
                } else if (next == 11) {
                    connectLounge(getLounge(3), -1);
                } else if (next == 12) {
                    connectLounge(getLounge(1), -1);
                } else if (next == 13) {
                    connectLounge(getLounge(2), -1);
                } else if (next == 31) {
                    GameRoomInfo match;
                    if (guest) {
                        match = (GameRoomInfo)term.command("get_gameroominfo", 8100);
                    } else {
                        var req = new GameRoomInfo();
                        req.gametype = GameRoomInfo.GAME_GUARDIAN;
                        match = (GameRoomInfo)term.command("make_room", req);
                    }
                    if (match == null) {
                        WebRuntime.joining(false);
                        LocalTransport.noMatch();
                    } else connectGameRoom(match, true);
                }
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            WebRuntime.joining(false);
            WebRuntime.saveWarning();
        }
    }

    @Override protected void process() {
        if (host != null) host.updateAllStage();
        super.process();
        var current = stagecon;
        if (current != null && current.getGameState() >= 2 && current.getPlayer() != null
                && current.getStagePanel() != null && current.getCamerawork() != null) {
            int count = current.getStage().getPlayerCount();
            int mode = current.getStage().getStageMode();
            int active = count;
            if (mode == 4) {
                active = 0;
                for (var model : current.getStage().getRealPlayers()) {
                    if (model == null) break;
                    var player = (ga2.stage.PlayerModel)model;
                    if (!player.isDead() && !player.isVanished()) active++;
                }
            }
            if (presented != current || lastMode != mode || players != count || alive != active) {
                presented = current;
                lastMode = mode;
                players = count;
                alive = active;
                WebRuntime.joining(false);
                if (host != null) LocalTransport.allowInvites(userdata.info.useridhash, userdata.info.name);
                stageReady(mode, count, alive);
                System.out.println("[web] GAME_READY mode=" + mode + " players=" + count + " alive=" + alive);
            }
        }
    }
}
