package ga2.compat.awt;

public class GridLayout implements LayoutManager {
    public GridLayout() {}
    public GridLayout(int rows, int cols) {}
    public GridLayout(int rows, int cols, int hgap, int vgap) {}
    public void addLayoutComponent(String name, Component comp) {}
    public void removeLayoutComponent(Component comp) {}
    public Dimension preferredLayoutSize(Container parent) { return new Dimension(); }
    public Dimension minimumLayoutSize(Container parent) { return new Dimension(); }
    public void layoutContainer(Container parent) {}
}
