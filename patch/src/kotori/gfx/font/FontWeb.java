// Web port: browser-side font backend (replaces the GDI glyph rasterizer in ktpraf.dll).
// All methods are implemented in web/font.js (canvas2D measureText + fillText).
package kotori.gfx.font;

public final class FontWeb {
    private FontWeb() {
    }

    /** Registers a font file under the game directory, e.g. "bin/msyh.ttf". */
    public static native int activateFont(String fontfile);

    /** Creates a font handle from a font name, pixel size and KWT flags (1=bold). */
    public static native int init(String fontname, int size, int flags);

    public static native void setAltFont(int ref, String fontname, int size, int flags, int xoffs, int yoffs);

    /** out[0]=lineAscent, out[1]=lineDescent, out[2]=lineHeight */
    public static native void lineMetrics(int ref, float[] out);

    /** out[0]=cwidth, out[1]=cheight, out[2]=glyphAscent, out[3]=glyphDescent, out[4]=advance, out[5]=lsb, out[6]=cy, out[7]=usealt */
    public static native void measure(int ref, int ch, float[] out);

    /** Writes the glyph alpha bitmap (cwidth*cheight bytes) into out. */
    public static native void renderGlyph(int ref, int ch, int cwidth, int cheight, int cy, float lsb, boolean usealt, byte[] out);
}
