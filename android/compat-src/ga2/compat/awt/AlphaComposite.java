package ga2.compat.awt;

public final class AlphaComposite implements Composite {
    public static final int CLEAR = 1;
    public static final int SRC = 2;
    public static final int SRC_OVER = 3;
    public static final int DST_OVER = 4;
    public static final int SRC_IN = 5;
    public static final int DST_IN = 6;
    public static final int SRC_OUT = 7;
    public static final int DST_OUT = 8;
    public static final int DST = 9;
    public static final int SRC_ATOP = 10;
    public static final int DST_ATOP = 11;
    public static final int XOR = 12;

    public static final AlphaComposite Clear = new AlphaComposite(CLEAR, 1f);
    public static final AlphaComposite Src = new AlphaComposite(SRC, 1f);
    public static final AlphaComposite SrcOver = new AlphaComposite(SRC_OVER, 1f);

    private final int rule;
    private final float alpha;

    private AlphaComposite(int rule, float alpha) {
        this.rule = rule;
        this.alpha = Math.max(0f, Math.min(1f, alpha));
    }

    public static AlphaComposite getInstance(int rule) { return new AlphaComposite(rule, 1f); }
    public static AlphaComposite getInstance(int rule, float alpha) { return new AlphaComposite(rule, alpha); }
    public int getRule() { return rule; }
    public float getAlpha() { return alpha; }
}
