package ga2.compat.awt.geom;

import ga2.compat.awt.Rectangle;
import ga2.compat.awt.Shape;

public abstract class Line2D implements Shape {
    public abstract double getX1();
    public abstract double getY1();
    public abstract double getX2();
    public abstract double getY2();

    public Rectangle getBounds() {
        double x1 = Math.min(getX1(), getX2()), y1 = Math.min(getY1(), getY2());
        double x2 = Math.max(getX1(), getX2()), y2 = Math.max(getY1(), getY2());
        return new Rectangle((int) Math.floor(x1), (int) Math.floor(y1),
                (int) Math.ceil(x2 - x1), (int) Math.ceil(y2 - y1));
    }

    public static class Float extends Line2D {
        public float x1, y1, x2, y2;
        public Float() {}
        public Float(float x1, float y1, float x2, float y2) { setLine(x1, y1, x2, y2); }
        public void setLine(float x1, float y1, float x2, float y2) { this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2; }
        public double getX1() { return x1; }
        public double getY1() { return y1; }
        public double getX2() { return x2; }
        public double getY2() { return y2; }
    }

    public static class Double extends Line2D {
        public double x1, y1, x2, y2;
        public Double() {}
        public Double(double x1, double y1, double x2, double y2) { this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2; }
        public double getX1() { return x1; }
        public double getY1() { return y1; }
        public double getX2() { return x2; }
        public double getY2() { return y2; }
    }
}
