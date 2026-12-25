package ga2.compat.awt;

public class GraphicsEnvironment {
    private static final GraphicsEnvironment INSTANCE = new GraphicsEnvironment();
    private final GraphicsDevice device = new GraphicsDevice();

    public static GraphicsEnvironment getLocalGraphicsEnvironment() { return INSTANCE; }
    public static boolean isHeadless() { return false; }
    public GraphicsDevice getDefaultScreenDevice() { return device; }
    public GraphicsDevice[] getScreenDevices() { return new GraphicsDevice[]{ device }; }
    public String[] getAvailableFontFamilyNames() { return new String[]{"SansSerif", "Serif", "Monospaced"}; }
}
