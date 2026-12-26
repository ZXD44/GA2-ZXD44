package kotori.app;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.os.Build;
import android.util.Log;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.io.File;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import kotori.gfx.GLAndroid;
import kotori.gfx.GLFunction;
import kotori.gfx.GLGraphics;
import kotori.gfx.PixelFormat;
import kotori.kwt.event.ApplicationEvent;
import kotori.kwt.event.KeyEvent;

/** Native Android Console driving EGL14 (GLES 3.0) directly on GetFlix2's game thread. */
public class AndroidConsole extends Console implements SurfaceHolder.Callback {
    private static final String TAG = "AndroidConsole";
    private static final int EGL_OPENGL_ES3_BIT_KHR = 0x0040;
    private static final long FRAME_NS = 16_666_666L;

    private final GLGraphics glGraphics = new GLGraphics() {};
    private final Object surfaceLock = new Object();
    private volatile Surface surface;
    private volatile int surfaceW = 1280;
    private volatile int surfaceH = 720;
    private volatile boolean surfaceRecreated;

    private int gameW = 1280;
    private int gameH = 720;
    private DisplayMode dispmode = new DisplayMode(1280, 720, 32, 60);
    private PixelFormat[] pflist = new PixelFormat[]{new PixelFormat(1L, 32, 8, 8, 8, 8, 24, 8)};
    private PixelFormat currentpf;

    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLConfig eglConfig;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;

    private Runnable onShowKeyboard;
    private Runnable onHideKeyboard;
    private AudioManager audio;
    private Controller[] ctrls = new Controller[0];

    private final ArrayDeque<int[]> mouseQueue = new ArrayDeque<>();
    private final Set<Integer> hwKeys = ConcurrentHashMap.newKeySet();
    private final HashMap<Integer, Integer> vKeyCounts = new HashMap<>();
    private volatile int mouseX;
    private volatile int mouseY;
    private volatile int modifiers;
    private int downX;
    private int downY;
    private volatile boolean keyboardRequested;
    private volatile boolean pendingClearFocus;
    private volatile int pendingBlurChatTicks;
    private long fpsWindowNs;
    private int fpsFrames;
    private long profSwapNs, lastFrameNs, maxFrameNs;

