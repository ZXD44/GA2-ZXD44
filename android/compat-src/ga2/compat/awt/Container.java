package ga2.compat.awt;

import java.util.ArrayList;
import java.util.List;

public class Container extends Component {
    private final List<Component> children = new ArrayList<>();
    private LayoutManager layout;

    public Component add(Component comp) {
        if (comp != null) { comp.parent = this; children.add(comp); }
        return comp;
    }
    public Component add(Component comp, Object constraints) { return add(comp); }
    public void add(Component comp, Object constraints, int index) { add(comp); }
    public void remove(Component comp) { children.remove(comp); }
    public void removeAll() { children.clear(); }
    public int getComponentCount() { return children.size(); }
    public Component getComponent(int n) { return children.get(n); }
    public Component[] getComponents() { return children.toArray(new Component[0]); }
    public void setLayout(LayoutManager mgr) { this.layout = mgr; }
    public LayoutManager getLayout() { return layout; }
    public void validate() {}
    public void invalidate() {}
}
