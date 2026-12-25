package ga2.compat.awt;

import android.graphics.Paint;

public class FontMetrics {
    protected final Font font;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public FontMetrics(Font font) {
        this.font = font != null ? font : new Font("SansSerif", Font.PLAIN, 12);
        paint.setTypeface(this.font.getTypeface());
        paint.setTextSize(this.font.getSize2D());
    }

    public Font getFont() { return font; }
    public int stringWidth(String str) { return str == null ? 0 : Math.round(paint.measureText(str)); }
    public int charWidth(char ch) { return Math.round(paint.measureText(String.valueOf(ch))); }
    public int getAscent() { return Math.round(-paint.ascent()); }
    public int getDescent() { return Math.round(paint.descent()); }
    public int getLeading() { return Math.round(paint.getFontMetrics().leading); }
    public int getHeight() { return getAscent() + getDescent() + getLeading(); }
}
