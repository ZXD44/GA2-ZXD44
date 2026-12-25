package ga2.stage;

import ga2.data.LoungeData;
import ga2.data.StreetfightData;
import ga2.data.net.LoungeInfo;
import ga2.setting.GameSetting;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import kotori.net.ConnectionEngine;
import kotori.net.NetConnection;
import kotori.net.LocalTransport;

// StageServerRunner's login lookup is package-private. Build destinations on first use.
public abstract class WebStages extends StageServerRunner.Basic {
    private final ArrayList<LoungeInfo> destinations = new ArrayList<>();
    private final ThreadLocal<Integer> joining = new ThreadLocal<>();

    protected WebStages(ConnectionEngine engine) {
        super(new InetSocketAddress("127.0.0.1", 8001), true, engine);
        Object[] data = GameSetting.getSetting().lounge;
        for (int id = 0; id < data.length; id++) {
            int count = data[id] instanceof StreetfightData fight ? Math.max(1, fight.subrooms)
                    : data[id] instanceof LoungeData ? 1 : 0;
            for (int n = 0; n < count; n++) {
                LoungeInfo info = new LoungeInfo();
                info.addr = getAddressString();
                info.loungeid = id;
                info.subroom = n;
                info.ssid = destinations.size() + 2;
                destinations.add(info);
            }
        }
    }

    public LoungeInfo[] destinations() { return destinations.toArray(new LoungeInfo[0]); }

    @Override void loginFromRemote(NetConnection connection) {
        joining.set(LocalTransport.roomPeer(connection));
        try { super.loginFromRemote(connection); }
        finally { joining.remove(); }
    }

    protected abstract boolean canJoin(int peer, RemoteLoginInfo login);

    @Override synchronized StageServer getStageServer(RemoteLoginInfo login) {
        Integer peer = joining.get();
        if (peer == null || !canJoin(peer, login)) return null;
        int id = login.stageserverid;
        StageServer stage = getStageServer(id);
        if (stage != null || id < 2 || id >= destinations.size() + 2) return stage;
        LoungeInfo info = destinations.get(id - 2);
        stage = new StageServer(new Stage());
        if (GameSetting.getSetting().getLounge(info.loungeid) instanceof StreetfightData)
            stage.setupStreetfight(info.loungeid, info.subroom);
        else stage.setupLounge(info.loungeid);
        stage.bindServer(this, id);
        return stage;
    }
}
