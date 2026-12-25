package ga2.compat.swing;

import ga2.compat.awt.Container;
import ga2.compat.awt.Window;

public class JWindow extends Window {
    private Container contentPane = new JPanel();
    public Container getContentPane() { return contentPane; }
    public void setContentPane(Container cp) { if (cp != null) contentPane = cp; }
}
