package ga2.compat.mgmt;

public class MemoryMXBean {
    public MemoryUsage getHeapMemoryUsage() {
        Runtime rt = Runtime.getRuntime();
        return new MemoryUsage(rt.totalMemory() - rt.freeMemory(), rt.totalMemory(), rt.maxMemory());
    }
}
