// Web port of kotori.gfx.font.SystemFont (decompiled original + FontWeb backend instead of
// the GDI natives in ktpraf.dll). The buffer/atlas logic in BufferedFont stays untouched.
package kotori.gfx.font;

import kotori.gfx.GLGraphics;
import kotori.gfx.Registerable;
import kotori.gfx.font.BufferedFont;

public class SystemFont
extends BufferedFont
implements Registerable {
    public static final int FLAG_BOLD = 1;
    public static final int FLAG_AA = 32;
    final int nativeref;
    int margin;

    static {
        format = 32993;
        type = 33639;
    }

    public static boolean activateFont(String fontfile) {
        return FontWeb.activateFont(fontfile) != 0;
    }

    public static SystemFont create(String name, int size, int flags, int cache, int format, float leading) {
        return new SystemFont(name, size, flags, cache, format, leading);
    }

    public static SystemFont create(String name, int size, int flags, int cache, int format, float leading, float atlas) {
        return create(name, size, flags, cache, format, leading);
    }

    public SystemFont(String fontname, int fsize, int flags) {
        this(fontname, fsize, 0, 1, 6406);
    }

    public SystemFont(String fontname, int fsize, int flags, int cachesize, int _intrformat) {
        switch (cachesize) {
            case 0: {
                this.bufw = 128;
                this.bufh = 256;
                break;
            }
            case 1: {
                this.bufw = 128;
                this.bufh = 512;
                break;
            }
            case 2: {
                this.bufw = 256;
                this.bufh = 512;
                break;
            }
            case 3: {
                this.bufw = 512;
                this.bufh = 512;
                break;
            }
            default: {
                this.bufw = 128;
                this.bufh = 512;
            }
        }
        this.intrformat = _intrformat;
        this.needsinit = true;
        this.fontsize = fsize;
        this.nativeref = FontWeb.init(fontname, fsize, flags);
        float[] lm = new float[3];
        FontWeb.lineMetrics(this.nativeref, lm);
        this.avascent = lm[0];
        this.avdescent = lm[1];
        this.height = lm[2];
        // row pitch of the glyph atlas (native n_init used to set this)
        this.canvash = (int)Math.ceil(lm[2]) + 2;
        this.canvasw = 0;
    }

    public SystemFont(String fontname, int fsize, int flags, int cachesize, int _intrformat, float _leadingoffs) {
        this(fontname, fsize, flags, cachesize, _intrformat);
        this.leadingoffs = _leadingoffs;
    }

    public void setAltFont(String fontname, int fsize, int flags, int xoffs, int yoffs) {
        FontWeb.setAltFont(this.nativeref, fontname, fsize, flags, xoffs, yoffs);
    }

    public void setFormat(int _intrformat) {
        this.intrformat = _intrformat;
        this.needsinit = true;
    }

    void initFont() {
        this.margin = 1;
        if (this.tables != null) {
            int l = 0;
            while (l < this.tables.length) {
                this.tables[l].dispose();
                ++l;
            }
            this.tables = null;
        }
        this.clearCharacters();
        int linenum = this.bufh / (this.canvash + 1);
        this.tables = new BufferedFont.AllocTable[linenum];
        int l = 0;
        while (l < linenum) {
            this.tables[l] = new BufferedFont.AllocTable(l * (this.canvash + 1), this.bufw);
            ++l;
        }
        this.needssetup = true;
        this.needsinit = false;
    }

    BufferedFont.BufferedCharacter createChar(char c) {
        return new SystemFontCharacter(c);
    }

    public float getAscent() {
        return this.avascent;
    }

    public float getDescent() {
        return this.avdescent;
    }

    public class SystemFontCharacter
    extends BufferedFont.BufferedCharacter {
        public boolean usealt;

        SystemFontCharacter(char c) {
            super(c);
            SystemFont sf = SystemFont.this;
            synchronized (sf) {
                float[] m = new float[8];
                FontWeb.measure(sf.nativeref, c, m);
                this.cwidth = (int)m[0];
                this.cheight = (int)m[1];
                this.ascent = m[2];
                this.descent = m[3];
                this.advance = m[4];
                this.lsb = m[5];
                this.cy = (int)m[6];
                this.usealt = m[7] != 0.0f;
            }
        }

        void createCache(GLGraphics g) {
            g.kglUnpackMode(0, 0, 0, 4);
            if (this.cwidth <= 0 || this.cheight <= 0) {
                return;
            }
            byte[] buf = new byte[this.cwidth * this.cheight];
            synchronized (SystemFont.this) {
                FontWeb.renderGlyph(SystemFont.this.nativeref, this.chr, this.cwidth, this.cheight,
                        this.cy, this.lsb, this.usealt, buf);
            }
            g.kglTexSubImage2D(3553, 0, this.allocpos, this.table.y, this.cwidth, this.cheight, 6406, 5121, buf);
        }
    }
}
