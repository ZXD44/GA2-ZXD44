package ga2.compat.awt.font;

import ga2.compat.awt.Shape;
import ga2.compat.awt.geom.GeneralPath;

public class GlyphVector {
    public int getNumGlyphs() { return 0; }
    public Shape getOutline(float x, float y) { return new GeneralPath(); }
    public GlyphMetrics getGlyphMetrics(int glyphIndex) { return new GlyphMetrics(); }
}
