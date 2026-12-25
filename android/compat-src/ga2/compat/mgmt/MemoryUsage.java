package ga2.compat.mgmt;

public class MemoryUsage {
    private final long used, committed, max;
    public MemoryUsage(long used, long committed, long max) {
        this.used = used; this.committed = committed; this.max = max;
    }
    public long getUsed() { return used; }
    public long getCommitted() { return committed; }
    public long getMax() { return max; }
}
