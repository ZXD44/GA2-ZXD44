package kotori.gfx;

import java.awt.image.BufferedImage;

public final class MovieTexture {
    private MovieTexture() {}

    public static native void decodeJpeg(byte[] encoded, int width, int height, byte[] rgb);

    public static void upload(BufferedImage frame, int target, int x, int y) {
        int w = frame.getWidth(), h = frame.getHeight();
        int[] argb = frame.getRGB(0, 0, w, h, null, 0, w);
        byte[] rgba = new byte[argb.length * 4];
        int i = 0;
        for (int pixel : argb) {
            rgba[i++] = (byte)(pixel >>> 16);
            rgba[i++] = (byte)(pixel >>> 8);
            rgba[i++] = (byte)pixel;
            rgba[i++] = (byte)(pixel >>> 24);
        }
        GLWeb.n_kglTexSubImage2D(target, 0, x, y, w, h, 6408, 5121, rgba);
    }
}
