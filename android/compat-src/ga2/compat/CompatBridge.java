package ga2.compat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

public final class CompatBridge {
    private static volatile Context appContext;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private CompatBridge() {}

    public static void setContext(Context ctx) {
        if (ctx != null) appContext = ctx.getApplicationContext();
    }

    public static Context getContext() {
        return appContext;
    }

    public static void toast(final String msg) {
        final Context ctx = appContext;
        if (ctx == null || msg == null) return;
        MAIN.post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show());
    }
}
