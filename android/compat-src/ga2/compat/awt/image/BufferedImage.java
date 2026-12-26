package ga2.compat.awt.image;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import ga2.compat.awt.Graphics;
import ga2.compat.awt.Graphics2D;
import ga2.compat.awt.Image;

public class BufferedImage extends Image implements RenderedImage {
    public static final int TYPE_CUSTOM = 0;
    public static final int TYPE_INT_RGB = 1;
    public static final int TYPE_INT_ARGB = 2;
    public static final int TYPE_INT_ARGB_PRE = 3;
    public static final int TYPE_INT_BGR = 4;
    public static final int TYPE_3BYTE_BGR = 5;
    public static final int TYPE_4BYTE_ABGR = 6;
    public static final int TYPE_4BYTE_ABGR_PRE = 7;
    public static final int TYPE_USHORT_565_RGB = 8;
    public static final int TYPE_USHORT_555_RGB = 9;
    public static final int TYPE_BYTE_GRAY = 10;
    public static final int TYPE_USHORT_GRAY = 11;
    public static final int TYPE_BYTE_BINARY = 12;
    public static final int TYPE_BYTE_INDEXED = 13;

    private final int width, height, imageType;
    private final Bitmap bitmap;
    private final WritableRaster raster;
    private final ColorModel colorModel;
    private boolean bufferDirty = false;
    private boolean bitmapDirty = false;

    public BufferedImage(int width, int height, int imageType) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.imageType = imageType;
        this.bitmap = Bitmap.createBitmap(this.width, this.height, Bitmap.Config.ARGB_8888);
        DataBuffer db;
        if (imageType == TYPE_3BYTE_BGR) {
            db = new DataBufferByte(this.width * this.height * 3);
        } else if (imageType == TYPE_4BYTE_ABGR || imageType == TYPE_4BYTE_ABGR_PRE) {
            db = new DataBufferByte(this.width * this.height * 4);
        } else if (imageType == TYPE_BYTE_GRAY || imageType == TYPE_BYTE_INDEXED) {
            db = new DataBufferByte(this.width * this.height);
        } else if (imageType == TYPE_USHORT_565_RGB || imageType == TYPE_USHORT_555_RGB) {
            db = new DataBufferUShort(this.width * this.height);
        } else {
            db = new DataBufferInt(this.width * this.height);
        }
        this.raster = new WritableRaster(this.width, this.height, db, this);
        boolean hasAlpha = imageType == TYPE_INT_ARGB || imageType == TYPE_INT_ARGB_PRE
                || imageType == TYPE_4BYTE_ABGR || imageType == TYPE_4BYTE_ABGR_PRE;
        this.colorModel = new ColorModel(32, hasAlpha);
    }

    public BufferedImage(int width, int height, int imageType, IndexColorModel cm) {
        this(width, height, imageType);
    }

    public static BufferedImage fromBitmap(Bitmap src) {
        if (src == null) return null;
        BufferedImage img = new BufferedImage(src.getWidth(), src.getHeight(), TYPE_INT_ARGB);
        int[] px = ((DataBufferInt) img.raster.getDataBuffer()).getData();
        src.getPixels(px, 0, src.getWidth(), 0, 0, src.getWidth(), src.getHeight());
        img.bitmap.setPixels(px, 0, src.getWidth(), 0, 0, src.getWidth(), src.getHeight());
        return img;
    }

    void markDirtyFromBuffer() { bufferDirty = true; }

    private void syncBufferToBitmap() {
        if (!bufferDirty) return;
        bufferDirty = false;
        DataBuffer db = raster.getDataBuffer();
        if (db instanceof DataBufferInt) {
            bitmap.setPixels(((DataBufferInt) db).getData(), 0, width, 0, 0, width, height);
        }
    }

    private void syncBitmapToBuffer() {
        if (!bitmapDirty) return;
        bitmapDirty = false;
        DataBuffer db = raster.getDataBuffer();
        if (db instanceof DataBufferInt) {
            bitmap.getPixels(((DataBufferInt) db).getData(), 0, width, 0, 0, width, height);
        }
    }

    public Bitmap toBitmap() {
        syncBufferToBitmap();
        return bitmap;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getWidth(ImageObserver observer) { return width; }
    public int getHeight(ImageObserver observer) { return height; }
    public int getType() { return imageType; }
    public ColorModel getColorModel() { return colorModel; }
    public WritableRaster getRaster() { syncBitmapToBuffer(); bufferDirty = true; return raster; }
    public Raster getData() { syncBitmapToBuffer(); bufferDirty = true; return raster; }

    public int getRGB(int x, int y) {
        syncBitmapToBuffer();
        if (raster.getDataBuffer() instanceof DataBufferInt) {
            return ((DataBufferInt) raster.getDataBuffer()).getData()[y * width + x];
        }
        return bitmap.getPixel(x, y);
    }

    public void setRGB(int x, int y, int rgb) {
        if (x < 0 || y < 0 || x >= width || y >= height) return;
        bitmap.setPixel(x, y, rgb);
        if (raster.getDataBuffer() instanceof DataBufferInt) {
            ((DataBufferInt) raster.getDataBuffer()).getData()[y * width + x] = rgb;
        }
    }

    public int[] getRGB(int startX, int startY, int w, int h, int[] rgbArray, int offset, int scansize) {
        syncBitmapToBuffer();
        if (rgbArray == null) rgbArray = new int[offset + h * scansize];
        syncBufferToBitmap();
        bitmap.getPixels(rgbArray, offset, scansize, startX, startY, w, h);
        return rgbArray;
    }

    public void setRGB(int startX, int startY, int w, int h, int[] rgbArray, int offset, int scansize) {
        syncBufferToBitmap();
        bitmap.setPixels(rgbArray, offset, scansize, startX, startY, w, h);
        bitmapDirty = true;
    }

    public Graphics2D createGraphics() {
        syncBufferToBitmap();
        bitmapDirty = true;
        return new Graphics2D(new Canvas(bitmap), this);
    }

    public void beforeDraw() {
        syncBufferToBitmap();
        bitmapDirty = true;
    }

    public Graphics getGraphics() { return createGraphics(); }

    public BufferedImage getSubimage(int x, int y, int w, int h) {
        syncBufferToBitmap();
        Bitmap sub = Bitmap.createBitmap(bitmap, x, y, w, h);
        return fromBitmap(sub);
    }
}
