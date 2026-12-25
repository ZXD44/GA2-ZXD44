package ga2.compat.awt;

import ga2.compat.awt.datatransfer.Clipboard;

public class Toolkit {
    private static final Toolkit INSTANCE = new Toolkit();
    private final Clipboard clipboard = new Clipboard("system");

    public static Toolkit getDefaultToolkit() { return INSTANCE; }
    public Dimension getScreenSize() {
        DisplayMode m = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDisplayMode();
        return new Dimension(m.getWidth(), m.getHeight());
    }
    public Clipboard getSystemClipboard() { return clipboard; }
    public int getScreenResolution() { return 96; }
    public void beep() {}
}
