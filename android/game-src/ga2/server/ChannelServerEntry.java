package ga2.server;

import ga2.data.UserData;
import java.util.HashSet;
import java.util.Set;
import kotori.util.Clock;
import kotori.util.ServerTime;

public final class ChannelServerEntry {
    public static final Set<Integer> randomEquipSet = new HashSet<>();
    private final UserData user;
    private final long entered = ServerTime.getTime();
    private int last = Clock.time();
    private final String addr;

    ChannelServerEntry(UserData user, String addr) {
        this.user = user;
        this.addr = addr != null ? addr : "127.0.0.1";
    }

    public UserData getUserData() { return user; }
    public int getEntryID() { return user.info.entryid; }
    public int getConnectID() { return getEntryID(); }
    public String getUserID() { return user.userid; }
    public long getEnterdTime() { return entered; }
    public String getConnectAddr() { return addr; }
    public void receiveCommand() { last = Clock.time(); }
    public int lastrecivetime() { return last; }

    public static final class DelayData {
        private int samples;
        private long total;
        public DelayData(boolean enabled) {}
        public int addDelay(int value) { total += value; return (int) (total / ++samples); }
        public String toString() { return "samples=" + samples; }
    }
}
