package ga2.compat.awt.event;

public class KeyEvent {
    public static final int VK_ENTER = 10, VK_BACK_SPACE = 8, VK_TAB = 9, VK_ESCAPE = 27, VK_SPACE = 32;
    public static final int VK_LEFT = 37, VK_UP = 38, VK_RIGHT = 39, VK_DOWN = 40;
    public static final int VK_DELETE = 127, VK_CONTROL = 17, VK_SHIFT = 16, VK_ALT = 18;
    public static final int VK_A = 65, VK_B = 66, VK_C = 67, VK_D = 68, VK_E = 69, VK_F = 70;
    public static final int VK_G = 71, VK_H = 72, VK_I = 73, VK_L = 76, VK_O = 79, VK_P = 80;
    public static final int VK_R = 82, VK_S = 83, VK_U = 85, VK_V = 86, VK_W = 87, VK_X = 88, VK_Y = 89, VK_Z = 90;
    public static final int CTRL_DOWN_MASK = 128, SHIFT_DOWN_MASK = 64, ALT_DOWN_MASK = 512;

    private final int keyCode;
    private final char keyChar;
    private final int modifiers;
    public KeyEvent(int keyCode, char keyChar, int modifiers) {
        this.keyCode = keyCode; this.keyChar = keyChar; this.modifiers = modifiers;
    }
    public int getKeyCode() { return keyCode; }
    public char getKeyChar() { return keyChar; }
    public int getModifiersEx() { return modifiers; }
    public boolean isControlDown() { return (modifiers & CTRL_DOWN_MASK) != 0; }
    public boolean isShiftDown() { return (modifiers & SHIFT_DOWN_MASK) != 0; }
    public void consume() {}
}
