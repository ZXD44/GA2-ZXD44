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
 * Scales authentic 2008 GetFlix2 KWT bars and centered dialogs for mobile screens.
 * Scales bar containers and their buttons together so icons stay aligned inside their frames.
 * Uses Component.p.sx/sy/x/y so KWTManager.getInvGlobalMatrix() keeps touch hit-testing exact.
 */
public final class AndroidHudScaler {
    private static final String TAG = "AndroidHudScaler";
    private static final float SCREEN_W = 1280f;
    private static final float SCREEN_H = 720f;
    private static final float PAD = 12f;

    private static final float MAX_DIALOG_SCALE = 1.24f;
    private static final float TOP_BAR_SCALE = 1.26f;
    private static final float BOTTOM_BAR_SCALE = 1.25f;
    private static final float STAGE_MENU_CENTER_X = 592f;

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
        if (parent == null || depth > 4 || !parent.isVisible()) return false;
        boolean changed = false;
        int n = parent.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = safeChild(parent, i);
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

        // TopPanel (top brown bar + bottom silver chatbar)
        if ("ga2.client.ui.TopPanel".equals(cls) || "TopPanel".equals(simple)) {
            return scaleTopPanel(c);
        }

        // Full-width stage menu bar (MyRoom, Market, Lounge, Street Fight, Tournament, HQ)
        if ("menu".equals(name) && h > 16f && h < 120f) {
            if (w >= 900f) {
                return scaleStageMenuBar(c);
            }
            if (w > 80f) {
                Saved s = getSaved(c);
                if (s.origY < 100f) {
                    return applyAnchored(c, s, TOP_BAR_SCALE, TOP_BAR_SCALE, SCREEN_W * 0.5f, 0f, false, "stage:menu");
                }
            }
        }
        if ("exit".equals(name) && h > 16f && h < 120f && w > 16f && w < 200f) {
            Saved s = getSaved(c);
            // TitleScene animates this wrapper back to its original position after loading.
            if (approx(s.origX, 1040f) && approx(s.origY, 30f)) {
                return commitLogged(c, s, 24f, 24f, s.origSx, s.origSy, "title:exit");
            }
            // Other standalone exit buttons remain anchored near the right edge.
            if (s.origX > 800f && s.origY < 100f) {
                return applyAnchored(c, s, TOP_BAR_SCALE, TOP_BAR_SCALE, SCREEN_W, 0f, false, "stage:exit");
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
            Component child = safeChild(top, i);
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
        Saved barSaved = getSaved(topmenu);
        // Scale brown bar frame vertically so top controls stay centered inside the bar
        boolean changed = applyBar(topmenu, barSaved, 0f, 0f, 1.0f, TOP_BAR_SCALE, "topmenu:bar");
        int n = topmenu.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = safeChild(topmenu, i);
            if (c == null || !c.isVisible()) continue;
            String name = getName(c);
            Saved s = getSaved(c);
            if ("mailmenu".equals(name) || "helpmenu".equals(name)) {
                // Keep icon circular/square (parent sy=TOP_BAR_SCALE, child sx=TOP_BAR_SCALE, sy=1.0)
                float cx = s.origX + c.bnd.w * 0.5f;
                float nx = cx - c.bnd.w * 0.5f * TOP_BAR_SCALE;
                changed |= commitLogged(c, s, nx, s.origY, TOP_BAR_SCALE, 1.0f, "topmenu/" + name);
            } else if ("servertime".equals(name) || "playtime".equals(name) || "channel".equals(name) || "myinfo".equals(name)) {
                // Keep label text un-stretched below the taller brown bar
                float invY = 1.0f / TOP_BAR_SCALE;
                changed |= commitLogged(c, s, s.origX, s.origY, 1.0f, invY, "topmenu/" + name);
            }
        }
        return changed;
    }

