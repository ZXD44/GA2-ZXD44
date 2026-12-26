package ga2.android;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import ga2.compat.CompatBridge;
import java.io.InputStream;
import kotori.gfx.img.ArrayGLImage;
import kotori.gfx.img.GLImageTexture;
import kotori.kwt.ImageFigure;

public final class TitleArt {
    public static void install(kotori.kwt.Container root) {
        try (InputStream in = CompatBridge.getContext().getAssets().open("skyline.png")) {
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            int w = bitmap.getWidth(), h = bitmap.getHeight();
            ArrayGLImage image = new ArrayGLImage(w, h, 6408, 32821);
            int[] pixels = (int[]) image.getPixels();
            bitmap.getPixels(pixels, (h - 1) * w, -w, 0, 0, w, h);
            bitmap.recycle();
            for (int i = 0; i < pixels.length; i++) pixels[i] = Integer.rotateLeft(pixels[i], 8);
            ImageFigure art = new ImageFigure(new GLImageTexture(image)) {
                @Override public void paint(kotori.kwt.KWTGraphics g) {
                    if (getTexture().register(g)) super.paint(g);
                }
            };
            art.setRect(-80, 0, 1440, 720);
            // The first title entry paints the original sky above the login form.
            root.insertFigure(art, Math.min(1, root.getEntryCount()));
        } catch (java.io.IOException | RuntimeException e) {
            android.util.Log.w("TitleArt", "Background unavailable", e);
        }
    }
}
