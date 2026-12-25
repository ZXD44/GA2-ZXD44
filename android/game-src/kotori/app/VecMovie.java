package kotori.app;

import ga2.compat.awt.image.BufferedImage;
import java.io.File;

/** Lightweight Android VecMovie override (avoids 5.7 MB desktop ffdec_lib.jar SWF decompiler). */
public class VecMovie implements AutoCloseable {
    private int w = 64;
    private int h = 64;
    private Clip rootclip = new Clip();

    public synchronized void setImageSize(int width, int height) {
        if (width > 0 && height > 0) {
            this.w = width;
            this.h = height;
        }
    }

    public void setFile(File file) {}

    public synchronized void setData(byte[] data, int offset, int length) {
        this.rootclip = new Clip();
    }

    public synchronized float getParamf(int parameter) {
        return parameter == 0 ? 12.0f : 0.0f;
    }

    public synchronized Clip getRootClip() {
        return this.rootclip;
    }

    public synchronized Clip getHitClip(int x, int y) {
        return null;
    }

    public synchronized BufferedImage renderFrame(int frame) {
        return new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
    }

    public synchronized void drawToTexture(int target, int x, int y) {}

    @Override
    public synchronized void close() {
        this.rootclip = null;
    }

    public final class Clip {
        private int frm;

        public boolean isValid() { return true; }
        public String getName() { return ""; }
        public int getFrameNum() { return 1; }
        public int getCurrentFrame() { return this.frm; }
        public void moveFrame(int frame) { this.frm = Math.max(0, frame); }
        public float getParamf(int parameter) { return parameter == 1 ? 1.0f : 0.0f; }
    }
}
