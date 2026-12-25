package ga2.compat.swing;

import android.os.Handler;
import android.os.Looper;

public final class SwingUtilities {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private SwingUtilities() {}
    public static void invokeLater(Runnable r) { if (r != null) MAIN.post(r); }
    public static boolean isEventDispatchThread() { return Looper.myLooper() == Looper.getMainLooper(); }
}
