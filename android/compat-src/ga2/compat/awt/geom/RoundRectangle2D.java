package ga2.compat.awt.geom;

import ga2.compat.awt.Rectangle;
import ga2.compat.awt.Shape;

public abstract class RoundRectangle2D implements Shape {
    public abstract double getX();
    public abstract double getY();
    public abstract double getWidth();
    public abstract double getHeight();
    public abstract double getArcWidth();
    public abstract double getArcHeight();
    public Rectangle getBounds() {
        return new Rectangle((int) Math.floor(getX()), (int) Math.floor(getY()),
                (int) Math.ceil(getWidth()), (int) Math.ceil(getHeight()));
    }

    public static class Float extends RoundRectangle2D {
        public float x, y, width, height, arcwidth, archeight;
        public Float() {}
        public Float(float x, float y, float w, float h, float arcw, float arch) {
            setRoundRect(x, y, w, h, arcw, arch);
        }
        public void setRoundRect(float x, float y, float w, float h, float arcw, float arch) {
            this.x = x; this.y = y; this.width = w; this.height = h; this.arcwidth = arcw; this.archeight = arch;
        }
        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getArcWidth() { return arcwidth; }
        public double getArcHeight() { return archeight; }
    }

    public static class Double extends RoundRectangle2D {
        public double x, y, width, height, arcwidth, archeight;
        public Double() {}
        public Double(double x, double y, double w, double h, double arcw, double arch) {
            this.x = x; this.y = y; this.width = w; this.height = h; this.arcwidth = arcw; this.archeight = arch;
        }
        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public double getArcWidth() { return arcwidth; }
        public double getArcHeight() { return archeight; }
    }
}
