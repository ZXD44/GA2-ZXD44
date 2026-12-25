package ga2.compat.awt;

import ga2.compat.awt.geom.Point2D;

public class GradientPaint implements Paint {
    public final float x1, y1, x2, y2;
    public final Color color1, color2;
    public final boolean cyclic;

    public GradientPaint(float x1, float y1, Color color1, float x2, float y2, Color color2) {
        this(x1, y1, color1, x2, y2, color2, false);
    }

    public GradientPaint(float x1, float y1, Color color1, float x2, float y2, Color color2, boolean cyclic) {
        this.x1 = x1; this.y1 = y1; this.color1 = color1;
        this.x2 = x2; this.y2 = y2; this.color2 = color2;
        this.cyclic = cyclic;
    }

    public GradientPaint(Point2D pt1, Color color1, Point2D pt2, Color color2) {
        this((float) pt1.getX(), (float) pt1.getY(), color1, (float) pt2.getX(), (float) pt2.getY(), color2, false);
    }
}
