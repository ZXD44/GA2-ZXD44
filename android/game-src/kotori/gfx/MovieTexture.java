package kotori.gfx;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import ga2.compat.awt.image.BufferedImage;

public final class MovieTexture {
    private MovieTexture() {}

    public static void decodeJpeg(byte[] data, int width, int height, byte[] outRgb) {
        if (data == null || outRgb == null || width <= 0 || height <= 0) return;
        Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
        if (bmp == null) return;
        if (bmp.getWidth() != width || bmp.getHeight() != height) {
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, width, height, true);
            if (scaled != bmp) bmp.recycle();
            bmp = scaled;
        }
        int[] pixels = new int[width * height];
        bmp.getPixels(pixels, 0, width, 0, 0, width, height);
        bmp.recycle();
        // Bottom-up RGB buffer expected by kotori.gfx.img.JpegGLImage
        for (int y = 0; y < height; y++) {
            int srcRow = (height - 1 - y) * width;
            int dstRow = y * width * 3;
            for (int x = 0; x < width; x++) {
                int argb = pixels[srcRow + x];
                int o = dstRow + x * 3;
                if (o + 2 < outRgb.length) {
                    outRgb[o] = (byte) ((argb >> 16) & 0xFF);
                    outRgb[o + 1] = (byte) ((argb >> 8) & 0xFF);
                    outRgb[o + 2] = (byte) (argb & 0xFF);
                }
            }
        }
    }

    public static void upload(BufferedImage img, GLGraphics g, int texId, int format) {
        if (img == null) return;
        int w = img.getWidth();
        int h = img.getHeight();
        int[] pixels = new int[w * h];
        img.toBitmap().getPixels(pixels, 0, w, 0, 0, w, h);
        GLAndroid.n_kglTexImage2D(texId, 3553, 0, 6408, w, h, 0, 32993, 33639, pixels);
    }
}
