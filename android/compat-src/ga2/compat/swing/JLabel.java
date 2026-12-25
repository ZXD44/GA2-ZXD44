package ga2.compat.swing;

public class JLabel extends JComponent {
    private String text;
    public JLabel() { this(""); }
    public JLabel(String text) { this.text = text; }
    public JLabel(String text, int horizontalAlignment) { this.text = text; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
}
