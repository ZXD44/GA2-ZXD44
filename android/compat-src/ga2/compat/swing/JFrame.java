package ga2.compat.swing;

import ga2.compat.awt.Component;
import ga2.compat.awt.Container;
import ga2.compat.awt.Frame;

public class JFrame extends Frame {
    public static final int EXIT_ON_CLOSE = 3;
    public static final int DISPOSE_ON_CLOSE = 2;
    public static final int HIDE_ON_CLOSE = 1;
    public static final int DO_NOTHING_ON_CLOSE = 0;
    private Container contentPane = new JPanel();

    public JFrame() {}
    public JFrame(String title) { super(title); }
    public Container getContentPane() { return contentPane; }
    public void setContentPane(Container cp) { if (cp != null) contentPane = cp; }
    public void setDefaultCloseOperation(int op) {}
    @Override public Component add(Component comp) { return contentPane.add(comp); }
}