    private static boolean scaleStageMenuBar(Container menu) {
        Saved barSaved = getSaved(menu);
        // Match TopPanel brown bar vertical scale so menu icons sit dead-center inside the same frame
        boolean changed = applyBar(menu, barSaved, 0f, 0f, 1.0f, TOP_BAR_SCALE, "stage:menuBar");
        int n = menu.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = safeChild(menu, i);
            if (c == null || !c.isVisible()) continue;
            String name = getName(c);
            Saved s = getSaved(c);
            if ("destboard_efx".equals(name)) continue;
            if ("destboard".equals(name)) {
                float w = c.bnd.w * TOP_BAR_SCALE;
                float nx = 1173f - w;
                changed |= commitLogged(c, s, nx, s.origY, TOP_BAR_SCALE, 1.0f, "menu/" + name);
            } else if ("exit".equals(name)) {
                float w = c.bnd.w * TOP_BAR_SCALE;
                float nx = 1274f - w;
                changed |= commitLogged(c, s, nx, s.origY, TOP_BAR_SCALE, 1.0f, "menu/" + name);
            } else if (name.endsWith("menu") || "calendar".equals(name)) {
                // Keep MyRoom buttons completely clear of the fixed yellow diagonal dividers (~631..651, ~860..880)
                float bw = c.bnd.w * TOP_BAR_SCALE;
                float gap = 6f;
                float nx;
                if ("commentsmenu".equals(name)) nx = 625f - 4f * bw - 3f * gap;
                else if ("skintryonmenu".equals(name)) nx = 625f - 3f * bw - 2f * gap;
                else if ("myroomsettingmenu".equals(name)) nx = 625f - 2f * bw - gap;
                else if ("layoutmenu".equals(name)) nx = 625f - bw;
                else if ("calendar".equals(name)) nx = 657f;
                else if ("playermenu".equals(name)) nx = 657f + bw + gap;
                else if ("settingmenu".equals(name)) nx = 885f;
                else nx = STAGE_MENU_CENTER_X + (s.origX - STAGE_MENU_CENTER_X) * TOP_BAR_SCALE;
                changed |= commitLogged(c, s, nx, s.origY, TOP_BAR_SCALE, 1.0f, "menu/" + name);
            }
        }
        return changed;
    }

    private static boolean scaleChatBoard(Container chatboard) {
        Saved barSaved = getSaved(chatboard);
        float h = chatboard.bnd.h > 0f ? chatboard.bnd.h : 245f;
        // Scale entire chatboard frame from the bottom edge so buttons never stick out above the silver bar
        float barY = SCREEN_H - h * BOTTOM_BAR_SCALE;
        boolean changed = applyBar(chatboard, barSaved, barSaved.origX, barY, 1.0f, BOTTOM_BAR_SCALE, "chatboard:bar");
        int n = chatboard.getComponentCount();
        for (int i = 0; i < n; i++) {
            Component c = safeChild(chatboard, i);
            if (c == null || !c.isVisible()) continue;
            String name = getName(c);
            Saved s = getSaved(c);
            if ("chattarget".equals(name)) {
                changed |= commitLogged(c, s, s.origX, s.origY, BOTTOM_BAR_SCALE, 1.0f, "chat/chattarget");
            } else if ("chatinput".equals(name)) {
                // Keep 1.0x width so the input field sits cleanly between Area and Sit
                changed |= commitLogged(c, s, s.origX, s.origY, 1.0f, 1.0f, "chat/chatinput");
            } else if ("sit".equals(name) || "emotion".equals(name) || "chatlog".equals(name)) {
                float nx = SCREEN_W + (s.origX - SCREEN_W) * BOTTOM_BAR_SCALE;
                changed |= commitLogged(c, s, nx, s.origY, BOTTOM_BAR_SCALE, 1.0f, "chat/" + name);
            }
        }
        return changed;
    }

    private static boolean applyBar(Container c, Saved s, float nx, float ny, float nsx, float nsy, String tag) {
        if (!canReapply(c.p, s)) return false;
        return commitLogged(c, s, nx, ny, nsx, nsy, tag);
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
        return commitLogged(c, s, nx, ny, nsx, nsy, tag);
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

        return commitLogged(c, s, nx, ny, nsx, nsy, "centered/" + tag);
    }

    private static boolean commitLogged(Component c, Saved s, float nx, float ny, float nsx, float nsy, String tag) {
        if (!canReapply(c.p, s)) return false;
        boolean did = commit(c, s, nx, ny, nsx, nsy);
        if (did) {
            logOnce("applied:" + tag,
                    "scaled " + tag + " p=(" + s.origX + "," + s.origY + ")->(" + nx + "," + ny + "," + nsx + "," + nsy + ")");
        }
        return did;
    }

    private static Component safeChild(Container parent, int i) {
        try {
            return parent.componentAt(i);
        } catch (Throwable ignored) {
            return null;
        }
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
