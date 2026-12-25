package ga2.compat.awt;

import android.content.Context;
import android.util.DisplayMetrics;
import ga2.compat.CompatBridge;

public class GraphicsDevice {
    private static DisplayMode currentMode() {
        Context ctx = CompatBridge.getContext();
        if (ctx != null) {
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            return new DisplayMode(Math.max(dm.widthPixels, dm.heightPixels),
                    Math.min(dm.widthPixels, dm.heightPixels), 32, 60);
        }
        return new DisplayMode(1280, 720, 32, 60);
    }

    public DisplayMode getDisplayMode() { return currentMode(); }
    public DisplayMode[] getDisplayModes() {
        return new DisplayMode[]{
            currentMode(),
            new DisplayMode(1280, 720, 32, 60),
            new DisplayMode(1024, 768, 32, 60),
            new DisplayMode(800, 600, 32, 60)
        };
    }
    public GraphicsConfiguration getDefaultConfiguration() { return new GraphicsConfiguration(); }
}
