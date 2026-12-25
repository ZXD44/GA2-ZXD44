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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CompatBridge.setContext(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyImmersive();

        downloader = new R2AssetDownloader(this);
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B0F17"));
        int pad = dp(16);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(pad, pad, pad, pad);
        scroll.addView(left);

        TextView title = new TextView(this);
        title.setText("GetFlix2 66334 · Native Android");
        title.setTextColor(Color.parseColor("#FACC15"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        TextView sub = new TextView(this);
        sub.setText("ART + OpenGL ES 3.0 + Tailscale LAN TCP · Authentic 2008 Engine");
        sub.setTextColor(Color.parseColor("#94A3B8"));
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
                : "LAN IP: " + primaryIp + " (Tailscale not detected)";
        ipView.setText(ipLabel);
        ipView.setTextColor(netInfo.tailscaleIp != null ? Color.parseColor("#4ADE80") : Color.parseColor("#E2E8F0"));
        ipView.setTextSize(13);
        ipView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        ipRow.addView(ipView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button copyBtn = smallButton("Copy IP", "#1E293B", "#F8FAFC");
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("GA2 IP", primaryIp));
                Toast.makeText(this, "Copied " + primaryIp, Toast.LENGTH_SHORT).show();
            }
        });
        ipRow.addView(copyBtn);
        netCard.addView(ipRow);

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.HORIZONTAL);
        modeGroup.setPadding(0, dp(8), 0, dp(6));

        hostRb = new RadioButton(this);
        hostRb.setId(View.generateViewId());
        hostRb.setText("Host (0.0.0.0:7000/8000/8001)");
        hostRb.setTextColor(Color.WHITE);
        hostRb.setTextSize(12);

        RadioButton joinRb = new RadioButton(this);
        joinRb.setId(View.generateViewId());
        joinRb.setText("Join Friend (Tailscale IP)");
        joinRb.setTextColor(Color.WHITE);
        joinRb.setTextSize(12);

        modeGroup.addView(hostRb);
        modeGroup.addView(joinRb);
        netCard.addView(modeGroup);

        joinIpInput = new EditText(this);
        joinIpInput.setHint("Friend Tailscale / LAN IP (e.g. 100.64.x.x)");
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
        joinIpInput.setEnabled(isJoin);
        modeGroup.setOnCheckedChangeListener((g, id) -> {
            boolean j = (id == joinRb.getId());
            joinIpInput.setEnabled(j);
            prefs.edit().putString(KEY_MODE, j ? "join" : "host").apply();
        });
        left.addView(netCard);

        // R2 Asset Pack card
        LinearLayout assetCard = card();
        assetStatusView = new TextView(this);
        assetStatusView.setText("Checking local game packs…");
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

        downloadBtn = smallButton("Download / Verify Packs (1.38 GB)", "#334155", "#F8FAFC");
        downloadBtn.setOnClickListener(v -> onDownloadClicked());
        LinearLayout.LayoutParams dlParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        dlParams.rightMargin = dp(8);
        btnRow.addView(downloadBtn, dlParams);

        playBtn = smallButton("Play GetFlix2 2008", "#FACC15", "#0B0F17");
        playBtn.setTypeface(Typeface.DEFAULT_BOLD);
        playBtn.setTextSize(14);
        playBtn.setEnabled(false);
        playBtn.setOnClickListener(v -> launchGame());
        btnRow.addView(playBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        assetCard.addView(btnRow);
        left.addView(assetCard);

        setContentView(scroll);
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
            Toast.makeText(this, "Enter friend Tailscale/LAN IP first", Toast.LENGTH_SHORT).show();
            return;
        }
        gameRunning = true;

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);

        gameView = new GameSurfaceView(this);
        frame.addView(gameView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        Button kbBtn = smallButton("KB", "#880B0F17", "#FACC15");
        kbBtn.setTypeface(Typeface.DEFAULT_BOLD);
        FrameLayout.LayoutParams kbLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        kbLp.topMargin = dp(8);
        kbLp.rightMargin = dp(8);
        kbBtn.setOnClickListener(v -> showSoftKeyboard());
        frame.addView(kbBtn, kbLp);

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
                () -> runOnUiThread(this::hideSoftKeyboard)
        );
    }

    private void showSoftKeyboard() {
        if (gameView == null) return;
        gameView.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(gameView, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideSoftKeyboard() {
        if (gameView == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(gameView.getWindowToken(), 0);
    }

    private static final class GameSurfaceView extends SurfaceView {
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
            return true;
        }

        @Override
        public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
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
                String msg = String.format(Locale.US, "Packs: %d / %d files (%.2f / %.2f GB)%s",
                        st[0], st[1], st[2] / 1073741824.0, st[3] / 1073741824.0,
                        ready ? " · READY" : "");
                runOnUiThread(() -> {
                    assetStatusView.setText(msg);
                    progressBar.setProgress(pct);
                    playBtn.setEnabled(ready);
                });
            } catch (Exception e) {
                runOnUiThread(() -> assetStatusView.setText("Manifest error: " + e.getMessage()));
            }
        }).start();
    }

    private void onDownloadClicked() {
        if (downloading) {
            downloader.cancel();
            downloading = false;
            downloadBtn.setText("Download / Verify Packs (1.38 GB)");
            return;
        }
        downloading = true;
        downloadBtn.setText("Cancel Download");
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
                    assetStatusView.setText(String.format(Locale.US, "Ready: %d files (%.2f GB) in %s",
                            totalFiles, totalBytes / 1073741824.0, rootDir.getName()));
                    downloadBtn.setText("Verify Packs Again");
                    playBtn.setEnabled(true);
                });
            }

            @Override
            public void onError(String message) {
                downloading = false;
                runOnUiThread(() -> {
                    assetStatusView.setText("Download stopped: " + message);
                    downloadBtn.setText("Resume Download");
                });
            }
        });
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#131B2A"));
        int p = dp(12);
        box.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        box.setLayoutParams(lp);
        return box;
    }

    private Button smallButton(String label, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setBackgroundColor(Color.parseColor(bgHex));
        b.setTextColor(Color.parseColor(fgHex));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        return b;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void applyImmersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersive();
    }

    @Override
    protected void onDestroy() {
        if (downloader != null) downloader.cancel();
        super.onDestroy();
    }
}