    public void attachSurfaceView(SurfaceView sv, Runnable showKb, Runnable hideKb) {
        this.onShowKeyboard = showKb;
        this.onHideKeyboard = hideKb;
        SurfaceHolder holder = sv.getHolder();
        holder.addCallback(this);
        synchronized (surfaceLock) {
            Surface cur = holder.getSurface();
            if (cur != null && cur.isValid()) {
                this.surface = cur;
                if (sv.getWidth() > 0 && sv.getHeight() > 0) {
                    this.surfaceW = sv.getWidth();
                    this.surfaceH = sv.getHeight();
                }
            }
            surfaceLock.notifyAll();
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        synchronized (surfaceLock) {
            this.surface = holder.getSurface();
            this.surfaceRecreated = true;
            surfaceLock.notifyAll();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        synchronized (surfaceLock) {
            this.surface = holder.getSurface();
            this.surfaceW = Math.max(1, width);
            this.surfaceH = Math.max(1, height);
            this.surfaceRecreated = true;
            surfaceLock.notifyAll();
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        synchronized (surfaceLock) {
            this.surface = null;
            this.surfaceRecreated = true;
            surfaceLock.notifyAll();
        }
    }

    private void awaitValidSurface() {
        synchronized (surfaceLock) {
            while (surface == null || !surface.isValid()) {
                try {
                    surfaceLock.wait(200L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    @Override
    public DisplayMode[] getDisplayModeList() {
        return new DisplayMode[]{
            new DisplayMode(800, 600, 32, 60),
            new DisplayMode(1024, 768, 32, 60),
            new DisplayMode(1280, 720, 32, 60)
        };
    }

    @Override
    public boolean isDisplayAvailable(DisplayMode d) {
        return true;
    }

    @Override
    public void createWindow(String title, int w, int h, int winmode) {
        this.gameW = Math.max(1, w);
        this.gameH = Math.max(1, h);
        this.dispmode = new DisplayMode(this.gameW, this.gameH, 32, 60);
        this.pflist = new PixelFormat[]{new PixelFormat(1L, 32, 8, 8, 8, 8, 24, 8)};
        postEvent(new ApplicationEvent(ApplicationEvent.RESIZED));
        postEvent(new ApplicationEvent(ApplicationEvent.ACTIVATED));
    }

    @Override
    public void createFullWindow() {
        createWindow("GETAMPED 2", 1280, 720, 0);
    }

    @Override
    public void createDisplay(DisplayMode d) {
        createWindow("GETAMPED 2", d.width, d.height, 0);
    }

    @Override
    public boolean applyWindowMode(int mode, String title, int w, int h) {
        createWindow(title, w, h, mode);
        return eglContext != EGL14.EGL_NO_CONTEXT && eglDisplay != EGL14.EGL_NO_DISPLAY;
    }

    @Override
    public void disposeDisplay() {
        disposeGraphics();
    }

    @Override
    public DisplayMode getDisplayMode() {
        return dispmode;
    }

    @Override
    public void getScreenSize(int[] s) {
        s[0] = gameW;
        s[1] = gameH;
    }

    @Override
    public int getWindowHandle() {
        return 0;
    }

    @Override
    public void update() {
        if (pendingClearFocus) {
            pendingClearFocus = false;
            pendingBlurChatTicks = 0;
            clearTextInputFocus(false);
        } else if (pendingBlurChatTicks > 0 && --pendingBlurChatTicks == 0) {
            clearTextInputFocus(true);
        }
        int[] ev;
        synchronized (mouseQueue) {
            ev = mouseQueue.pollFirst();
        }
        if (ev != null) {
            mouseX = ev[0];
            mouseY = ev[1];
            modifiers = (modifiers & ~64) | (ev[2] != 0 ? 64 : 0);
            if (ev[3] == 2) {
                int dx = ev[0] - downX;
                int dy = ev[1] - downY;
                boolean isTap = (dx * dx + dy * dy) <= (24 * 24);
                boolean hitText = isTap && isTextInputAt(ev[0], ev[1]);
                if (hitText) {
                    pendingBlurChatTicks = 0;
                    keyboardRequested = true;
                    if (onShowKeyboard != null) onShowKeyboard.run();
                } else {
                    // Blur any active TextInput (even if IME was already hidden) so caret stops blinking
                    clearTextInputFocus(false);
                    if (keyboardRequested) {
                        keyboardRequested = false;
                        if (onHideKeyboard != null) onHideKeyboard.run();
                    }
                }
            }
        }
    }

    private void clearTextInputFocus(boolean chatOnly) {
        try {
            ga2.client.GetAmped2 app = ga2.client.GetAmped2.getAmped2();
            if (app == null) return;
            kotori.kwt.KWTManager kwt = app.getKWTManager();
            if (kwt == null) return;
            kotori.kwt.Component focused = kwt.getFocusedComponent();
            if (!(focused instanceof kotori.kwt.TextInput)) return;
            if (chatOnly) {
                kotori.kwt.Container.Entry e = focused.getEntry();
                if (e == null || !"chatinput".equals(e.getName())) return;
            }
            kotori.kwt.Container root = kwt.getRootContainer();
            if (!kwt.isFrontEnabled() && root != null) {
                root.requestFocus();
            } else if (kwt.frontofdialog instanceof kotori.kwt.Container) {
                ((kotori.kwt.Container) kwt.frontofdialog).requestFocus();
            }
            if (keyboardRequested) {
                keyboardRequested = false;
                if (onHideKeyboard != null) onHideKeyboard.run();
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isTextInputAt(int gx, int gy) {
        try {
            ga2.client.GetAmped2 app = ga2.client.GetAmped2.getAmped2();
            if (app == null) return false;
            kotori.kwt.KWTManager kwt = app.getKWTManager();
            if (kwt == null) return false;
            kotori.kwt.Component hit = kwt.pickComponent(gx, gy);
            return hit instanceof kotori.kwt.TextInput;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void notifyKeyboardHidden() {
        keyboardRequested = false;
    }

    public void onTouch(MotionEvent e) {
        int vx = GLAndroid.viewX;
        int vy = GLAndroid.viewY;
        int vw = GLAndroid.viewW;
        int vh = GLAndroid.viewH;
        int sw = Math.max(1, surfaceW);
        int sh = Math.max(1, surfaceH);
        if (vw <= 0 || vh <= 0) {
            vx = 0; vy = 0; vw = sw; vh = sh;
        }
        // Android MotionEvent Y is top-down; OpenGL viewport Y is bottom-up.
        float topY = sh - (vy + vh);
        int gx = Math.round((e.getX() - vx) * gameW / (float) vw);
        int gy = Math.round((e.getY() - topY) * gameH / (float) vh);
        gx = Math.max(0, Math.min(gameW - 1, gx));
        gy = Math.max(0, Math.min(gameH - 1, gy));

        int action = e.getActionMasked();
        synchronized (mouseQueue) {
            if (action == MotionEvent.ACTION_DOWN) {
                downX = gx;
                downY = gy;
                mouseQueue.addLast(new int[]{gx, gy, 1, 0});
            } else if (action == MotionEvent.ACTION_MOVE) {
                // Coalesce consecutive ACTION_MOVE events to prevent input lag at 120-240Hz touch sampling
                int[] tail = mouseQueue.peekLast();
                if (tail != null && tail.length >= 4 && tail[3] == 1) {
                    tail[0] = gx;
                    tail[1] = gy;
                } else {
                    mouseQueue.addLast(new int[]{gx, gy, 1, 1});
                }
            } else if (action == MotionEvent.ACTION_UP) {
                mouseQueue.addLast(new int[]{gx, gy, 0, 2});
            } else if (action == MotionEvent.ACTION_CANCEL) {
                mouseQueue.addLast(new int[]{gx, gy, 0, 3});
            }
        }
    }

    public void injectKey(int vkCode, char ch, boolean down) {
        if (down) {
            if (vkCode != 0) hwKeys.add(vkCode);
            postEvent(new KeyEvent(401, modifiers, vkCode, ch));
            if (ch != 0) postEvent(new KeyEvent(400, modifiers, vkCode, ch));
        } else {
            if (vkCode != 0) hwKeys.remove(vkCode);
            postEvent(new KeyEvent(402, modifiers, vkCode, ch));
            // Wait a few ticks so KWT delivers Enter to chatinput before clearing its focus
            if (vkCode == 10) pendingBlurChatTicks = 10;
        }
    }

    public void setVirtualKey(int vkCode, boolean down) {
        if (vkCode == 0) return;
        if (down) pendingClearFocus = true;
        boolean emit = false;
        synchronized (vKeyCounts) {
            int cur = vKeyCounts.getOrDefault(vkCode, 0);
            if (down) {
                vKeyCounts.put(vkCode, cur + 1);
                emit = (cur == 0);
            } else if (cur <= 1) {
                if (cur > 0) {
                    vKeyCounts.remove(vkCode);
                    emit = true;
                }
            } else {
                vKeyCounts.put(vkCode, cur - 1);
            }
        }
        if (emit && !hwKeys.contains(vkCode)) {
            postEvent(new KeyEvent(down ? 401 : 402, modifiers, vkCode, (char) 0));
        }
    }

    public void clearVirtualKeys() {
        int[] toRelease;
        synchronized (vKeyCounts) {
            if (vKeyCounts.isEmpty()) return;
            toRelease = new int[vKeyCounts.size()];
            int i = 0;
            for (Map.Entry<Integer, Integer> e : vKeyCounts.entrySet()) {
                toRelease[i++] = e.getKey();
            }
            vKeyCounts.clear();
        }
        for (int vk : toRelease) {
            if (!hwKeys.contains(vk)) {
                postEvent(new KeyEvent(402, modifiers, vk, (char) 0));
            }
        }
    }

    public void injectText(String text) {
        if (text == null || text.isEmpty()) return;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int vk = mapCharToVk(c);
            injectKey(vk, c, true);
            injectKey(vk, c, false);
        }
    }

    public static int mapCharToVk(char c) {
        if (c == '\n' || c == '\r') return 10;
        if (c == '\b') return 8;
        if (c == '\t') return 9;
        if (c >= 'a' && c <= 'z') return 'A' + (c - 'a');
        if (c >= 'A' && c <= 'Z') return c;
        if (c >= '0' && c <= '9') return c;
        return 0;
    }

    public static int mapAndroidKeyToVk(int androidCode) {
        if (androidCode >= android.view.KeyEvent.KEYCODE_A && androidCode <= android.view.KeyEvent.KEYCODE_Z) {
            return 'A' + (androidCode - android.view.KeyEvent.KEYCODE_A);
        }
        if (androidCode >= android.view.KeyEvent.KEYCODE_0 && androidCode <= android.view.KeyEvent.KEYCODE_9) {
            return '0' + (androidCode - android.view.KeyEvent.KEYCODE_0);
        }
        switch (androidCode) {
            case android.view.KeyEvent.KEYCODE_DEL: return 8;
            case android.view.KeyEvent.KEYCODE_TAB: return 9;
            case android.view.KeyEvent.KEYCODE_ENTER:
            case android.view.KeyEvent.KEYCODE_NUMPAD_ENTER: return 10;
            case android.view.KeyEvent.KEYCODE_SHIFT_LEFT:
            case android.view.KeyEvent.KEYCODE_SHIFT_RIGHT: return 16;
            case android.view.KeyEvent.KEYCODE_CTRL_LEFT:
            case android.view.KeyEvent.KEYCODE_CTRL_RIGHT: return 17;
            case android.view.KeyEvent.KEYCODE_ESCAPE: return 27;
            case android.view.KeyEvent.KEYCODE_SPACE: return 32;
            case android.view.KeyEvent.KEYCODE_DPAD_LEFT: return 37;
            case android.view.KeyEvent.KEYCODE_DPAD_UP: return 38;
            case android.view.KeyEvent.KEYCODE_DPAD_RIGHT: return 39;
            case android.view.KeyEvent.KEYCODE_DPAD_DOWN: return 40;
            case android.view.KeyEvent.KEYCODE_FORWARD_DEL: return 127;
            default: return 0;
        }
    }

    @Override
    public void yield() {
        // Hardware VSync via eglSwapInterval(1) + Surface.setFrameRate paces frames smoothly;
        // avoid coarse Thread.sleep() here which causes double-waits and 60->30 FPS drops.
        Thread.yield();
    }

    @Override
    public void enableDrop(boolean b) {}

    @Override
    public void enableScreenSaver(boolean b) {}

    @Override
    public int getPlatformID() {
        return 0;
    }

    @Override
    public File getCommonDirectory() {
        return null;
    }

    @Override
    public int getCommandModifier() {
        return 2;
    }

    @Override
    public int getDnDAction(int modif) {
        if (modif == 1) return 2;
        if (modif == 3) return 0x40000000;
        return 1;
    }

    @Override
    public Object command(int id, Object o) {
        return null;
    }

    @Override
    public boolean isForeProcess() {
        return true;
    }

    @Override
    public void getMousePos(int[] p) {
        p[0] = mouseX;
        p[1] = mouseY;
    }

    @Override
    public void setMousePos(int x, int y) {
        mouseX = x;
        mouseY = y;
    }

    @Override
    public int getModifiers() {
        return modifiers;
    }

    @Override
    public boolean isKeyPressed(int key) {
        if (hwKeys.contains(key)) return true;
        synchronized (vKeyCounts) {
            return vKeyCounts.getOrDefault(key, 0) > 0;
        }
    }

    @Override
    public void setCursorVisible(boolean b) {}

    @Override
    public void disableEvents(int[] id) {}

    @Override
    public long getTimeMillis() {
        return System.currentTimeMillis();
    }

    @Override
    public void enableInputMethods(boolean b) {
        // Ignore programmatic enableInputMethods(true) (e.g. TitleScene/chat auto-focus);
        // soft keyboard opens only when the user actually taps a KWT TextInput.
        if (!b && keyboardRequested) {
            keyboardRequested = false;
            if (onHideKeyboard != null) onHideKeyboard.run();
        }
    }

    @Override
    public void setInputMethodPassiveMode(boolean floating) {}

    @Override
    public boolean setInputMethodActiveMode() {
        return true;
    }

    @Override
    public void setCandidateLocation(int x, int y) {}

    @Override
    public void showWebBanner(int id, String url, int x, int y, int w, int h) {}

    @Override
    public void hideWebBanners() {}

    @Override
    public GLGraphics getGLGraphics() {
        return glGraphics;
    }

    @Override
    public PixelFormat[] getPixelFormatList() {
        return pflist;
    }

    @Override
    public void createGraphics(PixelFormat f) {
        this.currentpf = f;
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            initEgl();
            GLAndroid.initContext(gameW, gameH);
            if (!GLFunction.isInitialized()) GLFunction.init();
            postEvent(new ApplicationEvent(ApplicationEvent.RESIZED));
            postEvent(new ApplicationEvent(ApplicationEvent.ACTIVATED));
        } else {
            makeCurrent();
            GLAndroid.resize(gameW, gameH);
        }
    }

    private void initEgl() {
        awaitValidSurface();
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) throw new RuntimeException("eglGetDisplay failed");
        int[] vers = new int[2];
        if (!EGL14.eglInitialize(eglDisplay, vers, 0, vers, 1)) throw new RuntimeException("eglInitialize failed");

        int[][] candidates = {
            {
                EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 24, EGL14.EGL_STENCIL_SIZE, 8,
                EGL14.EGL_NONE
            },
            {
                EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            }
        };
        EGLConfig[] configs = new EGLConfig[1];
        int[] num = new int[1];
        for (int[] attrs : candidates) {
            if (EGL14.eglChooseConfig(eglDisplay, attrs, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                eglConfig = configs[0];
                break;
            }
        }
        if (eglConfig == null) throw new RuntimeException("No EGL ES3 config found");

        int[] ctxAttrs = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE};
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0);
        if (eglContext == EGL14.EGL_NO_CONTEXT) throw new RuntimeException("eglCreateContext failed: " + EGL14.eglGetError());

        recreateWindowSurface();
        Log.i(TAG, "EGL14 GLES3 initialized " + gameW + "x" + gameH + " surface=" + surfaceW + "x" + surfaceH);
    }

    private void recreateWindowSurface() {
        awaitValidSurface();
        if (eglSurface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            EGL14.eglDestroySurface(eglDisplay, eglSurface);
            eglSurface = EGL14.EGL_NO_SURFACE;
        }
        int[] surfAttrs = {EGL14.EGL_NONE};
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surface, surfAttrs, 0);
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            throw new RuntimeException("eglCreateWindowSurface failed: " + EGL14.eglGetError());
        }
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw new RuntimeException("eglMakeCurrent failed: " + EGL14.eglGetError());
        }
        EGL14.eglSwapInterval(eglDisplay, 1);
        if (Build.VERSION.SDK_INT >= 30 && surface != null && surface.isValid()) {
            try {
                surface.setFrameRate(60f, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE);
            } catch (Throwable t) {
                Log.w(TAG, "setFrameRate skipped: " + t.getMessage());
            }
        }
        surfaceRecreated = false;
    }

    @Override
    public void disposeGraphics() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface);
                eglSurface = EGL14.EGL_NO_SURFACE;
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext);
                eglContext = EGL14.EGL_NO_CONTEXT;
            }
            EGL14.eglTerminate(eglDisplay);
            eglDisplay = EGL14.EGL_NO_DISPLAY;
        }
        GLAndroid.resetContext();
    }

    @Override
    public PixelFormat getCurrentPixelFormat() {
        return currentpf;
    }

    @Override
    public void swapBuffers() {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE) return;
        ga2.client.ui.SkinPicker.dispatch();
        GLAndroid.present(surfaceW, surfaceH);
        long st0 = System.nanoTime();
        EGL14.eglSwapBuffers(eglDisplay, eglSurface);
        profSwapNs += (System.nanoTime() - st0);
        long now = System.nanoTime();
        if (lastFrameNs != 0) maxFrameNs = Math.max(maxFrameNs, now - lastFrameNs);
        lastFrameNs = now;
        if (fpsWindowNs == 0L) {
            fpsWindowNs = now;
            fpsFrames = 0;
        }
        fpsFrames++;
        long elapsed = now - fpsWindowNs;
        if (elapsed >= 2_000_000_000L) {
            float fps = (fpsFrames * 1_000_000_000f) / elapsed;
            float invF = 1f / (fpsFrames * 1_000_000f);
            Log.i(TAG, String.format("FPS=%.1f draws/f=%d draw=%.2fms pres=%.2fms swap=%.2fms maxFrame=%.1fms",
                    fps, GLAndroid.profDraws / fpsFrames,
                    GLAndroid.profDrawNs * invF, GLAndroid.profPresentNs * invF, profSwapNs * invF, maxFrameNs / 1e6));
            maxFrameNs = 0;
            GLAndroid.profDraws = 0;
            GLAndroid.profDrawNs = 0;
            GLAndroid.profPresentNs = 0;
            profSwapNs = 0;
            fpsWindowNs = now;
            fpsFrames = 0;
        }
    }

    @Override
    public boolean makeCurrent() {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT) return false;
        if (surfaceRecreated || eglSurface == EGL14.EGL_NO_SURFACE) {
            if (surface == null || !surface.isValid()) return false;
            try {
                recreateWindowSurface();
            } catch (RuntimeException e) {
                Log.w(TAG, "recreateWindowSurface skipped: " + e.getMessage());
                return false;
            }
        }
        if (EGL14.eglGetCurrentContext().equals(eglContext)) return true;
        return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext);
    }

    @Override
    public void free() {
        // Keep EGL context bound on the game thread to avoid per-frame bind/unbind overhead.
    }

    @Override
    public AudioManager getAudioManager() {
        if (audio == null) audio = AndroidAudioManager.obj;
        return audio;
    }

    @Override
    public void scanControllers() {
        ctrls = new Controller[0];
    }

    @Override
    public int getNumControllers() {
        return ctrls.length;
    }

    @Override
    public Controller getController(int l) {
        return null;
    }
}
