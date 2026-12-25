package ga2.compat.mgmt;

public class RuntimeMXBean {
    private static final long START = System.currentTimeMillis();
    public long getUptime() { return System.currentTimeMillis() - START; }
    public String getName() { return "ga2-android"; }
}
