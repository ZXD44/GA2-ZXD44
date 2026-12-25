import ga2.data.*;
import ga2.data.net.BuyGachaInfo;
import ga2.setting.*;
import ga2.data.net.GameRoomInfo;
import ga2.server.ChannelServer;
import java.io.File;
import java.net.InetSocketAddress;
import kotori.net.*;

public class ChannelCheck {
    private static void purchases(Terminal client, UserData user, UserData server) throws Exception {
        FluidSetting fs = FluidSetting.getSetting();
        var gs = GameSetting.getSetting();
        GachaData machine = fs.gacha[0];
        System.out.println("Initial GM=" + user.items.getGameMoney() + " RM=" + user.items.getRealMoney()
                + " machine0 price=" + machine.price1 + " variation=" + machine.variation());
        int id = 0;
        for (var product : fs.shop.item) {
            if (product != null && product.kind != 10 && product.kind <= 18 && product.getMoneyType() == 0 && product.getPrice() > 0
                    && product.getPrice() <= user.items.getGameMoney() && product.usableDays <= 0
                    && !product.isPrivately() && !product.isConcurrentItem() && !product.isAddPriceItem()
                    && product.getState(user.items, user.info.getRank(true).idx, null, false) == 0) {
                long version = gs.shoplineupenabled ? gs.shoplineup.getVersion() : fs.updateTime_shop;
                try {
                    client.command("buy", new Object[]{version, new int[]{id,product.num,-1,1}});
                    throw new AssertionError("invalid cart accepted");
                } catch (ga2.data.net.AmpedException ex) {
                    if (ex.getErrorID() != 99 || server.items.getGameMoney() != user.items.getGameMoney()
                            || server.items.hasItem(product.kind, product.id)) throw ex;
                }
                var items = (UserItems)client.command("buy", new Object[]{version, new int[]{id,product.num}});
                if (!items.hasItem(product.kind, product.id)
                        || items.getGameMoney() != user.items.getGameMoney() - product.getPrice())
                    throw new AssertionError("shop purchase");
                System.out.println("PASS shop product=" + id + " GM=" + items.getGameMoney());
                if (user.info.entryid == 1) {
                    var reloaded = ChannelServer.character(user.info.name, 1, true);
                    if (!reloaded.items.hasItem(product.kind, product.id)
                            || reloaded.items.getGameMoney() != items.getGameMoney())
                        throw new AssertionError("owner inventory was not saved");
                    System.out.println("PASS reloaded owner inventory and balance");
                    return;
                }
                break;
            }
            ++id;
        }
        if (id == fs.shop.item.length) throw new AssertionError("no affordable shop product");
        var order = new BuyGachaInfo(0, 0, 0, 0, -1, 0, 0, 1, 0);
        try {
            client.command("gacha", new Object[]{fs.updateTime_gacha, order});
            throw new AssertionError("unfunded gacha accepted");
        } catch (ga2.data.net.AmpedException ex) {
            if (ex.getErrorID() != 97 || server.items.getRealMoney() != user.items.getRealMoney()) throw ex;
        }
        // Give only the ephemeral test guest enough in-game currency to cover one draw.
        server.items.setRealMoney(machine.price1);
        Object[] result = (Object[])client.command("gacha", new Object[]{fs.updateTime_gacha, order});
        int[] index = ((int[][]) result[0])[0];
        var prize = machine.make(0).getItem(index[0],index[1]);
        var owned = (UserItems)result[2];
        if (prize == null || owned.getRealMoney() != (prize.kind == 23 ? prize.id * Math.max(1,prize.num) : 0))
            throw new AssertionError("gacha");
        System.out.println("PASS gacha prize kind=" + prize.kind + " id=" + prize.id + " RM=" + owned.getRealMoney());
        int count = 0;
        for (int g = 0; g < fs.gacha.length; g++) {
            if (fs.gacha[g] == null) continue;
            var m = fs.gacha[g].make(g);
            server.items = user.items.clone();
            server.items.setRealMoney(500000);
            server.items.setGameMoney(500000);
            int gm = server.items.getGameMoney(), rm = server.items.getRealMoney();
            System.out.println("Testing machine " + g + " price=" + m.price1);
            var draw = new BuyGachaInfo(g,0,g,0,-1,0,0,1,0);
            var receipt = (Object[])client.command("gacha", new Object[]{fs.updateTime_gacha,draw});
            int[] pick = ((int[][])receipt[0])[0];
            var wallet = (UserItems)receipt[2];
            var reward = m.getItem(pick[0],pick[1]);
            if (reward == null) throw new AssertionError("empty machine " + g);
            if (m.moneytype == 0) gm -= m.price1; else rm -= m.price1;
            if (reward.kind == 22) gm += reward.id * Math.max(1,reward.num);
            if (reward.kind == 23) rm += reward.id * Math.max(1,reward.num);
            if (wallet.getGameMoney() != gm || wallet.getRealMoney() != rm)
                throw new AssertionError("machine " + g + " kind=" + reward.kind + " expected " + gm + "/" + rm
                        + " got " + wallet.getGameMoney() + "/" + wallet.getRealMoney());
            count++;
        }
        if (count != 14) throw new AssertionError("machine count " + count);
        System.out.println("PASS single draws and prices on " + count + " machines");
    }
    private static int firstPublic(AmpedItem[] list, int skip) {
        for (int i = 1; i < list.length; i++)
            if (i != skip && list[i] != null && !list[i].isPrivately()) return i;
        throw new AssertionError("no public item");
    }
    private static void wardrobe(Terminal client, UserData user) throws Exception {
        var gs = GameSetting.getSetting();
        int style = firstPublic(gs.style, user.info.style);
        int head = firstPublic(gs.head, user.info.head);
        int face = firstPublic(gs.face, user.info.face);
        int deco = firstPublic(gs.deco, user.info.deco);
        int accs = firstPublic(gs.accs, user.info.accs);
        int weapon = firstPublic(gs.weapon, user.info.weapon);
        if (!user.items.hasItem(0, style) || !user.items.hasItem(1, head) || !user.items.hasItem(2, face)
                || !user.items.hasItem(4, deco) || !user.items.hasItem(5, accs) || !user.items.hasItem(7, weapon))
            throw new AssertionError("wardrobe missing unlocked gear");
        UserInfo req = user.info.clone();
        req.style = (short)style;
        req.head = (short)head;
        req.face = (short)face;
        req.deco = (short)deco;
        req.accs = (short)accs;
        req.weapon = (short)weapon;
        req.name = "Spoofed";
        req.adminflag = UserInfo.ADMIN_GM;
        var saved = (UserInfo)client.command("write_mydata", new Object[]{req});
        if (saved.style != style || saved.head != head || saved.face != face || saved.deco != deco
                || saved.accs != accs || saved.weapon != weapon
                || !saved.name.equals(user.info.name) || saved.adminflag != 0)
            throw new AssertionError("write_mydata mismatch");
        if (user.info.entryid == 1) {
            var reloaded = ChannelServer.character(user.info.name, 0, true);
            if (reloaded.info.style != style || reloaded.info.accs != accs || reloaded.info.deco != deco)
                throw new AssertionError("outfit was not persisted");
        }
        // Test .skin2 import + get_skin (cmd 13) + invalid payload rejection.
        try {
            client.command("write_mydata", new byte[]{1, 2, 3, 4});
            throw new AssertionError("invalid skin2 accepted");
        } catch (ga2.data.net.AmpedException expected) {
            if (expected.getErrorID() != ga2.data.net.AmpedException.ERR_INVALID_DATA) throw expected;
        }
        var pscd = new PlayerSkinCipherData();
        pscd.styleid(style);
        pscd.headid(head);
        pscd.faceid(face);
        pscd.bodyid(20);
        pscd.decoid(deco);
        var baos = new java.io.ByteArrayOutputStream();
        try (var eos = new kotori.io.ExternalizerOutputStream(baos)) {
            eos.writeObject(kotori.util.KotoriUtil.compress(pscd));
        }
        var skinRes = (Object[])client.command("write_mydata", baos.toByteArray());
        var skinInfo = (UserInfo)skinRes[1];
        if (skinInfo.skin < 100000) throw new AssertionError("skin not equipped");
        var fetched = (byte[][])client.command("get_skin", new int[]{skinInfo.skin});
        if (fetched == null || fetched.length != 1 || fetched[0] == null || fetched[0].length == 0)
            throw new AssertionError("get_skin failed");
        System.out.println("PASS wardrobe unlock + write_mydata + skin2 sid=" + skinInfo.skin);
    }
    public static void main(String[] args) {
        try {
            GetFlixCheck.main(args);
            if (ga2.server.ChannelServerEntry.class.getField("randomEquipSet").getType() != java.util.Set.class)
                throw new AssertionError("TournamentStageTask requires java.util.Set");
            if (!new File("server/userdb/getflix2").isDirectory()) throw new IllegalStateException("Use test directory");
            var host = new ChannelServer(new ConnectionEngine("host"));
            var engine = new ConnectionEngine("players");
            String owner = "QA" + Long.toUnsignedString(System.nanoTime(), 36);
            File slot = new File("server/userdb/getflix2", "player-" + owner + ".dat");
            File backup = new File(slot + ".bak");
            if (slot.exists() || backup.exists()) throw new IllegalStateException("Occupied test slot");
            slot.deleteOnExit();
            backup.deleteOnExit();
            for (int i = 1; i <= 2; i++) {
                var socket = TCPConnection.openNewConnection(new InetSocketAddress("127.0.0.1", 8000), engine);
                socket.connect();
                var client = new Terminal();
                client.setConnection(socket);
                String name = i == 1 ? owner : "Player2";
                var user = (UserData)client.command("enter", "0" + name);
                if (user.info.entryid != i || !user.info.name.equals(name)) throw new AssertionError("character");
                wardrobe(client, user);
                purchases(client, user, host.getEntry(i).getUserData());
                if (i == 2) {
                    var guest = host.getEntry(i).getUserData();
                    var quests = GameSetting.getSetting().quest;
                    int q = 0;
                    while (q < quests.length && quests[q] == null) q++;
                    guest.quest.addChallenging(q);
                    var checked = (UserQuest)client.command("check_allquest", null);
                    if (checked.getChallenging(q) == null || !checked.isAllChecked())
                        throw new AssertionError("quest status");
                    System.out.println("PASS quest " + q + " checked on test guest");
                }
                var room = (GameRoomInfo)client.command("get_myroom", null);
                if (i == 2) {
                    try {
                        client.command("make_room", new GameRoomInfo());
                        throw new AssertionError("guest created tournament");
                    } catch (ga2.data.net.AmpedException expected) {
                        if (expected.getErrorID() != ga2.data.net.AmpedException.ERR_INVALID_DATA) throw expected;
                    }
                }
                if (i == 1) {
                    client.command("make_room", new GameRoomInfo());
                    for (int extra : new int[]{1, 2, 8, 9}) {
                        var req = new GameRoomInfo();
                        req.gameid = extra;
                        var created = (GameRoomInfo)client.command("make_room", req);
                        if (created == null || created.gameid != extra || created.ssid != 8000 + extra)
                            throw new AssertionError("extra mode failed: " + extra);
                    }
                    System.out.println("PASS extra modes: Team Battle, Team Street Fight, Dogfight, Team Dogfight");
                    // Quest persistence, finish_reward, cquestvalue
                    var qCopy = (UserQuest)user.quest.clone();
                    var qSaved = (UserQuest)client.command("write_mydata", new Object[]{qCopy});
                    if (qSaved == null) throw new AssertionError("write_mydata UserQuest failed");
                    var rewarded = (Object[])client.command("finish_reward", null);
                    if (rewarded == null || rewarded.length != 2) throw new AssertionError("finish_reward failed");
                    if (!Integer.valueOf(0).equals(client.command("get_cquestvalue", new Object[]{1})))
                        throw new AssertionError("get_cquestvalue failed");
                    // Endless Dungeon (GAME_GUARDIAN, ssid=8100, eid=245) + best floor + ranking
                    var eReq = new GameRoomInfo();
                    eReq.gametype = GameRoomInfo.GAME_GUARDIAN;
                    var eRoom = (GameRoomInfo)client.command("make_room", eReq);
                    if (eRoom == null || eRoom.ssid != 8100 || eRoom.gameid != 245
                            || host.getStageServer(eRoom.ssid).getStage().getStageMode() != 6)
                        throw new AssertionError("endless dungeon failed: " + eRoom);
                    if (!Boolean.TRUE.equals(client.command("update_endlessbest", 12)))
                        throw new AssertionError("update_endlessbest failed");
                    if (client.command("get_endlessranking", null) == null)
                        throw new AssertionError("get_endlessranking failed");
                    // GAT Stadium (lounge 1) and Mega Force HQ (lounge 2)
                    var dests = host.destinations();
                    boolean hasStadium = false, hasMegaHQ = false;
                    for (var d : dests) {
                        if (d.loungeid == 1) hasStadium = true;
                        if (d.loungeid == 2) hasMegaHQ = true;
                    }
                    if (!hasStadium || !hasMegaHQ) throw new AssertionError("missing stadium or megahq lounge");
                    System.out.println("PASS NPC Quests, Endless Dungeon (ssid=8100 eid=245), GAT Stadium & Mega Force HQ");
                    var male = ChannelServer.character("MaleQA", 0, false);
                    var female = ChannelServer.character("FemaleQA", 1, false);
                    if (male.sex != 0 || male.info.style != 0 || male.info.head != 102)
                        throw new AssertionError("male preset mismatch");
                    if (female.sex != 1 || female.info.style != 1 || female.info.head != 1500)
                        throw new AssertionError("female preset mismatch");
                    String gName = "GQA" + Long.toUnsignedString(System.nanoTime(), 36);
                    File gFile = new File("server/userdb/getflix2", "player-" + gName + ".dat");
                    File gBak = new File(gFile + ".bak");
                    gFile.deleteOnExit();
                    gBak.deleteOnExit();
                    var g1 = ChannelServer.character(gName, 0, true);
                    var g2 = ChannelServer.character(gName, 1, true);
                    if (g1.sex != 0 || g2.sex != 1 || g2.info.style != 1 || g2.info.head != 1500)
                        throw new AssertionError("existing save gender switch failed");
                    System.out.println("PASS gender selection (male/female new + existing save switch)");
                }
                var rooms = new ga2.data.net.GameRoomList();
                for (var event : (ga2.data.net.ChannelEvent[])client.command("get_events",new int[]{2,0}))
                    rooms.processChannelEvent(event);
                var listed = rooms.getRoomInfoType(0);
                if (listed == null || listed.getMembersNum() != i-1) throw new AssertionError("room list");
                var ss = host.getStageServer(listed.ssid);
                host.stageMemberAdded(ss,i);
                var arena = (GameRoomInfo)client.command("get_gameroominfo",listed.ssid);
                if (arena == null || !arena.isMaster(1) || !arena.isMember(i) || arena.members.length != i
                        || host.getStageServer(arena.ssid).getStage().getStageMode() != 2)
                    throw new AssertionError("tournament state " + arena);
                if (i == 2) {
                    host.stageStateChanged(ss,1);
                    if (client.command("get_gameroominfo",listed.ssid) != null) throw new AssertionError("joined during battle");
                    host.stageStateChanged(ss,0);
                    host.stageMemberRemoved(ss,2);
                    for (var event : (ga2.data.net.ChannelEvent[])client.command("get_events",new int[]{2,rooms.getSeq()}))
                        rooms.processChannelEvent(event);
                    if (listed.isMember(2) || listed.state != 0 || rooms.getSeq() < 5) throw new AssertionError("room updates");
                }
                System.out.println("PASS GetFlix2 tournament members=" + i);
                if (room.ssid != ChannelServer.ROOM || !room.addr.equals("tcp:127.0.0.1:8001") ||
                        host.getStageServer(room.ssid).getStage().getStageMode() != 14) throw new AssertionError("room");
            }
            if (!backup.isFile()) throw new AssertionError("no owner backup");
            String profile = java.util.UUID.randomUUID().toString().replace("-", "");
            File account = new File(slot.getParentFile(), profile);
            if (account.exists()) throw new AssertionError("occupied test profile");
            account.deleteOnExit();
            File separate = new File(account, slot.getName());
            separate.deleteOnExit();
            ChannelServer.selectProfile(profile);
            var fresh = ChannelServer.character(owner,0,true);
            if (!separate.isFile() || fresh.items.getGameMoney() == host.getEntry(1).getUserData().items.getGameMoney())
                throw new AssertionError("same-name saves were mixed");
            ChannelServer.selectProfile(profile);
            if (ChannelServer.character(owner,0,true).items.getGameMoney() != fresh.items.getGameMoney())
                throw new AssertionError("profile reload");
            System.out.println("PASS separate profile and same-name legacy save");
            if (new File("server/userdb/getflix2/player-Player2.dat").exists())
                throw new AssertionError("guest persisted");
            System.out.println("PASS two local clients, one GetFlix2 My Room");
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}
