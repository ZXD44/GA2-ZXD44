package ga2.compat.awt;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import ga2.compat.CompatBridge;
import java.io.File;
import java.io.IOException;
import java.net.URI;

public class Desktop {
    public enum Action { OPEN, EDIT, PRINT, MAIL, BROWSE }

    private static final Desktop INSTANCE = new Desktop();

    public static boolean isDesktopSupported() { return true; }
    public static Desktop getDesktop() { return INSTANCE; }
    public boolean isSupported(Action action) { return action == Action.BROWSE; }

    public void browse(URI uri) throws IOException {
        Context ctx = CompatBridge.getContext();
        if (ctx != null && uri != null) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        }
    }

    public void open(File file) throws IOException {}
}
