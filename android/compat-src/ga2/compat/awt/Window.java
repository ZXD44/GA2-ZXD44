package ga2.compat.awt;

import ga2.compat.awt.event.WindowListener;

public class Window extends Container {
    public Window() {}
    public Window(Frame owner) {}
    public Window(Window owner) {}
    public void pack() {}
    public void dispose() { visible = false; }
    public void toFront() {}
    public void setAlwaysOnTop(boolean b) {}
    public void setLocationRelativeTo(Component c) {}
    public void addWindowListener(WindowListener l) {}
    public void removeWindowListener(WindowListener l) {}
    public void setOpacity(float opacity) {}
}
