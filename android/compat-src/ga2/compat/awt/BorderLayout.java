package ga2.compat.awt;

public class BorderLayout implements LayoutManager {
    public static final String NORTH = "North";
    public static final String SOUTH = "South";
    public static final String EAST = "East";
    public static final String WEST = "West";
    public static final String CENTER = "Center";
    public static final String PAGE_START = "First";
    public static final String PAGE_END = "Last";

    public BorderLayout() {}
    public BorderLayout(int hgap, int vgap) {}
    public void addLayoutComponent(String name, Component comp) {}
    public void removeLayoutComponent(Component comp) {}
    public Dimension preferredLayoutSize(Container parent) { return new Dimension(); }
    public Dimension minimumLayoutSize(Container parent) { return new Dimension(); }
    public void layoutContainer(Container parent) {}
}
