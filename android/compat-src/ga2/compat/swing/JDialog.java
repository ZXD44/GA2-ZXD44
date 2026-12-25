package ga2.compat.swing;

import ga2.compat.awt.Container;
import ga2.compat.awt.Dialog;
import ga2.compat.awt.Frame;

public class JDialog extends Dialog {
    private Container contentPane = new JPanel();
    public JDialog() {}
    public JDialog(Frame owner, String title, boolean modal) { super(owner, title, modal); }
    public JDialog(Dialog owner, String title, boolean modal) { super(owner, title, modal); }
    public Container getContentPane() { return contentPane; }
    public void setContentPane(Container cp) { if (cp != null) contentPane = cp; }
    public void setDefaultCloseOperation(int op) {}
}
