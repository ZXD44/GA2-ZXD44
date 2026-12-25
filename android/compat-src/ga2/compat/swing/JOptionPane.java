package ga2.compat.swing;

import android.util.Log;
import ga2.compat.CompatBridge;
import ga2.compat.awt.Component;

public class JOptionPane {
    public static final int ERROR_MESSAGE = 0;
    public static final int INFORMATION_MESSAGE = 1;
    public static final int WARNING_MESSAGE = 2;
    public static final int QUESTION_MESSAGE = 3;
    public static final int PLAIN_MESSAGE = -1;
    public static final int YES_NO_OPTION = 0;
    public static final int YES_NO_CANCEL_OPTION = 1;
    public static final int OK_CANCEL_OPTION = 2;
    public static final int YES_OPTION = 0;
    public static final int NO_OPTION = 1;
    public static final int CANCEL_OPTION = 2;
    public static final int OK_OPTION = 0;

    public static void showMessageDialog(Component parent, Object message) {
        showMessageDialog(parent, message, "GetFlix2", INFORMATION_MESSAGE);
    }

    public static void showMessageDialog(Component parent, Object message, String title, int messageType) {
        String text = (title != null ? title + ": " : "") + String.valueOf(message);
        Log.i("GA2-Dialog", text);
        CompatBridge.toast(text);
    }

    public static int showConfirmDialog(Component parent, Object message, String title, int optionType) {
        Log.i("GA2-Dialog", "confirm " + title + ": " + message);
        return YES_OPTION;
    }

    public static int showConfirmDialog(Component parent, Object message) {
        return showConfirmDialog(parent, message, "GetFlix2", YES_NO_OPTION);
    }
}
