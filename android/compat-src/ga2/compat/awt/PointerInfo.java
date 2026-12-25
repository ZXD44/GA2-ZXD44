package ga2.compat.awt;

public class PointerInfo {
    private final Point location;
    public PointerInfo(Point location) { this.location = location != null ? location : new Point(); }
    public Point getLocation() { return new Point(location); }
}
