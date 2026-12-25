package ga2.compat.swing;

import ga2.compat.swing.event.ChangeListener;

public class JSlider extends JComponent {
    private int value;
    public JSlider() {}
    public JSlider(int min, int max, int value) { this.value = value; }
    public int getValue() { return value; }
    public void setValue(int n) { this.value = n; }
    public void addChangeListener(ChangeListener l) {}
    public void setMajorTickSpacing(int n) {}
    public void setPaintTicks(boolean b) {}
    public void setPaintLabels(boolean b) {}
}
