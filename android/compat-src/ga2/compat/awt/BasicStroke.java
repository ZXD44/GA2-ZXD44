package ga2.compat.awt;

public class BasicStroke implements Stroke {
    public static final int CAP_BUTT = 0;
    public static final int CAP_ROUND = 1;
    public static final int CAP_SQUARE = 2;
    public static final int JOIN_MITER = 0;
    public static final int JOIN_ROUND = 1;
    public static final int JOIN_BEVEL = 2;

    private final float width;
    private final int cap;
    private final int join;

    public BasicStroke() { this(1f, CAP_SQUARE, JOIN_MITER); }
    public BasicStroke(float width) { this(width, CAP_SQUARE, JOIN_MITER); }
    public BasicStroke(float width, int cap, int join) { this.width = width; this.cap = cap; this.join = join; }
    public BasicStroke(float width, int cap, int join, float miterlimit) { this(width, cap, join); }
    public BasicStroke(float width, int cap, int join, float miterlimit, float[] dash, float dashPhase) { this(width, cap, join); }

    public float getLineWidth() { return width; }
    public int getEndCap() { return cap; }
    public int getLineJoin() { return join; }
}
