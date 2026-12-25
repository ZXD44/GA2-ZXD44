package ga2.compat.awt;

public class Dimension {
    public int width;
    public int height;

    public Dimension() {}
    public Dimension(int width, int height) { this.width = width; this.height = height; }
    public Dimension(Dimension d) { this.width = d.width; this.height = d.height; }

    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public void setSize(int width, int height) { this.width = width; this.height = height; }
}
