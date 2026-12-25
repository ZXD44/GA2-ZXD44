package ga2.compat.awt.image;

public class ColorModel {
    private final int pixelBits;
    private final boolean hasAlpha;

    public ColorModel(int bits) { this(bits, true); }
    public ColorModel(int bits, boolean hasAlpha) { this.pixelBits = bits; this.hasAlpha = hasAlpha; }
    public int getPixelSize() { return pixelBits; }
    public boolean hasAlpha() { return hasAlpha; }
}
