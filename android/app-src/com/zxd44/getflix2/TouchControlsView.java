package com.zxd44.getflix2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import ga2.client.AndroidClient;
import kotori.app.AndroidConsole;

/**
 * Multi-touch virtual joystick + GetFlix2 InitialKeyConfig buttons (V/C/X/Z/Space/F).
 * Rejects ACTION_DOWN outside controls so taps pass through to the 2008 KWT UI underneath.
 */
final class TouchControlsView extends View {
    private static final int VK_LEFT = 37;
    private static final int VK_UP = 38;
    private static final int VK_RIGHT = 39;
    private static final int VK_DOWN = 40;
    private static final float STICK_DEADZONE = 0.14f;
    private static final float DIR_THRESHOLD = 0.38f;

    private final class PadBtn {
        final Drawable icon;
        final String label;
        final int vk;
        final int accentRgb;
        float cx, cy, r;
        int pressedCount;

        PadBtn(int iconId, String label, int vk, int accentRgb) {
            this.icon = getContext().getDrawable(iconId);
            this.label = label;
            this.vk = vk;
            this.accentRgb = accentRgb;
        }

        boolean hit(float x, float y) {
            float dx = x - cx;
            float dy = y - cy;
            float hr = r * 1.04f;
            return dx * dx + dy * dy <= hr * hr;
        }
    }

    private final PadBtn[] buttons = new PadBtn[]{
        new PadBtn(R.drawable.ic_light, "C เบา", 'C', 0xFACC15),
        new PadBtn(R.drawable.ic_heavy, "X หนัก", 'X', 0xF87171),
        new PadBtn(R.drawable.ic_jump, "V โดด", 'V', 0x38BDF8),
        new PadBtn(R.drawable.ic_aim, "Z เล็ง", 'Z', 0x94A3B8),
        new PadBtn(R.drawable.ic_weapon, "อาวุธ", 32, 0x34D399),
        new PadBtn(R.drawable.ic_skill, "F พิเศษ", 'F', 0xC084FC),
    };

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float homeX, homeY;
    private float joyCx, joyCy, joyR, knobX, knobY;
    private int joyPointerId = -1;
    private boolean joyUp, joyDown, joyLeft, joyRight;
    private int[] ptrBtnIndex = new int[0];

