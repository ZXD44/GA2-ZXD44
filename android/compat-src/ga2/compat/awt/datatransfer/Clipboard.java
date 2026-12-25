package ga2.compat.awt.datatransfer;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import ga2.compat.CompatBridge;

public class Clipboard {
    private final String name;
    private Transferable contents;

    public Clipboard(String name) { this.name = name; }
    public String getName() { return name; }

    public synchronized void setContents(Transferable t, ClipboardOwner owner) {
        this.contents = t;
        Context ctx = CompatBridge.getContext();
        if (ctx != null && t != null && t.isDataFlavorSupported(DataFlavor.stringFlavor)) {
            try {
                Object val = t.getTransferData(DataFlavor.stringFlavor);
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && val != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("GA2", String.valueOf(val)));
                }
            } catch (Exception ignored) {}
        }
    }

    public synchronized Transferable getContents(Object requestor) {
        Context ctx = CompatBridge.getContext();
        if (ctx != null) {
            try {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence text = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx);
                    if (text != null) return new StringSelection(text.toString());
                }
            } catch (Exception ignored) {}
        }
        return contents;
    }
}
