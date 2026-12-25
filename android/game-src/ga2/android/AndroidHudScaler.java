package ga2.android;

import android.util.Log;
import ga2.client.GetAmped2;
import java.util.HashSet;
import java.util.WeakHashMap;
import kotori.kwt.Component;
import kotori.kwt.Container;
import kotori.kwt.KWTManager;
import kotori.kwt.Place;

/**
 * Scales authentic 2008 GetFlix2 KWT HUD bars and centered dialogs for mobile screens.
 * Uses Component.p.sx/sy/x/y so KWTManager.getInvGlobalMatrix() keeps touch hit-testing exact.
 */
public final class AndroidHudScaler {
    private static final String TAG = "AndroidHudScaler";
    private static final float SCREEN_W = 1280f;
    private static final float SCREEN_H = 720f;
    private static final float PAD = 12f;

    private static final float MAX_DIALOG_SCALE = 1.24f;
    private static final float TOP_BTN_SCALE = 1.28f;
    private static final float TOP_MAIL_SCALE = 1.30f;
    private static final float BOTTOM_SCALE = 1.22f;

    private static final class Saved {
        final float origX, origY, origSx, origSy;
        float appX, appY, appSx, appSy;
        boolean applied;

        Saved(Place p) {
            this.origX = p.x;
            this.origY = p.y;
            this.origSx = p.sx;
            this.origSy = p.sy;
            this.appX = p.x;
            this.appY = p.y;
            this.appSx = p.sx;
            this.appSy = p.sy;
            this.applied = false;
        }
    }

    private static final WeakHashMap<Component, Saved> savedMap = new WeakHashMap<>();
    private static final HashSet<String> logged = new HashSet<>();

    private AndroidHudScaler() {}

    public static void apply(GetAmped2 ga2) {
        if (ga2 == null) return;
        KWTManager kwt = ga2.getKWTManager();
        if (kwt == null) return;
        Container root = kwt.getRootContainer();
        if (root == null) return;

        boolean changed = false;
        try {
            changed |= walk(root, 0);
            if (kwt.frontofdialog instanceof Container) {
                changed |= handleContainer((Container) kwt.frontofdialog, 0);
            }
        } catch (Throwable t) {
            logOnce("err:" + t.getClass().getSimpleName(), "scale error: " + t.getMessage());
        }
        if (changed) {
            kwt.repaint();
        }
    }

