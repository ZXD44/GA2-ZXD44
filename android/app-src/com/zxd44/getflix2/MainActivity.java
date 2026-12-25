package com.zxd44.getflix2;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import ga2.compat.CompatBridge;
import kotori.gfx.GLAndroid;

import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public final class MainActivity extends Activity {
    private static final String PREFS = "ga2_prefs";
    private static final String KEY_MODE = "net_mode";
    private static final String KEY_JOIN_IP = "join_ip";

    private R2AssetDownloader downloader;
    private GLSurfaceView glView;
    private TextView ipView;
    private TextView glInfoView;
    private TextView assetStatusView;
    private ProgressBar progressBar;
    private Button downloadBtn;
    private EditText joinIpInput;
    private volatile boolean downloading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CompatBridge.setContext(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyImmersive();

        downloader = new R2AssetDownloader(this);
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.parseColor("#0B0F17"));
        int pad = dp(14);
        root.setPadding(pad, pad, pad, pad);

        // Left panel: controls, Tailscale networking, R2 pack downloader
        ScrollView leftScroll = new ScrollView(this);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.35f);
        leftParams.rightMargin = dp(12);
        leftScroll.setLayoutParams(leftParams);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        leftScroll.addView(left);

        TextView title = new TextView(this);
        title.setText("GetFlix2 66334 · Native Android (Phase 1)");
        title.setTextColor(Color.parseColor("#FACC15"));
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        TextView sub = new TextView(this);
        sub.setText("ART + OpenGL ES 3.0 + Tailscale LAN · Authentic 2008 Engine Bootstrap");
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(11);
        sub.setPadding(0, dp(2), 0, dp(10));
        left.addView(sub);

        // Tailscale / LAN IP card
        LinearLayout netCard = card();
        TailscaleNet.NetInfo netInfo = TailscaleNet.inspect();
        final String primaryIp = netInfo.primaryIp();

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
        modeGroup.setPadding(0, dp(6), 0, dp(4));

        RadioButton hostRb = new RadioButton(this);
        hostRb.setId(View.generateViewId());
        hostRb.setText("Host (0.0.0.0:8000)");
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
        joinIpInput.setHint("e.g. 100.64.x.x");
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
        joinIpInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                prefs.edit().putString(KEY_JOIN_IP, joinIpInput.getText().toString().trim()).apply();
            }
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
        assetCard.addView(progressBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        downloadBtn = smallButton("Download / Verify Packs (1.38 GB)", "#FACC15", "#0B0F17");
        downloadBtn.setTypeface(Typeface.DEFAULT_BOLD);
        downloadBtn.setOnClickListener(v -> onDownloadClicked());
        assetCard.addView(downloadBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        left.addView(assetCard);

        // Engine / DEX self-check card
        LinearLayout checkCard = card();
        TextView dexCheck = new TextView(this);
        String dexResult;
        try {
            Class.forName("ga2.client.GetAmped2", false, getClassLoader());
            Class.forName("ga2.compat.awt.image.BufferedImage", false, getClassLoader());
            Class.forName("kotori.gfx.GLAndroid", false, getClassLoader());
            dexResult = "DEX check: PASS (GetAmped2 + ga2.compat + GLAndroid)";
        } catch (Throwable t) {
            dexResult = "DEX check: FAIL (" + t.getClass().getSimpleName() + ": " + t.getMessage() + ")";
        }
        dexCheck.setText(dexResult);
        dexCheck.setTextColor(dexResult.contains("PASS") ? Color.parseColor("#4ADE80") : Color.parseColor("#F87171"));
        dexCheck.setTextSize(11);
        dexCheck.setTypeface(Typeface.MONOSPACE);
        checkCard.addView(dexCheck);

        glInfoView = new TextView(this);
        glInfoView.setText("OpenGL ES 3.0: initializing…");
        glInfoView.setTextColor(Color.parseColor("#38BDF8"));
        glInfoView.setTextSize(11);
        glInfoView.setTypeface(Typeface.MONOSPACE);
        glInfoView.setPadding(0, dp(4), 0, 0);
        checkCard.addView(glInfoView);
        left.addView(checkCard);

        root.addView(leftScroll);

        // Right panel: live OpenGL ES 3.0 GLSurfaceView preview
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(3);
        glView.setRenderer(new GLSurfaceView.Renderer() {
            private float hue = 0f;

            @Override
            public void onSurfaceCreated(GL10 gl, EGLConfig config) {
                GLAndroid.initContext(1280, 720);
                String renderer = GLES30.glGetString(GLES30.GL_RENDERER);
                String version = GLES30.glGetString(GLES30.GL_VERSION);
                runOnUiThread(() -> glInfoView.setText("GLES3: " + version + " | " + renderer + " | GLAndroid OK"));
            }

            @Override
            public void onSurfaceChanged(GL10 gl, int width, int height) {
                GLAndroid.resize(width, height);
                GLES30.glViewport(0, 0, width, height);
            }

            @Override
            public void onDrawFrame(GL10 gl) {
                hue += 0.008f;
                float r = 0.07f + 0.05f * (float) Math.sin(hue);
                float g = 0.14f + 0.08f * (float) Math.sin(hue + 2.0f);
                float b = 0.24f + 0.10f * (float) Math.sin(hue + 4.0f);
                GLES30.glClearColor(r, g, b, 1.0f);
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
            }
        });
        LinearLayout.LayoutParams glParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.0f);
        root.addView(glView, glParams);

        setContentView(root);
        refreshAssetSummary();
    }

    private void refreshAssetSummary() {
        new Thread(() -> {
            try {
                List<R2AssetDownloader.Entry> entries = downloader.loadManifest();
                long[] st = downloader.checkLocalStatus(entries);
                int pct = st[3] > 0 ? (int) (st[2] * 1000L / st[3]) : 0;
                String msg = String.format(Locale.US, "Packs: %d / %d files (%.2f / %.2f GB)",
                        st[0], st[1], st[2] / 1073741824.0, st[3] / 1073741824.0);
                runOnUiThread(() -> {
                    assetStatusView.setText(msg);
                    progressBar.setProgress(pct);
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
                runOnUiThread(() -> {
                    progressBar.setProgress(1000);
                    assetStatusView.setText(String.format(Locale.US, "Ready: %d files (%.2f GB) in %s",
                            totalFiles, totalBytes / 1073741824.0, rootDir.getName()));
                    downloadBtn.setText("Verify Packs Again");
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
        int p = dp(10);
        box.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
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
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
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
        if (glView != null) glView.onResume();
    }

    @Override
    protected void onPause() {
        if (glView != null) glView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (downloader != null) downloader.cancel();
        super.onDestroy();
    }
}
