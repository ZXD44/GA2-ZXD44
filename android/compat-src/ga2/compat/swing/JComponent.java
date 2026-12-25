package ga2.compat.swing;

import ga2.compat.awt.Container;
import ga2.compat.swing.border.Border;

public class JComponent extends Container {
    public static final int WHEN_FOCUSED = 0;
    public static final int WHEN_ANCESTOR_OF_FOCUSED_COMPONENT = 1;
    public static final int WHEN_IN_FOCUSED_WINDOW = 2;
    private final InputMap inputMap = new InputMap();
    private final ActionMap actionMap = new ActionMap();

    public void setBorder(Border border) {}
    public void setOpaque(boolean isOpaque) {}
    public InputMap getInputMap(int condition) { return inputMap; }
    public InputMap getInputMap() { return inputMap; }
    public ActionMap getActionMap() { return actionMap; }
}
