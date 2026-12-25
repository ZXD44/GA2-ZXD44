package ga2.compat.awt.event;

import ga2.compat.awt.Component;

public class MouseEvent {
    public static final int BUTTON1 = 1, BUTTON2 = 2, BUTTON3 = 3;
    private final Component source;
    private final int x, y, button, clickCount, modifiers;

    public MouseEvent(Component source, int x, int y, int button, int clickCount, int modifiers) {
        this.source = source; this.x = x; this.y = y;
        this.button = button; this.clickCount = clickCount; this.modifiers = modifiers;
    }
    public Component getComponent() { return source; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getButton() { return button; }
    public int getClickCount() { return clickCount; }
    public int getModifiersEx() { return modifiers; }
    public void consume() {}
}
