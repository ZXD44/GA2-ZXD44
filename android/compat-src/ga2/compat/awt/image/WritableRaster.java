package ga2.compat.awt.image;

public class WritableRaster extends Raster {
    private final BufferedImage owner;

    public WritableRaster(int width, int height, DataBuffer dataBuffer, BufferedImage owner) {
        super(width, height, dataBuffer);
        this.owner = owner;
    }

    public void setPixel(int x, int y, int[] iArray) {
        if (x < 0 || y < 0 || x >= width || y >= height || iArray == null) return;
        int r = iArray.length > 0 ? iArray[0] : 0;
        int g = iArray.length > 1 ? iArray[1] : r;
        int b = iArray.length > 2 ? iArray[2] : r;
        int a = iArray.length > 3 ? iArray[3] : 255;
        int argb = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
        if (dataBuffer instanceof DataBufferInt) {
            ((DataBufferInt) dataBuffer).getData()[y * width + x] = argb;
        }
        if (owner != null) owner.markDirtyFromBuffer();
    }

    public void setPixels(int x, int y, int w, int h, int[] iArray) {
        if (dataBuffer instanceof DataBufferInt && iArray != null) {
            int[] dst = ((DataBufferInt) dataBuffer).getData();
            for (int r = 0; r < h; r++) {
                for (int c = 0; c < w; c++) {
                    int o = (r * w + c) * 4;
                    if (o + 3 < iArray.length) {
                        dst[(y + r) * width + (x + c)] = ((iArray[o + 3] & 0xFF) << 24)
                                | ((iArray[o] & 0xFF) << 16) | ((iArray[o + 1] & 0xFF) << 8) | (iArray[o + 2] & 0xFF);
                    }
                }
            }
        }
        if (owner != null) owner.markDirtyFromBuffer();
    }

    public void setDataElements(int x, int y, int w, int h, Object inData) {
        if (inData instanceof int[] && dataBuffer instanceof DataBufferInt) {
            int[] src = (int[]) inData;
            int[] dst = ((DataBufferInt) dataBuffer).getData();
            for (int r = 0; r < h; r++) {
                System.arraycopy(src, r * w, dst, (y + r) * width + x, w);
            }
        } else if (inData instanceof byte[] && dataBuffer instanceof DataBufferByte) {
            byte[] src = (byte[]) inData;
            byte[] dst = ((DataBufferByte) dataBuffer).getData();
            int bpp = Math.max(1, dst.length / Math.max(1, width * height));
            for (int r = 0; r < h; r++) {
                System.arraycopy(src, r * w * bpp, dst, ((y + r) * width + x) * bpp, w * bpp);
            }
        }
        if (owner != null) owner.markDirtyFromBuffer();
    }
}
