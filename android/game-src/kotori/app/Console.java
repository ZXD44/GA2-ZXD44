package kotori.app;

import java.io.File;
import java.util.ArrayList;

import kotori.gfx.GLGraphics;
import kotori.gfx.PixelFormat;
import kotori.kwt.dnd.DropTargetEvent;
import kotori.kwt.event.ApplicationEvent;
import kotori.kwt.event.Event;
import kotori.kwt.event.InputMethodEvent;
import kotori.kwt.event.KeyEvent;
import kotori.kwt.event.MouseEvent;

public abstract class Console {
    private static Console console = null;
    public static final int WINDOWMODE_GAME = 0;
    public static final int WINDOWMODE_TOOL = 1;
    public static final int WINDOWMODE_LAUNCHER = 2;
    private final ArrayList<Event> ebuf = new ArrayList<>();

    public static Console getConsole() {
        return console;
    }

    public static void setConsole(Console c) {
        console = c;
    }

    protected static void setConsoleIfNull(Console c) {
        if (console == null) console = c;
    }

    public static boolean isMac() {
        String os = System.getProperty("os.name");
        return os != null && os.startsWith("Mac");
    }

    public abstract DisplayMode[] getDisplayModeList();

    public abstract boolean isDisplayAvailable(DisplayMode var1);

    public abstract void createWindow(String var1, int var2, int var3, int var4);

    public abstract void createFullWindow();

    public abstract void createDisplay(DisplayMode var1);

    public abstract void disposeDisplay();

    public boolean applyWindowMode(int mode, String title, int w, int h) {
        return false;
    }

    public void applyBorderless(int w, int h) {
    }

    public abstract DisplayMode getDisplayMode();

    public abstract void getScreenSize(int[] var1);

    public void createWindow(String title, int w, int h, boolean resize) {
        this.createWindow(title, w, h, resize ? 1 : 0);
    }

    public abstract int getWindowHandle();

    public abstract void update();

    public synchronized Event peekEvent() {
        return this.ebuf.isEmpty() ? null : this.ebuf.remove(0);
    }

    protected synchronized void postEvent(Event e) {
        this.ebuf.add(e);
    }

    public abstract void yield();

    public abstract void enableDrop(boolean var1);

    public void minimize(boolean b) {
    }

    public abstract void enableScreenSaver(boolean var1);

    public abstract int getPlatformID();

    public abstract File getCommonDirectory();

    public abstract int getCommandModifier();

    public abstract int getDnDAction(int var1);

    public abstract Object command(int var1, Object var2);

    public abstract boolean isForeProcess();

    public abstract void getMousePos(int[] var1);

    public abstract void setMousePos(int var1, int var2);

    public abstract int getModifiers();

    public abstract boolean isKeyPressed(int var1);

    public abstract void setCursorVisible(boolean var1);

    public abstract void disableEvents(int[] var1);

    public abstract long getTimeMillis();

    public abstract void enableInputMethods(boolean var1);

    public abstract void setInputMethodPassiveMode(boolean var1);

    public abstract boolean setInputMethodActiveMode();

    public abstract void setCandidateLocation(int var1, int var2);

    public abstract void showWebBanner(int var1, String var2, int var3, int var4, int var5, int var6);

    public abstract void hideWebBanners();

    public GLGraphics getGLGraphics() {
        return null;
    }

    public abstract PixelFormat[] getPixelFormatList();

    public abstract void createGraphics(PixelFormat var1);

    public abstract void disposeGraphics();

    public abstract PixelFormat getCurrentPixelFormat();

    public abstract void swapBuffers();

    public abstract boolean makeCurrent();

    public abstract void free();

    public PixelFormat getBestPixelFormat() {
        DisplayMode d = this.getDisplayMode();
        PixelFormat pf = null;
        PixelFormat[] list = this.getPixelFormatList();
        int score = 0;
        for (int l = 0; l < list.length; ++l) {
            PixelFormat _p = list[l];
            int _sc = 0;
            if (_p.getDepthBits() > 0) {
                _sc = 100;
                if (_p.getPixelBits() == d.colordepth) {
                    _sc += 40;
                }
                if (_p.getStencilBits() > 0) {
                    _sc += 20;
                }
                if (_p.getAlphaBits() > 0) {
                    _sc -= 30;
                }
            }
            if (_sc <= score) continue;
            score = _sc;
            pf = _p;
        }
        return pf;
    }

    public abstract AudioManager getAudioManager();

    public abstract void scanControllers();

    public abstract int getNumControllers();

    public abstract Controller getController(int var1);

    public static final KeyEvent createKeyEvent(int id, int mod, int keycode, char keychar) {
        return new KeyEvent(id, mod, keycode, keychar);
    }

    public static final MouseEvent createMouseEvent(int id, int mod, int x, int y, int cc, boolean pop, int w) {
        return new MouseEvent(id, mod, x, y, cc, pop, w);
    }

    public static final ApplicationEvent createApplicationEvent(int id) {
        return new ApplicationEvent(id);
    }

    public static final DisplayMode createDisplayMode(int w, int h, int b, int r) {
        return new DisplayMode(w, h, b, r);
    }

    public static final PixelFormat createPixelFormat(long i, int p, int r, int g, int b, int a, int d, int s) {
        return new PixelFormat(i, p, r, g, b, a, d, s);
    }

    static final Controller createController(String id, long ref) {
        return new Controller(id, ref);
    }

    static final InputMethodEvent createInputMethodEvent(int id, String t, int[] h, int commited, int caret) {
        return new InputMethodEvent(id, t, h, commited, caret);
    }

    static final DropTargetEvent createDropTargetEvent(int id, int aid, int x, int y, Object o) {
        return new DropTargetEvent(id, aid, x, y, o);
    }

    static {
        console = new AndroidConsole();
    }
}
