package ga2.compat.awt.image;

public class IndexColorModel extends ColorModel {
    private final int mapSize;
    private final int[] rgb;

    public IndexColorModel(int bits, int size, byte[] r, byte[] g, byte[] b) {
        this(bits, size, r, g, b, (byte[]) null);
    }

    public IndexColorModel(int bits, int size, byte[] r, byte[] g, byte[] b, byte[] a) {
        super(bits, a != null);
        this.mapSize = size;
        this.rgb = new int[size];
        for (int i = 0; i < size; i++) {
            int ai = a != null ? (a[i] & 0xFF) : 0xFF;
            this.rgb[i] = (ai << 24) | ((r[i] & 0xFF) << 16) | ((g[i] & 0xFF) << 8) | (b[i] & 0xFF);
        }
    }

    public int getMapSize() { return mapSize; }
    public int getRGB(int pixel) { return pixel >= 0 && pixel < rgb.length ? rgb[pixel] : 0; }
}
