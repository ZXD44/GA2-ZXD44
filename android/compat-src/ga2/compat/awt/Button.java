package ga2.compat.awt;

import ga2.compat.awt.event.ActionListener;

public class Button extends Component {
    private String label;
    public Button() { this(""); }
    public Button(String label) { this.label = label; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public void addActionListener(ActionListener l) {}
}
