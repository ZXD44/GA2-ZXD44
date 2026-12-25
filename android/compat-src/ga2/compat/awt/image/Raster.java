package ga2.compat.awt.image;

public class Raster {
    protected final int width, height;
    protected final DataBuffer dataBuffer;

    public Raster(int width, int height, DataBuffer dataBuffer) {
        this.width = width;
        this.height = height;
        this.dataBuffer = dataBuffer;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getMinX() { return 0; }
    public int getMinY() { return 0; }
    public DataBuffer getDataBuffer() { return dataBuffer; }

    public int[] getPixels(int x, int y, int w, int h, int[] iArray) {
        if (iArray == null) iArray = new int[w * h * 4];
        if (dataBuffer instanceof DataBufferInt) {
            int[] src = ((DataBufferInt) dataBuffer).getData();
            for (int r = 0; r < h; r++) {
                for (int c = 0; c < w; c++) {
                    int argb = src[(y + r) * width + (x + c)];
                    int o = (r * w + c) * 4;
                    if (o + 3 < iArray.length) {
                        iArray[o] = (argb >> 16) & 0xFF;
                        iArray[o + 1] = (argb >> 8) & 0xFF;
                        iArray[o + 2] = argb & 0xFF;
                        iArray[o + 3] = (argb >>> 24) & 0xFF;
                    }
                }
            }
        }
        return iArray;
    }

    public Object getDataElements(int x, int y, int w, int h, Object outData) {
        if (dataBuffer instanceof DataBufferByte) {
            byte[] src = ((DataBufferByte) dataBuffer).getData();
            int bpp = Math.max(1, src.length / Math.max(1, width * height));
            byte[] out = outData instanceof byte[] ? (byte[]) outData : new byte[w * h * bpp];
            for (int r = 0; r < h; r++) {
                System.arraycopy(src, ((y + r) * width + x) * bpp, out, r * w * bpp, w * bpp);
            }
            return out;
        }
        int[] out = outData instanceof int[] ? (int[]) outData : new int[w * h];
        if (dataBuffer instanceof DataBufferInt) {
            int[] src = ((DataBufferInt) dataBuffer).getData();
            for (int r = 0; r < h; r++) {
                System.arraycopy(src, (y + r) * width + x, out, r * w, w);
            }
        }
        return out;
    }
}
