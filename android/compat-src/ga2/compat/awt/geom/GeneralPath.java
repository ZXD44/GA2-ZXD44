package ga2.compat.awt.geom;

import android.graphics.Path;
import android.graphics.RectF;
import ga2.compat.awt.Rectangle;
import ga2.compat.awt.Shape;
import java.util.ArrayList;
import java.util.List;

public class GeneralPath implements Shape {
    public static final int WIND_EVEN_ODD = PathIterator.WIND_EVEN_ODD;
    public static final int WIND_NON_ZERO = PathIterator.WIND_NON_ZERO;

    private final Path path = new Path();
    private final List<int[]> types = new ArrayList<>();
    private final List<float[]> coords = new ArrayList<>();
    private int windingRule;

    public GeneralPath() { this(WIND_NON_ZERO); }
    public GeneralPath(int rule) {
        this.windingRule = rule;
        path.setFillType(rule == WIND_EVEN_ODD ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
    }
    public GeneralPath(int rule, int initialCapacity) { this(rule); }

    public void moveTo(float x, float y) {
        path.moveTo(x, y);
        types.add(new int[]{PathIterator.SEG_MOVETO});
        coords.add(new float[]{x, y});
    }
    public void lineTo(float x, float y) {
        path.lineTo(x, y);
        types.add(new int[]{PathIterator.SEG_LINETO});
        coords.add(new float[]{x, y});
    }
    public void quadTo(float x1, float y1, float x2, float y2) {
        path.quadTo(x1, y1, x2, y2);
        types.add(new int[]{PathIterator.SEG_QUADTO});
        coords.add(new float[]{x1, y1, x2, y2});
    }
    public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
        path.cubicTo(x1, y1, x2, y2, x3, y3);
        types.add(new int[]{PathIterator.SEG_CUBICTO});
        coords.add(new float[]{x1, y1, x2, y2, x3, y3});
    }
    public void closePath() {
        path.close();
        types.add(new int[]{PathIterator.SEG_CLOSE});
        coords.add(new float[0]);
    }
    public void reset() {
        path.reset();
        types.clear();
        coords.clear();
    }
    public void append(Shape s, boolean connect) {
        if (s instanceof GeneralPath) path.addPath(((GeneralPath) s).path);
    }
    public Path toAndroidPath() { return path; }

    public Rectangle getBounds() {
        RectF r = new RectF();
        path.computeBounds(r, true);
        return new Rectangle((int) Math.floor(r.left), (int) Math.floor(r.top),
                (int) Math.ceil(r.width()), (int) Math.ceil(r.height()));
    }

    public PathIterator getPathIterator(AffineTransform at) {
        return new PathIterator() {
            int i = 0;
            public int getWindingRule() { return windingRule; }
            public boolean isDone() { return i >= types.size(); }
            public void next() { i++; }
            public int currentSegment(float[] c) {
                float[] src = coords.get(i);
                System.arraycopy(src, 0, c, 0, Math.min(src.length, c.length));
                return types.get(i)[0];
            }
            public int currentSegment(double[] c) {
                float[] src = coords.get(i);
                for (int k = 0; k < Math.min(src.length, c.length); k++) c[k] = src[k];
                return types.get(i)[0];
            }
        };
    }
}
