package ga2.server.data;

import java.util.ArrayList;

/** Minimal Android shim for ga2.server.data.ServerSetting used by TCPConnectionServer.accept(). */
public class ServerSetting {
    private static volatile ServerSetting INSTANCE = new ServerSetting();

    public int adminslaveport = -1;
    public ArrayList<String> AdminToolAllowedIPs = new ArrayList<>();
    public boolean lanserver = false;
    public boolean enablelog_stresschecklog = false;

    public static ServerSetting getSetting() {
        return INSTANCE;
    }

    public static void setSetting(ServerSetting s) {
        if (s != null) INSTANCE = s;
    }
}
