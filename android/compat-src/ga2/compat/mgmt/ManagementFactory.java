package ga2.compat.mgmt;

public final class ManagementFactory {
    private static final RuntimeMXBean RUNTIME = new RuntimeMXBean();
    private static final MemoryMXBean MEMORY = new MemoryMXBean();
    private ManagementFactory() {}
    public static RuntimeMXBean getRuntimeMXBean() { return RUNTIME; }
    public static MemoryMXBean getMemoryMXBean() { return MEMORY; }
}
