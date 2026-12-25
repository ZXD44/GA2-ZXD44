package kotori.app;

import ga2web.WebRuntime;
import java.io.File;
import java.util.HashSet;
import kotori.app.AudioManager;
import kotori.app.Console;
import kotori.app.Controller;
import kotori.app.DisplayMode;
import kotori.app.WebAudioManager;
import kotori.gfx.GLFunction;
import kotori.gfx.GLGraphics;

import kotori.gfx.PixelFormat;
import kotori.kwt.event.ApplicationEvent;
import kotori.kwt.event.KeyEvent;
import kotori.kwt.event.MouseEvent;

public class WebConsole
extends Console {
    private final GLGraphics g = new GLGraphics() {};
    private DisplayMode dispmode;
    private PixelFormat[] pflist;
    private PixelFormat currentpf;
    private AudioManager audio;
    private Controller[] ctrls;
    private final int[] evbuf = new int[6 * 256];
    private final HashSet keys = new HashSet();
    private int modifiers;

    public DisplayMode[] getDisplayModeList() {
        return new DisplayMode[]{
            new DisplayMode(800, 600, 32, 60),
            new DisplayMode(1024, 768, 32, 60),
            new DisplayMode(1280, 720, 32, 60)
        };
    }

    public boolean isDisplayAvailable(DisplayMode d) {
        return true;
    }

    public void createWindow(String title, int w, int h, int winmode) {
        WebRuntime.createWindow(title, w, h, winmode == 2);
        this.pflist = new PixelFormat[]{new PixelFormat(1L, 32, 8, 8, 8, 8, 24, 8)};
        this.dispmode = new DisplayMode(w, h, 32, 60);
    }

    public void createFullWindow() {
        WebRuntime.createWindow("GETAMPED 2", 1024, 768, true);
        this.pflist = new PixelFormat[]{new PixelFormat(1L, 32, 8, 8, 8, 8, 24, 8)};
        this.dispmode = new DisplayMode(1024, 768, 32, 60);
    }

    public void createDisplay(DisplayMode d) {
        WebRuntime.createWindow("GETAMPED 2", d.width, d.height, true);
        this.pflist = new PixelFormat[]{new PixelFormat(1L, 32, 8, 8, 8, 8, 24, 8)};
        this.dispmode = new DisplayMode(d.width, d.height, 32, 60);
    }

    public void disposeDisplay() {
        WebRuntime.disposeWindow();
    }

    public DisplayMode getDisplayMode() {
        if (this.dispmode == null) this.dispmode = new DisplayMode(800, 600, 32, 60);
        return this.dispmode;
    }

    public void getScreenSize(int[] s) {
        DisplayMode d = this.getDisplayMode();
        s[0] = d.width;
        s[1] = d.height;
    }

    public int getWindowHandle() {
        return 0;
    }

    public void update() {
        int n = WebRuntime.pollEvents(this.evbuf);
        for (int i = 0; i < n; ++i) {
            int o = i * 6;
            int kind = this.evbuf[o];
            int id = this.evbuf[o + 1];
            if (kind == 1) {
                int m = this.evbuf[o + 2];
                int code = this.evbuf[o + 3];
                int ch = this.evbuf[o + 4];
                this.modifiers = (this.modifiers & ~63) | m;
                if (id == 401) this.keys.add(Integer.valueOf(code));
                else if (id == 402) this.keys.remove(Integer.valueOf(code));
                this.postEvent(new KeyEvent(id, m, code, (char) ch));
            } else if (kind == 2) {
                int m = this.evbuf[o + 2];
                int x = this.evbuf[o + 3];
                int y = this.evbuf[o + 4];
                int extra = this.evbuf[o + 5];
                // KWTManager.updateMouse synthesizes press/release and motion from the polled state.
                if (id >= 501 && id <= 504) {
                    this.modifiers = m;
                } else {
                    this.postEvent(new MouseEvent(id, m, x, y, id == 500 ? 1 : 0, false, extra));
                }
            } else if (kind == 3) {
                if (id == 2103) {
                    this.modifiers = 0;
                    this.keys.clear();
                }
                this.postEvent(new ApplicationEvent(id));
            }
        }
    }

    public void yield() {
        WebRuntime.waitFrame();
    }

    public void enableDrop(boolean b) {
    }

    public void minimize(boolean b) {
    }

    public int getPlatformID() {
        return 0;
    }

    public File getCommonDirectory() {
        return null;
    }

    public int getCommandModifier() {
        return 2;
    }

    public int getDnDAction(int modif) {
        switch (modif) {
            case 2: return 1;
            case 1: return 2;
            case 3: return 0x40000000;
        }
        return 1;
    }

    public Object command(int id, Object o) {
        return null;
    }

    public boolean isForeProcess() {
        return WebRuntime.hasFocus();
    }

    public void getMousePos(int[] p) {
        WebRuntime.getMousePos(p);
    }

    public void setMousePos(int x, int y) {
        WebRuntime.setMousePos(x, y);
    }

    public int getModifiers() {
        return this.modifiers;
    }

    public boolean isKeyPressed(int key) {
        return this.keys.contains(Integer.valueOf(key));
    }

    public void setCursorVisible(boolean b) {
        WebRuntime.setCursorVisible(b);
    }

    public void disableEvents(int[] id) {
    }

    public long getTimeMillis() {
        return System.currentTimeMillis();
    }

    public void enableScreenSaver(boolean b) {
    }

    public void enableInputMethods(boolean b) {
    }

    public void setInputMethodPassiveMode(boolean floating) {
    }

    public boolean setInputMethodActiveMode() {
        return true;
    }

    public void setCandidateLocation(int x, int y) {
    }

    public void showWebBanner(int id, String url, int x, int y, int w, int h) {}
    public void hideWebBanners() {}

    public GLGraphics getGLGraphics() {
        return this.g;
    }

    public PixelFormat[] getPixelFormatList() {
        return this.pflist;
    }

    public void createGraphics(PixelFormat f) {
        this.currentpf = f;
        if (!GLFunction.isInitialized()) {
            GLFunction.init();
        }
    }

    public void disposeGraphics() {
    }

    public PixelFormat getCurrentPixelFormat() {
        return this.currentpf;
    }

    public void swapBuffers() {
        WebRuntime.swapBuffers();
    }

    public boolean makeCurrent() {
        return true;
    }

    public void free() {
    }

    public AudioManager getAudioManager() {
        if (this.audio == null) this.audio = WebAudioManager.obj;
        return this.audio;
    }

    public void scanControllers() {
        this.ctrls = new Controller[0];
    }

    public int getNumControllers() {
        return this.ctrls == null ? 0 : this.ctrls.length;
    }

    public Controller getController(int l) {
        return null;
    }
}

