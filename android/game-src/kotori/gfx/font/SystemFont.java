package kotori.gfx.font;

import java.text.BreakIterator;
import java.util.Arrays;
import java.util.Locale;
import kotori.gfx.GLGraphics;
import kotori.gfx.Registerable;

public class SystemFont extends BufferedFont implements Registerable {
    public static final int FLAG_BOLD = 1;
    public static final int FLAG_AA = 32;
    final int nativeref;
    int margin;

    static {
        format = 32993;
        type = 33639;
    }

    public static boolean activateFont(String fontfile) {
        return AndroidFont.activateFont(fontfile) != 0;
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
            case 0: this.bufw = 128; this.bufh = 256; break;
            case 1: this.bufw = 128; this.bufh = 512; break;
            case 2: this.bufw = 256; this.bufh = 512; break;
            case 3: this.bufw = 512; this.bufh = 512; break;
            default: this.bufw = 128; this.bufh = 512; break;
        }
        this.intrformat = _intrformat;
        this.needsinit = true;
        this.fontsize = fsize;
        this.nativeref = AndroidFont.init(fontname, fsize, flags);
        float[] lm = new float[3];
        AndroidFont.lineMetrics(this.nativeref, lm);
        this.avascent = lm[0];
        this.avdescent = lm[1];
        this.height = lm[2];
        this.canvash = (int) Math.ceil(Math.max(lm[2], fsize * 1.6f)) + 2;
        this.canvasw = 0;
    }

    public SystemFont(String fontname, int fsize, int flags, int cachesize, int _intrformat, float _leadingoffs) {
        this(fontname, fsize, flags, cachesize, _intrformat);
        this.leadingoffs = _leadingoffs;
    }

    public void setAltFont(String fontname, int fsize, int flags, int xoffs, int yoffs) {
        AndroidFont.setAltFont(this.nativeref, fontname, fsize, flags, xoffs, yoffs);
    }

    public void setFormat(int _intrformat) {
        this.intrformat = _intrformat;
        this.needsinit = true;
    }

    void initFont() {
        this.margin = 1;
        if (this.tables != null) {
            for (int l = 0; l < this.tables.length; ++l) this.tables[l].dispose();
            this.tables = null;
        }
        this.clearCharacters();
        int linenum = Math.max(1, this.bufh / Math.max(1, this.canvash + 1));
        this.tables = new BufferedFont.AllocTable[linenum];
        for (int l = 0; l < linenum; ++l) {
            this.tables[l] = new BufferedFont.AllocTable(l * (this.canvash + 1), this.bufw);
        }
        this.needssetup = true;
        this.needsinit = false;
    }

    BufferedFont.BufferedCharacter createChar(char c) {
        return new SystemFontCharacter(String.valueOf(c));
    }

    private static boolean hasThai(String s, int start, int end) {
        for (int i = start; i < end; i++) if (AndroidFont.isThai(s.charAt(i))) return true;
        return false;
    }

    // Shape a consonant together with its vowels and tone, including SARA AM.
    private static int next(String s, int i, int end) {
        char c = s.charAt(i++);
        if (c < 'ก' || c > 'ฮ') return i;
        int limit = Math.min(i + 3, end);
        while (i < limit) {
            c = s.charAt(i);
            if (c == 'ำ') return i + 1;
            if (c != 'ั' && !(c >= 'ิ' && c <= 'ฺ') && !(c >= '็' && c <= '๎')) break;
            i++;
        }
        return i;
    }

    private synchronized BufferedCharacter cluster(String s, int i, int end) {
        if (end == i + 1) return (BufferedCharacter)getCharacter(s.charAt(i));
        if (needsinit) initFont();
        // Four 7-bit Thai offsets fit in a key separate from all UTF-16 chars.
        int key = 1 << 28;
        for (int j = i; j < end; j++) key |= (s.charAt(j) - 0xe00) << (7 * (j - i));
        BufferedCharacter glyph = (BufferedCharacter) chars.get(key);
        if (glyph == null) {
            glyph = new SystemFontCharacter(s.substring(i, end));
            chars.put(key, glyph);
        }
        return glyph;
    }

    @Override public void draw(String s, int start, int end, float x, float y, GLGraphics g) {
        draw(s, start, end, x, y, null, g);
    }

    @Override public void draw(String s, int start, int end, float x, float y, GLFontLayout layout, GLGraphics g) {
        if (!hasThai(s, start, end)) {
            if (layout == null) super.draw(s, start, end, x, y, g);
            else super.draw(s, start, end, x, y, layout, g);
            return;
        }
        if (!resident(g)) setUpBuffer(g);
        g.kglSetBlend(1);
        g.kglBindTexture(id);
        for (int i = start, j; i < end; i = j) {
            j = next(s, i, end);
            cluster(s, i, j).prepare(g, false);
        }
        float origin = x;
        float sx = layout == null ? 1 : layout.widthscale;
        float sy = layout == null ? 1 : layout.heightscale;
        g.kglBegin(7);
        for (int i = start, j; i < end; i = j) {
            j = next(s, i, end);
            if (s.charAt(i) == '\n') {
                x = origin;
                y += (height + leadingoffs) * sy;
                continue;
            }
            BufferedCharacter glyph = cluster(s, i, j);
            if (layout == null) glyph.draw(x, y, g, false);
            else glyph.draw(x, y, sx, sy, layout.italicangle, g, false);
            x += glyph.getAdvance() * sx + (layout == null ? 0 : layout.advance);
        }
        g.kglEnd();
    }

    @Override public float getStringWidth(String s, int start, int end) {
        return getStringWidth(s, start, end, null);
    }

    @Override public float getStringWidth(String s, int start, int end, GLFontLayout layout) {
        if (!hasThai(s, start, end)) return layout == null ? super.getStringWidth(s, start, end)
                : super.getStringWidth(s, start, end, layout);
        float width = 0;
        for (int i = start, j; i < end; i = j) {
            j = next(s, i, end);
            float w = cluster(s, i, j).getAdvance();
            width += layout == null ? w : w * layout.widthscale + (i == start ? 0 : layout.advance);
        }
        return width;
    }

    @Override public int[] countLine_(String s, int start, int end, float width, GLFontLayout layout, boolean returns) {
        if (!hasThai(s, start, end)) return super.countLine_(s, start, end, width, layout, returns);
        BreakIterator words = BreakIterator.getLineInstance(new Locale("th"));
        words.setText(s);
        int[] breaks = new int[end - start];
        int count = 0;
        for (int line = start; line < end;) {
            float used = 0;
            int cut = end;
            for (int i = line, j; i < end; i = j) {
                j = next(s, i, end);
                if (returns && s.charAt(i) == '\n') { cut = j; break; }
                float w = cluster(s, i, j).getAdvance();
                used += layout == null ? w : w * layout.widthscale + (i == line ? 0 : layout.advance);
                if (used > width && i > line) {
                    int word = words.preceding(i + 1);
                    cut = word > line && next(s, word - 1, end) == word
                            && Character.getType(s.charAt(word)) != Character.NON_SPACING_MARK ? word : i;
                    break;
                }
            }
            if (cut == end && (!returns || s.charAt(end - 1) != '\n')) break;
            breaks[count++] = cut;
            line = cut;
        }
        return count == 0 ? null : Arrays.copyOf(breaks, count);
    }

    @Override public int countLine(String s, int start, int end, float w, GLFontLayout layout, boolean returns) {
        if (!hasThai(s, start, end)) return super.countLine(s, start, end, w, layout, returns);
        int[] lines = countLine_(s, start, end, w, layout, returns);
        return lines == null ? 1 : 1 + lines.length;
    }

    @Override public int getWrapIndex(String s, int start, int end, float w, GLFontLayout layout, boolean returns) {
        if (!hasThai(s, start, end)) return super.getWrapIndex(s, start, end, w, layout, returns);
        int[] lines = countLine_(s, start, end, w, layout, returns);
        return lines == null ? -1 : lines[0];
    }

    public float getAscent() {
        return this.avascent;
    }

    public float getDescent() {
        return this.avdescent;
    }

    public class SystemFontCharacter extends BufferedFont.BufferedCharacter {
        public boolean usealt;

        final String glyph;

        SystemFontCharacter(String text) {
            super(text.charAt(0));
            this.glyph = text;
            SystemFont sf = SystemFont.this;
            synchronized (sf) {
                float[] m = new float[8];
                AndroidFont.measure(sf.nativeref, text, m);
                this.cwidth = (int) m[0];
                this.cheight = (int) m[1];
                this.ascent = m[2];
                this.descent = m[3];
                this.advance = m[4];
                this.lsb = m[5];
                this.cy = (int) m[6];
                this.usealt = m[7] != 0.0f;
            }
        }

        void createCache(GLGraphics g) {
            g.kglUnpackMode(0, 0, 0, 4);
            if (this.cwidth <= 0 || this.cheight <= 0) return;
            byte[] buf = new byte[this.cwidth * this.cheight];
            synchronized (SystemFont.this) {
                AndroidFont.renderGlyph(SystemFont.this.nativeref, this.glyph, this.cwidth, this.cheight,
                        this.cy, this.lsb, this.usealt, buf);
            }
            g.kglTexSubImage2D(3553, 0, this.allocpos, this.table.y, this.cwidth, this.cheight, 6406, 5121, buf);
        }
    }
}
