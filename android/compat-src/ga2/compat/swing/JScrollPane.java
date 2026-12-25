package ga2.compat.swing;

import ga2.compat.awt.Component;

public class JScrollPane extends JComponent {
    public JScrollPane() {}
    public JScrollPane(Component view) { if (view != null) add(view); }
}
