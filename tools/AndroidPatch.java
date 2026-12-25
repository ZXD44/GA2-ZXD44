import javassist.*;
import javassist.bytecode.ClassFile;
import javassist.bytecode.ConstPool;
import javassist.expr.*;

import java.io.*;
import java.util.*;
import java.util.jar.*;

/**
 * Surgical Javassist patcher for GetFlix2 66334 on Android ART.
 * - Redirects Resource.fromClass -> APK JarSource via AndroidPaths
 * - Resolves relative file paths in ga2.* / kotori.* -> Android external files dir
 * - Routes JpegGLImage & VecMovie through Android MovieTexture
 * - Keeps TitleScene, TCPConnection, TCPConnectionServer, StageServerRunner untouched
 */
public final class AndroidPatch {
    private static final Set<String> IO_TARGETS = Set.of(
            "java.io.File",
            "java.io.FileInputStream",
            "java.io.FileOutputStream",
            "java.io.FileWriter",
            "java.io.RandomAccessFile"
    );

    private static final Set<String> SKIP_PATH_PATCH = Set.of(
            "kotori.io.Resource",
            "kotori.io.KxrFile"
    );

    private static byte[] toBytes(CtClass cc) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(8192);
        try (DataOutputStream dos = new DataOutputStream(baos)) {
            cc.getClassFile().write(dos);
        }
        return baos.toByteArray();
    }

    private static boolean mentionsIoClass(byte[] classBytes) {
        String[] needles = {
                "java/io/File",
                "java/io/FileInputStream",
                "java/io/FileOutputStream",
                "java/io/FileWriter",
                "java/io/RandomAccessFile"
        };
        try (DataInputStream dis = new DataInputStream(new ByteArrayInputStream(classBytes))) {
            ClassFile cf = new ClassFile(dis);
            ConstPool cp = cf.getConstPool();
            for (int i = 1; i < cp.getSize(); i++) {
                int tag = cp.getTag(i);
                if (tag == ConstPool.CONST_Utf8) {
                    String s = cp.getUtf8Info(i);
                    for (String n : needles) {
                        if (s.equals(n)) return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: AndroidPatch <in.jar> <out.jar> [extraClasspath...]");
        }
        String inJar = args[0];
        String outJar = args[1];

        ClassPool pool = ClassPool.getDefault();
        pool.appendClassPath(inJar);
        for (int i = 2; i < args.length; i++) {
            pool.appendClassPath(args[i]);
        }

        Map<String, byte[]> patched = new LinkedHashMap<>();

        // 1. kotori.io.Resource -> APK JarSource & AndroidPaths
        CtClass resource = pool.get("kotori.io.Resource");
        resource.getDeclaredMethod("fromClass").setBody(
                "{ return ga2.android.AndroidPaths.apkResource($2); }");
        resource.getDeclaredMethod("open", new CtClass[]{pool.get("java.lang.String")})
                .insertBefore("{ $1 = ga2.android.AndroidPaths.resolve($1); }");
        resource.getDeclaredMethod("openWorkingDirectory").setBody(
                "{ return openDirectory(new java.io.File(ga2.android.AndroidPaths.dataDir())); }");
        patched.put("kotori/io/Resource.class", toBytes(resource));

        // 2. kotori.io.KxrFile -> AndroidPaths
        CtClass kxr = pool.get("kotori.io.KxrFile");
        kxr.getDeclaredMethod("open", new CtClass[]{
                pool.get("java.lang.String"), pool.get("java.lang.String"),
                pool.get("java.lang.String"), pool.get("java.lang.ClassLoader")
        }).insertBefore("{ $1 = ga2.android.AndroidPaths.resolve($1); }");
        kxr.getDeclaredMethod("openClean", new CtClass[]{
                pool.get("java.lang.String"), pool.get("java.lang.String")
        }).insertBefore("{ $1 = ga2.android.AndroidPaths.resolve($1); }");
        patched.put("kotori/io/KxrFile.class", toBytes(kxr));

        // 3. JpegGLImage -> Android BitmapFactory bottom-up RGB
        CtClass jpeg = pool.get("kotori.gfx.img.JpegGLImage");
        jpeg.getDeclaredMethod("toArrayGLImage").setBody(
                "{"
                + "  kotori.gfx.img.ArrayGLImage image = new kotori.gfx.img.ArrayGLImage(width, height, 6407, 5121);"
                + "  kotori.gfx.MovieTexture.decodeJpeg(data, width, height, (byte[])image.getPixels());"
                + "  return image;"
                + "}");
        patched.put("kotori/gfx/img/JpegGLImage.class", toBytes(jpeg));

        // 4. VecMovie is overridden directly in android/game-src/kotori/app/VecMovie.java

        // 5. Null guard in AmpedStageData.getCollisionModel
        CtClass stageData = pool.get("ga2.data.AmpedStageData");
        stageData.getDeclaredMethod("getCollisionModel").insertBefore("{ if ($1 == null) return null; }");
        patched.put("ga2/data/AmpedStageData.class", toBytes(stageData));

        // 6. Clean visitor count string in MyRoomStagePanel$Intro
        CtClass intro = pool.get("ga2.stage.ui.MyRoomStagePanel$Intro");
        intro.getDeclaredMethod("updateVisitors").instrument(new ExprEditor() {
            @Override
            public void edit(MethodCall call) throws CannotCompileException {
                if ("java.lang.String".equals(call.getClassName()) && "format".equals(call.getMethodName())) {
                    call.replace("{ $_ = java.lang.String.valueOf($2[0]); }");
                }
            }
        });
        patched.put("ga2/stage/ui/MyRoomStagePanel$Intro.class", toBytes(intro));

        // 7. Universal relative-path resolution for ga2.* & kotori.* classes that call new File*/FileInputStream/etc.
        int pathPatchedClasses = 0;
        int pathPatchedCalls = 0;
        try (JarFile jf = new JarFile(inJar)) {
            Enumeration<JarEntry> entries = jf.entries();
            while (entries.hasMoreElements()) {
                JarEntry je = entries.nextElement();
                String name = je.getName();
                if (!name.endsWith(".class") || patched.containsKey(name)) continue;
                if (!name.startsWith("ga2/") && !name.startsWith("kotori/")) continue;
                if (name.startsWith("ga2/android/") || name.startsWith("ga2/compat/")) continue;
                String clsName = name.substring(0, name.length() - 6).replace('/', '.');
                if (SKIP_PATH_PATCH.contains(clsName)) continue;

                byte[] raw;
                try (InputStream is = jf.getInputStream(je)) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(Math.max(1024, (int) je.getSize()));
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) >= 0) baos.write(buf, 0, n);
                    raw = baos.toByteArray();
                }
                if (!mentionsIoClass(raw)) continue;

                CtClass cc = pool.get(clsName);
                if (cc.isFrozen()) cc.defrost();
                final int[] hits = {0};
                cc.instrument(new ExprEditor() {
                    @Override
                    public void edit(NewExpr ne) throws CannotCompileException {
                        String cn = ne.getClassName();
                        if (!IO_TARGETS.contains(cn)) return;
                        String sig = ne.getSignature();
                        if ("(Ljava/lang/String;)V".equals(sig)) {
                            ne.replace("{ $_ = $proceed(ga2.android.AndroidPaths.resolve($1)); }");
                            hits[0]++;
                        } else if ("(Ljava/lang/String;Ljava/lang/String;)V".equals(sig)) {
                            if ("java.io.File".equals(cn) || "java.io.RandomAccessFile".equals(cn)) {
                                ne.replace("{ $_ = $proceed(ga2.android.AndroidPaths.resolve($1), $2); }");
                                hits[0]++;
                            }
                        } else if ("(Ljava/lang/String;Z)V".equals(sig)) {
                            if ("java.io.FileOutputStream".equals(cn) || "java.io.FileWriter".equals(cn)) {
                                ne.replace("{ $_ = $proceed(ga2.android.AndroidPaths.resolve($1), $2); }");
                                hits[0]++;
                            }
                        }
                    }
                });
                if (hits[0] > 0) {
                    patched.put(name, toBytes(cc));
                    pathPatchedClasses++;
                    pathPatchedCalls += hits[0];
                }
            }
        }

        // Write output JAR preserving all unmodified entries byte-for-byte
        int totalEntries = 0;
        try (JarFile jf = new JarFile(inJar);
             JarOutputStream jos = new JarOutputStream(new BufferedOutputStream(new FileOutputStream(outJar)))) {
            Enumeration<JarEntry> entries = jf.entries();
            byte[] buf = new byte[8192];
            while (entries.hasMoreElements()) {
                JarEntry je = entries.nextElement();
                String name = je.getName();
                jos.putNextEntry(new JarEntry(name));
                byte[] override = patched.get(name);
                if (override != null) {
                    jos.write(override);
                } else {
                    try (InputStream is = jf.getInputStream(je)) {
                        int n;
                        while ((n = is.read(buf)) >= 0) jos.write(buf, 0, n);
                    }
                }
                jos.closeEntry();
                totalEntries++;
            }
        }

        System.out.println("    AndroidPatch: " + patched.size() + " class(es) patched ("
                + pathPatchedClasses + " path-resolved classes, " + pathPatchedCalls + " IO ctor calls), "
                + totalEntries + " total entries.");
    }
}
