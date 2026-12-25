package ga2.compat.awt.event;

import ga2.compat.awt.Window;

public class WindowEvent {
    private final Window source;
    public WindowEvent(Window source) { this.source = source; }
    public Window getWindow() { return source; }
}
