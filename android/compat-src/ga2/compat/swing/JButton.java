package ga2.compat.swing;

import ga2.compat.awt.event.ActionListener;

public class JButton extends JComponent {
    private String text;
    public JButton() { this(""); }
    public JButton(String text) { this.text = text; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public void addActionListener(ActionListener l) {}
}
