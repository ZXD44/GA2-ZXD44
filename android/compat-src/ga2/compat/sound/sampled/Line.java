package ga2.compat.sound.sampled;

public interface Line extends AutoCloseable {
    class Info {
        private final Class<?> lineClass;
        public Info(Class<?> lineClass) { this.lineClass = lineClass; }
        public Class<?> getLineClass() { return lineClass; }
    }
    void open();
    void close();
    boolean isOpen();
}
