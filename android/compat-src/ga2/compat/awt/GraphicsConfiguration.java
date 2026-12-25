package ga2.compat.awt;

public class GraphicsConfiguration {
    public Rectangle getBounds() {
        DisplayMode m = new GraphicsDevice().getDisplayMode();
        return new Rectangle(0, 0, m.getWidth(), m.getHeight());
    }
}
