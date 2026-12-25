package kotori.gfx.font;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import ga2.android.AndroidPaths;
import java.io.File;
import java.util.HashMap;
import java.util.Locale;

/** Android Typeface + Paint + Bitmap glyph rasterizer backing SystemFont. */
public final class AndroidFont {
    private static final class FontEntry {
        final Paint paint;
        Paint altPaint;
        int altX, altY;
        final float ascent, descent, height;

        FontEntry(Paint p) {
            this.paint = p;
            Paint.FontMetrics fm = p.getFontMetrics();
            this.ascent = Math.max(1f, -fm.ascent);
            this.descent = Math.max(0f, fm.descent);
            this.height = Math.max(1f, fm.descent - fm.ascent);
        }
    }

    private static final HashMap<String, Typeface> loadedFonts = new HashMap<>();
    private static final HashMap<Integer, FontEntry> entries = new HashMap<>();
    private static Typeface fallbackCjk;
    private static int nextId = 1;
    private static Bitmap scratchBmp;
    private static int[] scratchPx;

    private AndroidFont() {}

    public static synchronized int activateFont(String fontfile) {
        if (fontfile == null || fontfile.isEmpty()) return 0;
        File f = AndroidPaths.resolveFile(fontfile);
        if (!f.isFile()) return 0;
        try {
            Typeface tf = Typeface.createFromFile(f);
            if (tf == null) return 0;
            String name = f.getName().toLowerCase(Locale.ROOT);
            loadedFonts.put(name, tf);
            int dot = name.lastIndexOf('.');
            if (dot > 0) loadedFonts.put(name.substring(0, dot), tf);
            if (fallbackCjk == null) fallbackCjk = tf;
            return 1;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static Typeface resolveTypeface(String name, boolean bold) {
        Typeface tf = null;
        if (name != null) {
            String key = name.toLowerCase(Locale.ROOT);
            tf = loadedFonts.get(key);
            if (tf == null && key.contains("yahei")) tf = loadedFonts.get(bold ? "msyhbd" : "msyh");
            if (tf == null && key.contains("mingliu")) tf = loadedFonts.get("mingliu");
        }
        if (tf == null) tf = fallbackCjk != null ? fallbackCjk : Typeface.SANS_SERIF;
        return bold ? Typeface.create(tf, Typeface.BOLD) : tf;
    }

    private static Paint makePaint(String name, int size, int flags) {
        boolean bold = (flags & 1) != 0;
        boolean aa = (flags & 32) != 0 || true;
        Paint p = new Paint();
        p.setTypeface(resolveTypeface(name, bold));
        p.setTextSize(Math.max(1f, size));
        p.setAntiAlias(aa);
        p.setSubpixelText(true);
        p.setTextScaleX(0.90f);
        p.setColor(Color.WHITE);
        p.setFilterBitmap(true);
        if (bold && !p.getTypeface().isBold()) p.setFakeBoldText(true);
        return p;
    }

    public static synchronized int init(String name, int size, int flags) {
        int id = nextId++;
        entries.put(id, new FontEntry(makePaint(name, size, flags)));
        return id;
    }

    public static synchronized void setAltFont(int ref, String name, int size, int flags, int xoffs, int yoffs) {
        FontEntry fe = entries.get(ref);
        if (fe == null) return;
        fe.altPaint = makePaint(name, size, flags);
        fe.altX = xoffs;
        fe.altY = yoffs;
    }

    public static synchronized void lineMetrics(int ref, float[] out) {
        FontEntry fe = entries.get(ref);
        if (fe == null) {
            out[0] = 10f; out[1] = 2f; out[2] = 12f;
            return;
        }
        out[0] = fe.ascent;
        out[1] = fe.descent;
        out[2] = fe.height;
    }

    public static synchronized void measure(int ref, char c, float[] out) {
        FontEntry fe = entries.get(ref);
        if (fe == null) {
            out[0] = 0; out[1] = 0; out[2] = 0; out[3] = 0; out[4] = 4; out[5] = 0; out[6] = 0; out[7] = 0;
            return;
        }
        boolean useAlt = fe.altPaint != null && c > 0x7F;
        Paint p = useAlt ? fe.altPaint : fe.paint;
        String s = String.valueOf(c);
        float adv = p.measureText(s);
        if (Character.isWhitespace(c)) {
            out[0] = 0; out[1] = 0; out[2] = fe.ascent; out[3] = fe.descent;
            out[4] = adv; out[5] = 0; out[6] = 0; out[7] = useAlt ? 1f : 0f;
            return;
        }
        Rect bounds = new Rect();
        p.getTextBounds(s, 0, 1, bounds);
        int w = Math.max(1, bounds.width() + 2);
        int h = Math.max(1, bounds.height() + 2);
        int lsb = bounds.left - 1;
        int cy = bounds.top - 1;
        out[0] = w;
        out[1] = h;
        out[2] = Math.max(0f, -bounds.top);
        out[3] = Math.max(0f, bounds.bottom);
        out[4] = adv;
        out[5] = lsb;
        out[6] = cy;
        out[7] = useAlt ? 1f : 0f;
    }

    public static synchronized void renderGlyph(int ref, char c, int w, int h, int cy, float lsb, boolean useAlt, byte[] out) {
        FontEntry fe = entries.get(ref);
        if (fe == null || w <= 0 || h <= 0 || out.length < w * h) return;
        Paint p = (useAlt && fe.altPaint != null) ? fe.altPaint : fe.paint;
        if (scratchBmp == null || scratchBmp.getWidth() < w || scratchBmp.getHeight() < h) {
            int nw = Math.max(64, w);
            int nh = Math.max(64, h);
            scratchBmp = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
            scratchPx = new int[nw * nh];
        }
        scratchBmp.eraseColor(0);
        Canvas canvas = new Canvas(scratchBmp);
        float dx = -lsb + (useAlt ? fe.altX : 0);
        float dy = -cy + (useAlt ? fe.altY : 0);
        canvas.drawText(String.valueOf(c), dx, dy, p);
        scratchBmp.getPixels(scratchPx, 0, w, 0, 0, w, h);
        int total = w * h;
        for (int i = 0; i < total; i++) {
            out[i] = (byte) ((scratchPx[i] >>> 24) & 0xFF);
        }
    }
}
