// Web port JS bridge for CheerpJ. Every native is implemented in web/runtime.js
// under the JNI-style name Java_ga2web_WebRuntime_<method> (underscores -> _1).
package ga2web;

public final class WebRuntime {
    private WebRuntime() {
    }

    public static native void log(String s);
    public static native int posterTexture();
    public static native int labelTexture(String text, int w, int h, int alignment, int color);
    public static native void joining(boolean busy);
    public static native boolean confirmCharacter();
    public static native void saveWarning();

    /** Create the canvas + WebGL context (idempotent). */
    public static native void createWindow(String title, int w, int h, boolean fullscreen);

    public static native void disposeWindow();

    public static native void setTitle(String title);

    /** Mark completed draws. Wait for the display only after releasing KWT's paint lock. */
    public static native void swapBuffers();
    public static native void waitFrame();

    /**
     * Pull input events into `buf` (6 ints per record, returns record count):
     *   [1, id, modifiers, keyCode, charCode, 0]  key  (401 pressed, 402 released, 400 typed)
     *   [2, id, modifiers, x, y, extra]           mouse (500..507; 505 wheel -> extra=rotation)
     *   [3, id, 0, 0, 0, 0]                       application (2102 activated, 2103 deactivated, 2104 resized)
     */
    public static native int pollEvents(int[] buf);

    public static native long getTimeMillis();

    public static native boolean hasFocus();

    public static native void setCursorVisible(boolean b);

    public static native void setMousePos(int x, int y);

    public static native void getMousePos(int[] out);

    public static native void requestFullscreen(boolean b);

    public static native void exit(int code);
}
