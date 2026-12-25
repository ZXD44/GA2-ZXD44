package ga2.android;

import android.content.Context;
import java.io.File;
import kotori.io.JarSource;
import kotori.io.Resource;

/** Resolves GetFlix2 relative paths to Android external files dir and serves bundled APK resources. */
public final class AndroidPaths {
    private static volatile String dataDir = "";
    private static volatile String apkPath = "";
    private static volatile JarSource cachedApkSource;

    private AndroidPaths() {}

    public static void init(Context ctx) {
        File ext = ctx.getExternalFilesDir(null);
        if (ext == null) ext = ctx.getFilesDir();
        dataDir = ext.getAbsolutePath();
        apkPath = ctx.getApplicationInfo().sourceDir;
        cachedApkSource = null;
        ensureDirs();
    }

    public static void ensureDirs() {
        String[] dirs = {
            "bin/cache",
            "bin/skin",
            "doc",
            "lang",
            "server/userdb/getflix2/skins"
        };
        for (String d : dirs) {
            File f = resolveFile(d);
            if (!f.isDirectory()) f.mkdirs();
        }
    }

    public static String dataDir() {
        return dataDir;
    }

    public static String apkPath() {
        return apkPath;
    }

    public static String resolve(String path) {
        if (path == null) return null;
        String base = dataDir;
        if (base == null || base.isEmpty()) return path;
        String p = path.replace('\\', '/');
        if (p.isEmpty()) return base;
        if (p.startsWith("/") || (p.length() >= 2 && p.charAt(1) == ':')) return path;
        while (p.startsWith("./")) p = p.substring(2);
        if (p.isEmpty() || ".".equals(p)) return base;
        return base + "/" + p;
    }

    public static File resolveFile(String path) {
        return new File(resolve(path));
    }

    public static Resource apkResource(String pkg) {
        try {
            JarSource src = cachedApkSource;
            if (src == null) {
                synchronized (AndroidPaths.class) {
                    src = cachedApkSource;
                    if (src == null) {
                        if (apkPath == null || apkPath.isEmpty()) return null;
                        src = new JarSource(new File(apkPath));
                        cachedApkSource = src;
                    }
                }
            }
            return src.getRoot().getResource(pkg);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
