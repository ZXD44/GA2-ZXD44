package ga2.compat.awt;

import android.graphics.Typeface;
import java.io.File;
import java.io.InputStream;

public class Font {
    public static final int PLAIN = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int TRUETYPE_FONT = 0;

    private final String name;
    private final int style;
    private final float size;
    private final Typeface typeface;

    public Font(String name, int style, int size) {
        this(name, style, (float) size, resolveTypeface(name, style));
    }

    private Font(String name, int style, float size, Typeface tf) {
        this.name = name != null ? name : "SansSerif";
        this.style = style;
        this.size = size;
        this.typeface = tf != null ? tf : Typeface.DEFAULT;
    }

    private static Typeface resolveTypeface(String name, int style) {
        int ts = Typeface.NORMAL;
        if ((style & BOLD) != 0 && (style & ITALIC) != 0) ts = Typeface.BOLD_ITALIC;
        else if ((style & BOLD) != 0) ts = Typeface.BOLD;
        else if ((style & ITALIC) != 0) ts = Typeface.ITALIC;
        return Typeface.create(name != null ? name : Typeface.SANS_SERIF.toString(), ts);
    }

    public static Font createFont(int fontFormat, InputStream fontStream) {
        return new Font("SansSerif", PLAIN, 12);
    }

    public static Font createFont(int fontFormat, File fontFile) {
        try {
            Typeface tf = Typeface.createFromFile(fontFile);
            return new Font(fontFile.getName(), PLAIN, 12f, tf);
        } catch (Exception e) {
            return new Font("SansSerif", PLAIN, 12);
        }
    }

    public String getName() { return name; }
    public String getFamily() { return name; }
    public int getStyle() { return style; }
    public int getSize() { return Math.round(size); }
    public float getSize2D() { return size; }
    public boolean isBold() { return (style & BOLD) != 0; }
    public boolean isItalic() { return (style & ITALIC) != 0; }
    public Font deriveFont(float newSize) { return new Font(name, style, newSize, typeface); }
    public Font deriveFont(int newStyle) { return new Font(name, newStyle, size, resolveTypeface(name, newStyle)); }
    public Font deriveFont(int newStyle, float newSize) { return new Font(name, newStyle, newSize, resolveTypeface(name, newStyle)); }
    public Typeface getTypeface() { return typeface; }
}
