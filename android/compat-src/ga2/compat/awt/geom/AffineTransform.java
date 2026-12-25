package ga2.compat.awt.geom;

import android.graphics.Matrix;

public class AffineTransform {
    public double m00 = 1, m10 = 0, m01 = 0, m11 = 1, m02 = 0, m12 = 0;

    public AffineTransform() {}
    public AffineTransform(AffineTransform tx) {
        this.m00 = tx.m00; this.m10 = tx.m10; this.m01 = tx.m01;
        this.m11 = tx.m11; this.m02 = tx.m02; this.m12 = tx.m12;
    }
    public AffineTransform(double m00, double m10, double m01, double m11, double m02, double m12) {
        this.m00 = m00; this.m10 = m10; this.m01 = m01;
        this.m11 = m11; this.m02 = m02; this.m12 = m12;
    }
    public AffineTransform(float m00, float m10, float m01, float m11, float m02, float m12) {
        this((double) m00, m10, m01, m11, m02, m12);
    }

    public static AffineTransform getTranslateInstance(double tx, double ty) { return new AffineTransform(1, 0, 0, 1, tx, ty); }
    public static AffineTransform getScaleInstance(double sx, double sy) { return new AffineTransform(sx, 0, 0, sy, 0, 0); }
    public static AffineTransform getRotateInstance(double theta) {
        double c = Math.cos(theta), s = Math.sin(theta);
        return new AffineTransform(c, s, -s, c, 0, 0);
    }

    public void setToIdentity() { m00 = 1; m10 = 0; m01 = 0; m11 = 1; m02 = 0; m12 = 0; }
    public void setTransform(double m00, double m10, double m01, double m11, double m02, double m12) {
        this.m00 = m00; this.m10 = m10; this.m01 = m01;
        this.m11 = m11; this.m02 = m02; this.m12 = m12;
    }

    public void translate(double tx, double ty) { concatenate(getTranslateInstance(tx, ty)); }
    public void scale(double sx, double sy) { concatenate(getScaleInstance(sx, sy)); }
    public void rotate(double theta) { concatenate(getRotateInstance(theta)); }

    public void concatenate(AffineTransform tx) {
        double a00 = m00 * tx.m00 + m01 * tx.m10;
        double a10 = m10 * tx.m00 + m11 * tx.m10;
        double a01 = m00 * tx.m01 + m01 * tx.m11;
        double a11 = m10 * tx.m01 + m11 * tx.m11;
        double a02 = m00 * tx.m02 + m01 * tx.m12 + m02;
        double a12 = m10 * tx.m02 + m11 * tx.m12 + m12;
        m00 = a00; m10 = a10; m01 = a01; m11 = a11; m02 = a02; m12 = a12;
    }

    public void preConcatenate(AffineTransform tx) {
        AffineTransform copy = new AffineTransform(tx);
        copy.concatenate(this);
        this.m00 = copy.m00; this.m10 = copy.m10; this.m01 = copy.m01;
        this.m11 = copy.m11; this.m02 = copy.m02; this.m12 = copy.m12;
    }

    public Point2D transform(Point2D ptSrc, Point2D ptDst) {
        if (ptDst == null) ptDst = new Point2D.Double();
        double x = ptSrc.getX(), y = ptSrc.getY();
        ptDst.setLocation(m00 * x + m01 * y + m02, m10 * x + m11 * y + m12);
        return ptDst;
    }

    public double getScaleX() { return m00; }
    public double getScaleY() { return m11; }
    public double getTranslateX() { return m02; }
    public double getTranslateY() { return m12; }

    public Matrix toAndroidMatrix() {
        Matrix m = new Matrix();
        m.setValues(new float[]{
            (float) m00, (float) m01, (float) m02,
            (float) m10, (float) m11, (float) m12,
            0f, 0f, 1f
        });
        return m;
    }
}
