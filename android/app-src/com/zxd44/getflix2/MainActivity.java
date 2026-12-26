package com.zxd44.getflix2;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import ga2.client.AndroidClient;
import ga2.compat.CompatBridge;
import kotori.app.AndroidConsole;

import java.io.File;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final String PREFS = "ga2_prefs";
    private static final String KEY_MODE = "net_mode";
    private static final String KEY_JOIN_IP = "join_ip";
    private static final String KEY_PAD_VISIBLE = "moba_visible";

    private R2AssetDownloader downloader;
    private TextView ipView;
    private TextView assetStatusView;
    private ProgressBar progressBar;
    private Button downloadBtn;
    private Button playBtn;
    private EditText joinIpInput;
    private RadioButton hostRb;
    private String primaryIp = "127.0.0.1";
    private volatile boolean downloading = false;
    private volatile boolean packsReady = false;
    private boolean gameRunning = false;
    private GameSurfaceView gameView;
    private TouchControlsView touchControls;
    private ImageButton padToggleBtn;
    private boolean padEnabled = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ga2.client.ui.SkinPicker.attach(this);
        if (savedInstanceState == null) ga2.client.ui.SkinPicker.view(getIntent());
        CompatBridge.setContext(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        downloader = new R2AssetDownloader(this);
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        int pad = dp(16);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        left.setPadding(pad, pad, pad, pad);
        scroll.addView(left, new FrameLayout.LayoutParams(
                Math.min(dp(420), getResources().getDisplayMetrics().widthPixels),
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        TextView title = new TextView(this);
        title.setText("GetFlix2");
        title.setTextColor(Color.parseColor("#FACC15"));
        title.setTextSize(32);
        title.setShadowLayer(dp(6), 0, dp(2), Color.BLACK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        TextView sub = new TextView(this);
        sub.setText("66334    /    LAN  +  TAILSCALE");
        sub.setTextColor(Color.parseColor("#E2E8F0"));
        sub.setTextSize(12);
        sub.setPadding(0, dp(2), 0, dp(12));
        left.addView(sub);

        // Tailscale / LAN IP card
        LinearLayout netCard = card();
        TailscaleNet.NetInfo netInfo = TailscaleNet.inspect();
        primaryIp = netInfo.primaryIp();

        LinearLayout ipRow = new LinearLayout(this);
        ipRow.setOrientation(LinearLayout.HORIZONTAL);
        ipRow.setGravity(Gravity.CENTER_VERTICAL);

        ipView = new TextView(this);
        String ipLabel = netInfo.tailscaleIp != null
                ? "Tailscale IP: " + netInfo.tailscaleIp
                : "LAN IP: " + primaryIp + " (ไม่พบ Tailscale)";
        ipView.setText(ipLabel);
        ipView.setTextColor(netInfo.tailscaleIp != null ? Color.parseColor("#4ADE80") : Color.parseColor("#E2E8F0"));
        ipView.setTextSize(13);
        ipView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        ipRow.addView(ipView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button copyBtn = smallButton("คัดลอก IP", "#1E293B", "#F8FAFC");
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("GA2 IP", primaryIp));
                Toast.makeText(this, "คัดลอกแล้ว " + primaryIp, Toast.LENGTH_SHORT).show();
            }
        });
        ipRow.addView(copyBtn);
        netCard.addView(ipRow);

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.HORIZONTAL);
        modeGroup.setPadding(0, dp(8), 0, dp(6));

        hostRb = new RadioButton(this);
        hostRb.setId(View.generateViewId());
        hostRb.setText("เปิดห้อง");
        hostRb.setTextColor(Color.WHITE);
        hostRb.setTextSize(12);

        RadioButton joinRb = new RadioButton(this);
        joinRb.setId(View.generateViewId());
        joinRb.setText("เข้าห้องเพื่อน");
        joinRb.setTextColor(Color.WHITE);
        joinRb.setTextSize(12);

        modeGroup.addView(hostRb);
        modeGroup.addView(joinRb);
        netCard.addView(modeGroup);

        joinIpInput = new EditText(this);
        joinIpInput.setHint("IP ของเพื่อนผ่าน Tailscale / LAN (เช่น 100.64.x.x)");
        joinIpInput.setHintTextColor(Color.parseColor("#64748B"));
        joinIpInput.setTextColor(Color.WHITE);
        joinIpInput.setTextSize(13);
        joinIpInput.setSingleLine(true);
        joinIpInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        joinIpInput.setBackgroundColor(Color.parseColor("#0F172A"));
        joinIpInput.setPadding(dp(8), dp(6), dp(8), dp(6));
        joinIpInput.setText(prefs.getString(KEY_JOIN_IP, ""));
        netCard.addView(joinIpInput);

        boolean isJoin = "join".equals(prefs.getString(KEY_MODE, "host"));
        modeGroup.check(isJoin ? joinRb.getId() : hostRb.getId());
        joinIpInput.setVisibility(isJoin ? View.VISIBLE : View.GONE);
        modeGroup.setOnCheckedChangeListener((g, id) -> {
            boolean j = (id == joinRb.getId());
            joinIpInput.setVisibility(j ? View.VISIBLE : View.GONE);
            prefs.edit().putString(KEY_MODE, j ? "join" : "host").apply();
        });
        left.addView(netCard);

        // R2 Asset Pack card
        LinearLayout assetCard = card();
        assetStatusView = new TextView(this);
        assetStatusView.setText("กำลังตรวจไฟล์เกม…");
        assetStatusView.setTextColor(Color.parseColor("#E2E8F0"));
        assetStatusView.setTextSize(12);
        assetCard.addView(assetStatusView);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(1000);
        progressBar.setPadding(0, dp(6), 0, dp(6));
        assetCard.addView(progressBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        downloadBtn = smallButton("โหลด / ตรวจไฟล์", "#334155", "#F8FAFC");
        downloadBtn.setOnClickListener(v -> onDownloadClicked());
        LinearLayout.LayoutParams dlParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        dlParams.rightMargin = dp(8);
        btnRow.addView(downloadBtn, dlParams);

        playBtn = smallButton("เริ่มเล่น", "#FACC15", "#0B0F17");
        playBtn.setTypeface(Typeface.DEFAULT_BOLD);
        playBtn.setTextSize(14);
        playBtn.setEnabled(false);
        playBtn.setOnClickListener(v -> launchGame());
        btnRow.addView(playBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        assetCard.addView(btnRow);
        left.addView(assetCard);

        FrameLayout home = new FrameLayout(this);
        android.widget.ImageView art = new android.widget.ImageView(this);
        art.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        try (java.io.InputStream in = getAssets().open("skyline.png")) {
            art.setImageBitmap(android.graphics.BitmapFactory.decodeStream(in));
        } catch (java.io.IOException ex) {
            android.util.Log.w("Launcher", "Background unavailable", ex);
        }
        home.addView(art);
        scroll.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF0081026, 0x80081026, 0x00081026}));
        home.addView(scroll);
        setContentView(home);
        applyImmersive();
        refreshAssetSummary();
    }

    private void launchGame() {
        if (gameRunning) return;
        boolean hostMode = hostRb.isChecked();
        String targetIp = joinIpInput.getText().toString().trim();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_MODE, hostMode ? "host" : "join")
                .putString(KEY_JOIN_IP, targetIp)
                .apply();
        if (!hostMode && targetIp.isEmpty()) {
            Toast.makeText(this, "กรอก IP ของเพื่อนก่อน", Toast.LENGTH_SHORT).show();
            return;
        }
        gameRunning = true;

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);

        gameView = new GameSurfaceView(this);
        frame.addView(gameView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        padEnabled = prefs.getBoolean(KEY_PAD_VISIBLE, false);

        touchControls = new TouchControlsView(this);
        touchControls.setVisibility(padEnabled ? View.VISIBLE : View.GONE);
        frame.addView(touchControls, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        Button back = smallButton("กลับ", "#95CB18", "#101C04");
        back.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_back, 0, 0, 0);
        back.setCompoundDrawablePadding(dp(3));
        back.setTypeface(Typeface.DEFAULT_BOLD);
        back.setMinWidth(0);
        back.setMinimumWidth(0);
        back.setMinHeight(0);
        back.setMinimumHeight(0);
        back.setPadding(dp(8), dp(4), dp(10), dp(4));
        back.setVisibility(View.GONE);
        back.setOnClickListener(v -> {
            AndroidConsole console = AndroidClient.getAndroidConsole();
            if (console == null) return;
            touchControls.releaseAll();
            console.setVirtualKey(27, true);
            console.setVirtualKey(27, false);
        });
        FrameLayout.LayoutParams backLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(36), Gravity.TOP | Gravity.END);
        backLp.topMargin = dp(6);
        backLp.rightMargin = dp(8);
        frame.addView(back, backLp);

        padToggleBtn = new ImageButton(this);
        padToggleBtn.setPadding(dp(6), dp(6), dp(6), dp(6));
        padToggleBtn.setOnClickListener(v -> setPadEnabled(!padEnabled));
        FrameLayout.LayoutParams toggleLp = new FrameLayout.LayoutParams(
                dp(42), dp(42), Gravity.TOP | Gravity.END);
        toggleLp.topMargin = Math.round(getResources().getDisplayMetrics().heightPixels * 0.21f);
        toggleLp.rightMargin = dp(8);
        frame.addView(padToggleBtn, toggleLp);
        refreshPadToggleStyle();

        setContentView(frame);
        applyImmersive();
        gameView.requestFocus();

        AndroidClient.launch(
                getApplicationContext(),
                gameView,
                hostMode,
                primaryIp,
                targetIp,
                () -> runOnUiThread(this::showSoftKeyboard),
                () -> runOnUiThread(this::hideSoftKeyboard),
                visible -> runOnUiThread(() -> back.setVisibility(visible ? View.VISIBLE : View.GONE))
        );
    }

    private void setPadEnabled(boolean enabled) {
        padEnabled = enabled;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_PAD_VISIBLE, enabled).apply();
        if (touchControls != null) {
            if (!enabled) touchControls.releaseAll();
            touchControls.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
        refreshPadToggleStyle();
    }

    private void refreshPadToggleStyle() {
        if (padToggleBtn == null) return;
        padToggleBtn.setContentDescription(padEnabled ? "ซ่อนจอย" : "เปิดจอย");
        padToggleBtn.setTooltipText(padToggleBtn.getContentDescription());
        padToggleBtn.setImageResource(padEnabled ? R.drawable.ic_pad_hide : R.drawable.ic_pad);
        padToggleBtn.setBackground(rounded(padEnabled ? 0xD418443C : 0xC7111930));
    }

    private void showSoftKeyboard() {
        if (touchControls != null) {
            touchControls.releaseAll();
            touchControls.setVisibility(View.GONE);
        }
        if (gameView == null) return;
        gameView.editorActive = true;
        gameView.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.restartInput(gameView);
            imm.showSoftInput(gameView, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideSoftKeyboard() {
        AndroidConsole cons = AndroidClient.getAndroidConsole();
        if (cons != null) cons.notifyKeyboardHidden();
        if (touchControls != null && padEnabled) {
            touchControls.setVisibility(View.VISIBLE);
        }
        if (gameView == null) return;
        gameView.editorActive = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(gameView.getWindowToken(), 0);
    }

    private static final class GameSurfaceView extends SurfaceView {
        volatile boolean editorActive;

        GameSurfaceView(Context ctx) {
            super(ctx);
            setFocusable(true);
            setFocusableInTouchMode(true);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            AndroidConsole cons = AndroidClient.getAndroidConsole();
            if (cons != null) cons.onTouch(event);
            return true;
        }

        @Override
        public boolean onKeyDown(int keyCode, KeyEvent event) {
            AndroidConsole cons = AndroidClient.getAndroidConsole();
            if (cons != null) {
                int vk = AndroidConsole.mapAndroidKeyToVk(keyCode);
                int ch = event.getUnicodeChar();
                cons.injectKey(vk, ch > 0 ? (char) ch : 0, true);
                return true;
            }
            return super.onKeyDown(keyCode, event);
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            AndroidConsole cons = AndroidClient.getAndroidConsole();
            if (cons != null) {
                int vk = AndroidConsole.mapAndroidKeyToVk(keyCode);
                cons.injectKey(vk, (char) 0, false);
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }

        @Override
        public boolean onCheckIsTextEditor() {
            return editorActive;
        }

        @Override
        public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
            if (!editorActive) return null;
            outAttrs.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
            outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE;
            return new BaseInputConnection(this, false) {
                @Override
                public boolean commitText(CharSequence text, int newCursorPosition) {
                    AndroidConsole cons = AndroidClient.getAndroidConsole();
                    if (cons != null && text != null) cons.injectText(text.toString());
                    return true;
                }

                @Override
                public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                    AndroidConsole cons = AndroidClient.getAndroidConsole();
                    if (cons != null) {
                        for (int i = 0; i < beforeLength; i++) {
                            cons.injectKey(8, '\b', true);
                            cons.injectKey(8, '\b', false);
                        }
                    }
                    return true;
                }

                @Override
                public boolean sendKeyEvent(KeyEvent event) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) return onKeyDown(event.getKeyCode(), event);
                    if (event.getAction() == KeyEvent.ACTION_UP) return onKeyUp(event.getKeyCode(), event);
                    return true;
                }

                @Override
                public boolean performEditorAction(int editorAction) {
                    if (editorAction == EditorInfo.IME_ACTION_DONE
                            || editorAction == EditorInfo.IME_ACTION_SEND
                            || editorAction == EditorInfo.IME_ACTION_GO) {
                        AndroidConsole cons = AndroidClient.getAndroidConsole();
                        if (cons != null) {
                            cons.injectKey(10, '\n', true);
                            cons.injectKey(10, '\n', false);
                        }
                        return true;
                    }
                    return super.performEditorAction(editorAction);
                }
            };
        }
    }

    private void refreshAssetSummary() {
        new Thread(() -> {
            try {
                List<R2AssetDownloader.Entry> entries = downloader.loadManifest();
                long[] st = downloader.checkLocalStatus(entries);
                int pct = st[3] > 0 ? (int) (st[2] * 1000L / st[3]) : 0;
                boolean ready = st[1] > 0 && st[0] == st[1];
                packsReady = ready;
                String msg = String.format(Locale.US, "แพ็กเกม %d / %d ไฟล์ (%.2f / %.2f GB)%s",
                        st[0], st[1], st[2] / 1073741824.0, st[3] / 1073741824.0,
                        ready ? " · พร้อมเล่น" : "");
                runOnUiThread(() -> {
                    assetStatusView.setText(msg);
                    progressBar.setProgress(pct);
                    playBtn.setEnabled(ready);
                    if (ready && ga2.client.ui.SkinPicker.hasFile()) launchGame();
                });
            } catch (Exception e) {
                runOnUiThread(() -> assetStatusView.setText("อ่านรายการไฟล์ไม่ได้ " + e.getMessage()));
            }
        }).start();
    }

    private void onDownloadClicked() {
        if (downloading) {
            downloader.cancel();
            downloading = false;
            downloadBtn.setText("โหลด / ตรวจไฟล์");
            return;
        }
        downloading = true;
        downloadBtn.setText("ยกเลิกการดาวน์โหลด");
        downloader.syncAll(new R2AssetDownloader.Listener() {
            @Override
            public void onProgress(long completedBytes, long totalBytes, String currentFile, int doneFiles, int totalFiles) {
                int pct = totalBytes > 0 ? (int) (completedBytes * 1000L / totalBytes) : 0;
                String text = String.format(Locale.US, "%d/%d · %.1f%% · %s",
                        doneFiles, totalFiles, pct / 10.0, currentFile);
                runOnUiThread(() -> {
                    progressBar.setProgress(pct);
                    assetStatusView.setText(text);
                });
            }

            @Override
            public void onDone(int totalFiles, long totalBytes, File rootDir) {
                downloading = false;
                packsReady = true;
                runOnUiThread(() -> {
                    progressBar.setProgress(1000);
                    assetStatusView.setText(String.format(Locale.US, "พร้อมเล่น %d ไฟล์ (%.2f GB) ใน %s",
                            totalFiles, totalBytes / 1073741824.0, rootDir.getName()));
                    downloadBtn.setText("ตรวจไฟล์อีกครั้ง");
                    playBtn.setEnabled(true);
                });
            }

            @Override
            public void onError(String message) {
                downloading = false;
                runOnUiThread(() -> {
                    assetStatusView.setText("หยุดดาวน์โหลดแล้ว " + message);
                    downloadBtn.setText("ดาวน์โหลดต่อ");
                });
            }
        });
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(rounded(0xE5111930));
        int p = dp(12);
        box.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        box.setLayoutParams(lp);
        return box;
    }

    private android.graphics.drawable.GradientDrawable rounded(int color) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setCornerRadius(dp(14));
        shape.setColor(color);
        shape.setStroke(dp(1), 0x33FFFFFF);
        return shape;
    }

    private Button smallButton(String label, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x44FFFFFF), rounded(Color.parseColor(bgHex)), null));
        b.setTextColor(Color.parseColor(fgHex));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        return b;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void applyImmersive() {
        View decor = getWindow().getDecorView();
        if (decor == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = decor.getWindowInsetsController();
            if (ctrl == null) ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @Override
    protected void onPause() {
        if (touchControls != null) touchControls.releaseAll();
        hideSoftKeyboard();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersive();
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        ga2.client.ui.SkinPicker.view(intent);
        if (packsReady && ga2.client.ui.SkinPicker.hasFile()) launchGame();
    }

    @Override
    protected void onActivityResult(int request, int status, android.content.Intent data) {
        super.onActivityResult(request, status, data);
        ga2.client.ui.SkinPicker.receive(this, request, status, data);
    }

    @Override
    protected void onDestroy() {
        ga2.client.ui.SkinPicker.detach(this);
        if (touchControls != null) touchControls.releaseAll();
        if (downloader != null) downloader.cancel();
        super.onDestroy();
    }
}