    private static boolean walk(Container parent, int depth) {
        if (depth > 4 || !parent.isVisible()) return false;
        boolean changed = false;
        int n = parent.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = parent.componentAt(i);
            if (c instanceof Container && c.isVisible()) {
                changed |= handleContainer((Container) c, depth + 1);
            }
        }
        return changed;
    }

    private static boolean handleContainer(Container c, int depth) {
        if (c == null || !c.isVisible() || depth > 5) return false;
        String cls = c.getClass().getName();
        String simple = c.getClass().getSimpleName();
        String name = getName(c);
        float w = c.bnd.w;
        float h = c.bnd.h;

        // TopPanel (top orange/info bar + bottom chatbar)
        if ("ga2.client.ui.TopPanel".equals(cls) || "TopPanel".equals(simple)) {
            return scaleTopPanel(c);
        }

        // StagePanel toolbar & exit buttons (MyRoom, Market, Lounge, Street Fight, Tournament, HQ)
        if ("menu".equals(name) && h > 16f && h < 120f && w > 80f && w < 900f) {
            Saved s = getSaved(c);
            if (s.origY < 100f) {
                return applyAnchored(c, s, TOP_BTN_SCALE, TOP_BTN_SCALE, SCREEN_W * 0.5f, 0f, false, "stage:menu");
            }
        }
        if ("exit".equals(name) && h > 16f && h < 120f && w > 16f && w < 200f) {
            Saved s = getSaved(c);
            // Only scale when actually anchored near the right edge (ignore TitleScene's p=(0,0) wrapper)
            if (s.origX > 800f && s.origY < 100f) {
                return applyAnchored(c, s, TOP_BTN_SCALE, TOP_BTN_SCALE, SCREEN_W, 0f, false, "stage:exit");
            }
        }

        // Centered dialogs / popups / destination board
        boolean isDialog =
                cls.equals("ga2.laf.amped2.AmpedDialog")
                || cls.equals("ga2.laf.amped2.AmpedPopupWindow")
                || cls.equals("ga2.client.ui.DestinationBoard")
                || "destboard".equals(name)
                || simple.contains("Dialog")
                || simple.contains("Popup");
        if (isDialog && w >= 200f && w <= 1020f && h >= 120f && h <= 580f) {
            return scaleCentered(c, simple + ":" + name);
        }

        // Recurse through full-screen / stage / title wrappers
        if (w >= 900f && h >= 500f) {
            return walk(c, depth);
        }

        // Also recurse into StagePanel-like containers if they hold toppanel/menu/exit/destboard
        if (simple.endsWith("StagePanel") || simple.equals("StagePanel")) {
            return walk(c, depth);
        }

        return false;
    }

    private static boolean scaleTopPanel(Container top) {
        boolean changed = false;
        int n = top.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component child = top.componentAt(i);
            if (!(child instanceof Container) || !child.isVisible()) continue;
            String name = getName(child);
            Container bar = (Container) child;
            if ("topmenu".equals(name)) {
                changed |= scaleTopMenu(bar);
            } else if ("chatboard".equals(name)) {
                changed |= scaleChatBoard(bar);
            }
        }
        return changed;
    }

    private static boolean scaleTopMenu(Container topmenu) {
        boolean changed = false;
        int n = topmenu.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = topmenu.componentAt(i);
            if (c == null || !c.isVisible()) continue;
            String name = getName(c);
            if ("mailmenu".equals(name)) {
                Saved s = getSaved(c);
                changed |= applyAnchored(c, s, TOP_MAIL_SCALE, TOP_MAIL_SCALE, s.origX, 0f, false, "topmenu/mailmenu");
            }
        }
        return changed;
    }

    private static boolean scaleChatBoard(Container chatboard) {
        boolean changed = false;
        float anchorY = chatboard.bnd.h > 0f ? chatboard.bnd.h : 245f;
        int n = chatboard.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = chatboard.componentAt(i);
            if (c == null || !c.isVisible()) continue;
            String name = getName(c);
            Saved s = getSaved(c);
            if ("chattarget".equals(name)) {
                // Anchor at left edge of chattarget so it grows rightward without clipping left
                changed |= applyAnchored(c, s, BOTTOM_SCALE, BOTTOM_SCALE, s.origX, anchorY, false, "chat/chattarget");
            } else if ("chatinput".equals(name)) {
                // Keep horizontal width 1.0x (520px at x=209..729) so it never overlaps Area or Sit!
                changed |= applyAnchored(c, s, 1.0f, BOTTOM_SCALE, s.origX, anchorY, false, "chat/chatinput");
            } else if ("sit".equals(name) || "emotion".equals(name) || "chatlog".equals(name)) {
                // Anchor right-side controls at right edge (1280) and bottom edge
                changed |= applyAnchored(c, s, BOTTOM_SCALE, BOTTOM_SCALE, SCREEN_W, anchorY, false, "chat/" + name);
            }
        }
        return changed;
    }

    private static boolean applyAnchored(
            Component c, Saved s, float fx, float fy, float anchorX, float anchorY, boolean clampBottom, String tag) {
        if (!canReapply(c.p, s)) return false;
        float nsx = s.origSx * fx;
        float nsy = s.origSy * fy;
        float nx = anchorX + (s.origX - anchorX) * fx;
        float ny = anchorY + (s.origY - anchorY) * fy;

        float left = nx + c.bnd.x * nsx;
        float right = left + c.bnd.w * nsx;
        if (left < 0f) nx -= left;
        if (right > SCREEN_W) nx -= (right - SCREEN_W);
        if (anchorY == 0f && ny + c.bnd.y * nsy < 0f) {
            ny -= (ny + c.bnd.y * nsy);
        }
        if (clampBottom && ny + (c.bnd.y + c.bnd.h) * nsy > SCREEN_H) {
            ny -= (ny + (c.bnd.y + c.bnd.h) * nsy - SCREEN_H);
        }

        boolean did = commit(c, s, nx, ny, nsx, nsy);
        if (did) {
            logOnce("applied:" + tag,
                    "scaled " + tag + " f=(" + fx + "," + fy + ") p=(" + s.origX + "," + s.origY + ")->(" + nx + "," + ny + "," + nsx + "," + nsy + ")");
        }
        return did;
    }

    private static boolean scaleCentered(Component c, String tag) {
        float w = c.bnd.w;
        float h = c.bnd.h;
        if (w <= 1f || h <= 1f) return false;
        Saved s = getSaved(c);
        if (!canReapply(c.p, s)) return false;

        float curW = w * s.origSx;
        float curH = h * s.origSy;
        float factor = Math.min(MAX_DIALOG_SCALE, Math.min((SCREEN_W - PAD * 2f) / curW, (SCREEN_H - PAD * 2f) / curH));
        if (factor <= 1.03f) return false;

        float nsx = s.origSx * factor;
        float nsy = s.origSy * factor;
        float origCx = s.origX + (c.bnd.x + w * 0.5f) * s.origSx;
        float origCy = s.origY + (c.bnd.y + h * 0.5f) * s.origSy;
        float nx = origCx - (c.bnd.x + w * 0.5f) * nsx;
        float ny = origCy - (c.bnd.y + h * 0.5f) * nsy;

        float left = nx + c.bnd.x * nsx;
        float top = ny + c.bnd.y * nsy;
        float right = left + w * nsx;
        float bottom = top + h * nsy;
        if (left < PAD) nx += (PAD - left);
        if (right > SCREEN_W - PAD) nx -= (right - (SCREEN_W - PAD));
        if (top < PAD) ny += (PAD - top);
        if (bottom > SCREEN_H - PAD) ny -= (bottom - (SCREEN_H - PAD));

        boolean did = commit(c, s, nx, ny, nsx, nsy);
        if (did) {
            logOnce("applied:" + tag,
                    "scaled centered " + tag + " f=" + factor + " to (" + nx + "," + ny + "," + nsx + ")");
        }
        return did;
    }

    private static Saved getSaved(Component c) {
        Saved s = savedMap.get(c);
        if (s == null) {
            s = new Saved(c.p);
            savedMap.put(c, s);
        }
        return s;
    }

    private static boolean canReapply(Place p, Saved s) {
        if (!s.applied) return true;
        boolean atApp = approx(p.x, s.appX) && approx(p.y, s.appY)
                && approx(p.sx, s.appSx) && approx(p.sy, s.appSy);
        boolean atOrig = approx(p.x, s.origX) && approx(p.y, s.origY)
                && approx(p.sx, s.origSx) && approx(p.sy, s.origSy);
        if (atApp) return false;
        if (!atOrig) {
            s.appX = p.x;
            s.appY = p.y;
            s.appSx = p.sx;
            s.appSy = p.sy;
            return false;
        }
        return true;
    }

    private static boolean commit(Component c, Saved s, float nx, float ny, float nsx, float nsy) {
        s.appX = nx;
        s.appY = ny;
        s.appSx = nsx;
        s.appSy = nsy;
        s.applied = true;
        if (approx(c.p.x, nx) && approx(c.p.y, ny) && approx(c.p.sx, nsx) && approx(c.p.sy, nsy)) {
            return false;
        }
        c.p.x = nx;
        c.p.y = ny;
        c.p.sx = nsx;
        c.p.sy = nsy;
        c.updateMatrix();
        c.repaint();
        return true;
    }

    private static boolean approx(float a, float b) {
        return Math.abs(a - b) <= 0.01f;
    }

    private static String getName(Component c) {
        try {
            Container.Entry e = c.getEntry();
            if (e != null && e.getName() != null) return e.getName();
        } catch (Throwable ignored) {}
        return "";
    }

    private static void logOnce(String key, String msg) {
        if (logged.add(key)) {
            Log.i(TAG, msg);
        }
    }
}
