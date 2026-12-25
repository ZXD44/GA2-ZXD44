package ga2.compat.swing;

import ga2.compat.awt.LayoutManager;

public class JPanel extends JComponent {
    public JPanel() {}
    public JPanel(LayoutManager layout) { setLayout(layout); }
    public JPanel(boolean isDoubleBuffered) {}
}
