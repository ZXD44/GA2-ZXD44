package ga2.compat.swing.event;

public class ChangeEvent {
    private final Object source;
    public ChangeEvent(Object source) { this.source = source; }
    public Object getSource() { return source; }
}
