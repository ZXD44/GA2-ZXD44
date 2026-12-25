package ga2.stage;

import ga2.data.LoungeData;
import ga2.data.StreetfightData;
import ga2.data.net.LoungeInfo;
import ga2.setting.GameSetting;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import kotori.net.ConnectionEngine;

/** Package-private StageServerRunner bridge for native Android TCP (port 8001). */
public abstract class AndroidStages extends StageServerRunner.Basic {
    private final ArrayList<LoungeInfo> destinations = new ArrayList<>();

    protected AndroidStages(ConnectionEngine engine, String advertisedHost) {
        super(new InetSocketAddress(advertisedHost, 8001), true, engine);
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

    public LoungeInfo[] destinations() {
        return destinations.toArray(new LoungeInfo[0]);
    }

    public LoungeInfo[] destinationsForHost(String host) {
        String addr = "tcp:" + host + ":8001";
        LoungeInfo[] out = new LoungeInfo[destinations.size()];
        for (int i = 0; i < destinations.size(); i++) {
            LoungeInfo src = destinations.get(i);
            LoungeInfo copy = new LoungeInfo();
            copy.addr = addr;
            copy.loungeid = src.loungeid;
            copy.subroom = src.subroom;
            copy.ssid = src.ssid;
            out[i] = copy;
        }
        return out;
    }

    protected abstract boolean canJoin(RemoteLoginInfo login);

    @Override
    synchronized StageServer getStageServer(RemoteLoginInfo login) {
        if (!canJoin(login)) return null;
        int id = login.stageserverid;
        StageServer stage = getStageServer(id);
        if (stage != null || id < 2 || id >= destinations.size() + 2) return stage;
        LoungeInfo info = destinations.get(id - 2);
        stage = new StageServer(new Stage());
        if (GameSetting.getSetting().getLounge(info.loungeid) instanceof StreetfightData) {
            stage.setupStreetfight(info.loungeid, info.subroom);
        } else {
            stage.setupLounge(info.loungeid);
        }
        stage.bindServer(this, id);
        return stage;
    }
}
