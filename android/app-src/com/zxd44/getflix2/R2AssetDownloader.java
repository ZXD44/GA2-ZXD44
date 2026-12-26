package com.zxd44.getflix2;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Resumable HTTP Range downloader for GetFlix2 66334 runtime packs hosted on Cloudflare R2.
 */
public final class R2AssetDownloader {
    public static final String BASE_URL = "https://pub-e4c653dc3f0c409394686d08f6a87a0a.r2.dev/ga2/";

    public static final class Entry {
        public final String path;
        public final long size;

        Entry(String path, long size) {
            this.path = path;
            this.size = size;
        }
    }

    public interface Listener {
        void onProgress(long completedBytes, long totalBytes, String currentFile, int doneFiles, int totalFiles);
        void onDone(int totalFiles, long totalBytes, File rootDir);
        void onError(String message);
    }

    private final Context context;
    private volatile boolean cancelled;

    public R2AssetDownloader(Context context) {
        this.context = context.getApplicationContext();
    }

    public void cancel() {
        cancelled = true;
    }

    public File getDataRoot() {
        File dir = context.getExternalFilesDir(null);
        return dir != null ? dir : context.getFilesDir();
    }

    public List<Entry> loadManifest() throws IOException {
        try (InputStream in = context.getAssets().open("r2-manifest.json");
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                bos.write(buf, 0, n);
            }
            String json = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(json);
            List<Entry> out = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Entry(o.getString("path"), o.getLong("size")));
            }
            return out;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("รายการ r2-manifest.json ไม่ถูกต้อง: " + e.getMessage(), e);
        }
    }

    public static String encodePath(String relPath) {
        String[] parts = relPath.split("/");
        StringBuilder sb = new StringBuilder(relPath.length() + 16);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(URLEncoder.encode(parts[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return sb.toString();
    }

    public long[] checkLocalStatus(List<Entry> entries) {
        File root = getDataRoot();
        long doneBytes = 0;
        long totalBytes = 0;
        int doneFiles = 0;
        for (Entry e : entries) {
            totalBytes += e.size;
            File f = new File(root, e.path);
            if (f.isFile() && f.length() == e.size) {
                doneBytes += e.size;
                doneFiles++;
            }
        }
        return new long[]{ doneFiles, entries.size(), doneBytes, totalBytes };
    }

    public void syncAll(Listener listener) {
        cancelled = false;
        new Thread(() -> {
            try {
                List<Entry> entries = loadManifest();
                File root = getDataRoot();
                long totalBytes = 0;
                for (Entry e : entries) totalBytes += e.size;

                long completedBytes = 0;
                int doneFiles = 0;
                byte[] buf = new byte[64 * 1024];

                for (Entry e : entries) {
                    if (cancelled) {
                        listener.onError("Cancelled");
                        return;
                    }
                    File target = new File(root, e.path);
                    File parent = target.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        throw new IOException("สร้างโฟลเดอร์ไม่ได้: " + parent);
                    }
                    if (target.isFile() && target.length() == e.size) {
                        completedBytes += e.size;
                        doneFiles++;
                        listener.onProgress(completedBytes, totalBytes, e.path, doneFiles, entries.size());
                        continue;
                    }
                    File part = new File(target.getPath() + ".part");
                    long existing = part.isFile() ? part.length() : 0;
                    if (existing > e.size) {
                        part.delete();
                        existing = 0;
                    }
                    if (existing < e.size) {
                        String urlStr = BASE_URL + encodePath(e.path);
                        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                        conn.setConnectTimeout(15000);
                        conn.setReadTimeout(30000);
                        conn.setRequestMethod("GET");
                        if (existing > 0) {
                            conn.setRequestProperty("Range", "bytes=" + existing + "-");
                        }
                        int code = conn.getResponseCode();
                        if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                            conn.disconnect();
                            throw new IOException("HTTP " + code + " สำหรับ " + e.path);
                        }
                        boolean append = (code == HttpURLConnection.HTTP_PARTIAL && existing > 0);
                        long fileBytes = append ? existing : 0;
                        long lastNotify = 0;
                        try (InputStream in = new BufferedInputStream(conn.getInputStream());
                             FileOutputStream out = new FileOutputStream(part, append)) {
                            int n;
                            while ((n = in.read(buf)) >= 0) {
                                if (cancelled) {
                                    conn.disconnect();
                                    listener.onError("Cancelled");
                                    return;
                                }
                                out.write(buf, 0, n);
                                fileBytes += n;
                                long now = System.currentTimeMillis();
                                if (now - lastNotify >= 150) {
                                    lastNotify = now;
                                    listener.onProgress(completedBytes + fileBytes, totalBytes, e.path, doneFiles, entries.size());
                                }
                            }
                        } finally {
                            conn.disconnect();
                        }
                    }
                    if (part.length() != e.size) {
                        throw new IOException("ขนาดไฟล์ไม่ตรง " + e.path + ": ได้ " + part.length() + ", ต้องการ " + e.size);
                    }
                    if (target.exists() && !target.delete()) {
                        throw new IOException("แทนที่ไม่ได้: " + target);
                    }
                    if (!part.renameTo(target)) {
                        throw new IOException("เปลี่ยนชื่อไม่ได้: " + part);
                    }
                    completedBytes += e.size;
                    doneFiles++;
                    listener.onProgress(completedBytes, totalBytes, e.path, doneFiles, entries.size());
                }
                listener.onDone(entries.size(), totalBytes, root);
            } catch (Exception ex) {
                listener.onError(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
            }
        }, "R2AssetDownloader").start();
    }
}
