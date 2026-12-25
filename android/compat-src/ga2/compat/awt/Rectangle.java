package ga2.compat.awt;

import ga2.compat.awt.geom.Rectangle2D;

public class Rectangle extends Rectangle2D implements Shape {
    public int x;
    public int y;
    public int width;
    public int height;

    public Rectangle() {}
    public Rectangle(int width, int height) { this(0, 0, width, height); }
    public Rectangle(int x, int y, int width, int height) {
        this.x = x; this.y = y; this.width = width; this.height = height;
    }
    public Rectangle(Rectangle r) { this(r.x, r.y, r.width, r.height); }
    public Rectangle(Point p, Dimension d) { this(p.x, p.y, d.width, d.height); }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public void setBounds(int x, int y, int w, int h) { this.x = x; this.y = y; this.width = w; this.height = h; }
    public void setBounds(Rectangle r) { setBounds(r.x, r.y, r.width, r.height); }
    public boolean isEmpty() { return width <= 0 || height <= 0; }
    public boolean contains(int px, int py) {
        return width > 0 && height > 0 && px >= x && py >= y && px < x + width && py < y + height;
    }
    public boolean contains(Point p) { return p != null && contains(p.x, p.y); }
    public boolean intersects(Rectangle r) {
        return r != null && !isEmpty() && !r.isEmpty()
                && r.x < x + width && r.x + r.width > x
                && r.y < y + height && r.y + r.height > y;
    }
    public Rectangle union(Rectangle r) {
        if (r == null || r.isEmpty()) return new Rectangle(this);
        if (isEmpty()) return new Rectangle(r);
        int x1 = Math.min(x, r.x), y1 = Math.min(y, r.y);
        int x2 = Math.max(x + width, r.x + r.width), y2 = Math.max(y + height, r.y + r.height);
        return new Rectangle(x1, y1, x2 - x1, y2 - y1);
    }
    public Rectangle getBounds() { return new Rectangle(this); }
}