    TouchControlsView(Context ctx) {
        super(ctx);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.6f));
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.DEFAULT_BOLD);
        labelPaint.setShadowLayer(dp(2f), 0f, dp(1f), 0xCC000000);
        subPaint.setColor(0xF5F8FAFC);
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTypeface(Typeface.DEFAULT_BOLD);
        subPaint.setShadowLayer(dp(1.5f), 0f, dp(1f), 0xCC000000);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        float u = Math.min(dp(48f), Math.min(w / 11f, h / 7.5f));
        float marginX = dp(22f);
        float marginBottom = Math.max(u * .55f, h * .11f);

        joyR = u * 1.42f;
        homeX = marginX + joyR;
        homeY = h - h * .18f - joyR;
        joyCx = knobX = homeX;
        joyCy = knobY = homeY;

        float x = w - marginX - u * .82f;
        float y = h - marginBottom - u * .82f;
        place(0, x, y, .82f*u);
        place(1, x - 1.65f*u, y - .12f*u, .68f*u);
        place(2, x, y - 1.65f*u, .64f*u);
        place(3, x - 1.48f*u, y - 1.58f*u, .61f*u);
        place(4, x - 3.04f*u, y, .55f*u);
        place(5, x - 2.91f*u, y - 1.48f*u, .59f*u);
    }

    private void place(int i, float cx, float cy, float r) {
        buttons[i].cx = cx;
        buttons[i].cy = cy;
        buttons[i].r = r;
        int size = Math.round(r * .54f);
        int centerY = Math.round(cy - .2f*r);
        buttons[i].icon.setBounds(Math.round(cx) - size, centerY - size,
                Math.round(cx) + size, centerY + size);
        assert buttons[i].hit(cx, cy) && cx - r > joyCx + joyR;
    }

    @Override
    protected void onDraw(Canvas c) {
        // Joystick outer ring + direction ticks + thumb knob
        fillPaint.setColor(0x550B0F17);
        c.drawCircle(joyCx, joyCy, joyR, fillPaint);
        strokePaint.setColor(joyPointerId != -1 ? 0xEEFACC15 : 0xAAF8FAFC);
        c.drawCircle(joyCx, joyCy, joyR, strokePaint);

        float tick = joyR * 0.72f;
        labelPaint.setTextSize(joyR * 0.14f);
        labelPaint.setColor(joyUp ? 0xFFFACC15 : 0xCCF8FAFC);
        c.drawText("▲", joyCx, joyCy - tick + labelPaint.getTextSize() * 0.35f, labelPaint);
        labelPaint.setColor(joyDown ? 0xFFFACC15 : 0xCCF8FAFC);
        c.drawText("▼", joyCx, joyCy + tick + labelPaint.getTextSize() * 0.35f, labelPaint);
        labelPaint.setColor(joyLeft ? 0xFFFACC15 : 0xCCF8FAFC);
        c.drawText("◀", joyCx - tick, joyCy + labelPaint.getTextSize() * 0.35f, labelPaint);
        labelPaint.setColor(joyRight ? 0xFFFACC15 : 0xCCF8FAFC);
        c.drawText("▶", joyCx + tick, joyCy + labelPaint.getTextSize() * 0.35f, labelPaint);

        float kr = joyR * 0.42f;
        fillPaint.setColor(joyPointerId != -1 ? 0xBBFACC15 : 0x88334155);
        c.drawCircle(knobX, knobY, kr, fillPaint);
        strokePaint.setColor(joyPointerId != -1 ? 0xFFFFFFFF : 0xCCF8FAFC);
        c.drawCircle(knobX, knobY, kr, strokePaint);

        // Action & skill buttons
        for (PadBtn b : buttons) {
            boolean down = b.pressedCount > 0;
            fillPaint.setColor(down ? 0xD0000000 | b.accentRgb : 0xC3121B30);
            c.drawCircle(b.cx, b.cy, b.r, fillPaint);
            strokePaint.setColor((down ? 0xFF000000 : 0xCC000000) | (down ? 0xFFFFFF : b.accentRgb));
            c.drawCircle(b.cx, b.cy, b.r, strokePaint);

            b.icon.draw(c);
            subPaint.setTextSize(b.r * .40f);
            c.drawText(b.label, b.cx, b.cy + b.r * .70f, subPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int pid = e.getPointerId(idx);
            float x = e.getX(idx), y = e.getY(idx);
            if (joyPointerId == -1 && x < getWidth() * .36f && y > getHeight() * .54f) {
                joyPointerId = pid;
                joyCx = x;
                joyCy = y;
                updateJoy(x, y);
            } else {
                int b = findButton(x, y);
                if (b < 0) return action != MotionEvent.ACTION_DOWN;
                assignPointerButton(pid, b);
            }
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            boolean dirty = false;
            int count = e.getPointerCount();
            for (int i = 0; i < count; i++) {
                int pid = e.getPointerId(i);
                float x = e.getX(i);
                float y = e.getY(i);
                if (pid == joyPointerId) {
                    updateJoy(x, y);
                    dirty = true;
                }
            }
            if (dirty) invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP) {
            int pid = e.getPointerId(idx);
            if (pid == joyPointerId) {
                resetJoy();
            } else {
                assignPointerButton(pid, -1);
            }
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            releaseAll();
            return true;
        }
        return true;
    }

    private int findButton(float x, float y) {
        for (int i = buttons.length - 1; i >= 0; i--) {
            if (buttons[i].hit(x, y)) return i;
        }
        return -1;
    }

    private void updateJoy(float x, float y) {
        float dx = x - joyCx;
        float dy = y - joyCy;
        float dist = (float) Math.hypot(dx, dy);
        float maxTravel = joyR * 0.62f;
        if (dist > maxTravel && dist > 0f) {
            knobX = joyCx + dx * (maxTravel / dist);
            knobY = joyCy + dy * (maxTravel / dist);
        } else {
            knobX = x;
            knobY = y;
        }
        boolean u = false, d = false, l = false, r = false;
        if (dist >= joyR * STICK_DEADZONE) {
            double ang = Math.atan2(dy, dx);
            double ca = Math.cos(ang);
            double sa = Math.sin(ang);
            if (ca > DIR_THRESHOLD) r = true;
            else if (ca < -DIR_THRESHOLD) l = true;
            if (sa > DIR_THRESHOLD) d = true;
            else if (sa < -DIR_THRESHOLD) u = true;
        }
        applyJoyDirs(u, d, l, r);
        invalidate();
    }

    private void resetJoy() {
        joyPointerId = -1;
        joyCx = knobX = homeX;
        joyCy = knobY = homeY;
        applyJoyDirs(false, false, false, false);
    }

    private void applyJoyDirs(boolean u, boolean d, boolean l, boolean r) {
        AndroidConsole cons = AndroidClient.getAndroidConsole();
        if (u != joyUp) {
            joyUp = u;
            if (cons != null) cons.setVirtualKey(VK_UP, u);
        }
        if (d != joyDown) {
            joyDown = d;
            if (cons != null) cons.setVirtualKey(VK_DOWN, d);
        }
        if (l != joyLeft) {
            joyLeft = l;
            if (cons != null) cons.setVirtualKey(VK_LEFT, l);
        }
        if (r != joyRight) {
            joyRight = r;
            if (cons != null) cons.setVirtualKey(VK_RIGHT, r);
        }
    }

    private int getPointerButton(int pid) {
        return pid >= 0 && pid < ptrBtnIndex.length ? ptrBtnIndex[pid] - 1 : -1;
    }

    private void assignPointerButton(int pid, int btnIdx) {
        if (pid < 0) return;
        if (pid >= ptrBtnIndex.length) {
            int[] next = new int[pid + 1];
            System.arraycopy(ptrBtnIndex, 0, next, 0, ptrBtnIndex.length);
            ptrBtnIndex = next;
        }
        int prev = ptrBtnIndex[pid] - 1;
        if (prev == btnIdx) return;
        AndroidConsole cons = AndroidClient.getAndroidConsole();
        if (prev >= 0) {
            buttons[prev].pressedCount = Math.max(0, buttons[prev].pressedCount - 1);
            if (buttons[prev].pressedCount == 0 && cons != null) {
                cons.setVirtualKey(buttons[prev].vk, false);
            }
        }
        ptrBtnIndex[pid] = btnIdx + 1;
        if (btnIdx >= 0) {
            buttons[btnIdx].pressedCount++;
            if (buttons[btnIdx].pressedCount == 1 && cons != null) {
                cons.setVirtualKey(buttons[btnIdx].vk, true);
            }
        }
    }

    void releaseAll() {
        joyPointerId = -1;
        joyCx = knobX = homeX;
        joyCy = knobY = homeY;
        joyUp = joyDown = joyLeft = joyRight = false;
        for (PadBtn b : buttons) b.pressedCount = 0;
        for (int i = 0; i < ptrBtnIndex.length; i++) ptrBtnIndex[i] = 0;
        AndroidConsole cons = AndroidClient.getAndroidConsole();
        if (cons != null) cons.clearVirtualKeys();
        invalidate();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
