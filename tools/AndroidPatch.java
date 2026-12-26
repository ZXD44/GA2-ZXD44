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
 * - Keeps TCPConnection, TCPConnectionServer, StageServerRunner untouched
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

        // Load compressed voices through the existing resource path on the game thread.
        // Only MediaCodec runs asynchronously. A cold battle clip can be skipped until ready.
        CtClass voice = pool.get("ga2.data.VoiceSet");
        CtMethod prepare = CtNewMethod.copy(voice.getDeclaredMethod("getVoiceSound"), "prepareBattleClip", voice, null);
        prepare.instrument(new ExprEditor() {
            @Override public void edit(NewExpr expr) throws CannotCompileException {
                if (expr.getClassName().equals("kotori.app.VorbisSong"))
                    expr.replace("{ $_ = kotori.app.VorbisSong.prepare($1); }");
            }
        });
        voice.addMethod(prepare);
        voice.addMethod(CtNewMethod.make(
                "public void warmBattleVoice() { if (song != null || voice == null || err) return;"
                + " for (int i = 0; i < voice.length; i++) if (voice[i] != null) { prepareBattleClip(i); return; } }", voice));
        voice.getDeclaredMethod("preloard").setBody("{ warmBattleVoice(); }");
        patched.put("ga2/data/VoiceSet.class", toBytes(voice));

        CtClass player = pool.get("ga2.stage.PlayerViewModel");
        player.getDeclaredMethod("updatePlayerViewData").insertAfter(
                "{ if (voiceset != null && ga2.setting.GameSetting.getSetting().voiceenabled) voiceset.warmBattleVoice(); }");
        patched.put("ga2/stage/PlayerViewModel.class", toBytes(player));

        CtClass model = pool.get("kotori.gfx.KGLScriptModel");
        model.instrument(new ExprEditor() {
            @Override public void edit(MethodCall call) throws CannotCompileException {
                if (call.getClassName().equals("ga2.data.VoiceSet") && call.getMethodName().equals("getVoiceSound"))
                    call.replace("{ $_ = $0.prepareBattleClip($1); }");
            }
        });
        patched.put("kotori/gfx/KGLScriptModel.class", toBytes(model));

        CtClass figure = pool.get("kotori.kwt.TextFigure");
        figure.getDeclaredMethod("setFont").insertBefore(
                "{ if ($1 instanceof kotori.gfx.font.SingleBitmapFont && ga2.android.ThaiText.containsThai(this.text))"
                + " $1 = kotori.kwt.KWTManager.getLibrary().getFont(\"gothic\"); }");
        figure.getDeclaredMethod("setText").insertAfter(
                "{ if (this.font instanceof kotori.gfx.font.SingleBitmapFont && ga2.android.ThaiText.containsThai(this.text))"
                + " this.setFont(this.font); }");
        patched.put("kotori/kwt/TextFigure.class", toBytes(figure));

        // 3b. AmpedButton2 labels are set directly from code (e.g. "Hide Players"), not through the dict.
        CtClass button2 = pool.get("ga2.laf.amped2.AmpedButton2");
        button2.getDeclaredMethod("setParam").insertBefore(
                "{ if ($1 == 54 && ($2 instanceof String)) $2 = ga2.android.ThaiText.display((String)$2); }");
        patched.put("ga2/laf/amped2/AmpedButton2.class", toBytes(button2));

        CtClass texture = pool.get("kotori.gfx.img.ResourceTexture");
        texture.getDeclaredMethod("_texImage").instrument(new ExprEditor() {
            @Override public void edit(MethodCall call) throws CannotCompileException {
                if (call.getMethodName().equals("getContent"))
                    call.replace("{ $_ = ga2.android.ThaiButtons.caption($0, $proceed()); }");
            }
        });
        patched.put("kotori/gfx/img/ResourceTexture.class", toBytes(texture));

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
                boolean ui = name.startsWith("ga2/client/ui/") || name.startsWith("ga2/stage/ui/")
                        || name.startsWith("ga2/laf/");
                if (!ui && !mentionsIoClass(raw)) continue;

                CtClass cc = pool.get(clsName);
                if (cc.isFrozen()) cc.defrost();
                final int[] hits = {0};
                if (clsName.equals("ga2.client.ui.SkinEditScene")) {
                    for (CtMethod start : cc.getDeclaredMethods())
                        if (start.getName().equals("start"))
                            start.insertAfter("{ ga2.client.ui.SkinPicker.editor(topmenu); }");
                    cc.getDeclaredMethod("exit").insertBefore("{ ga2.client.ui.SkinPicker.editor(null); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.stage.ui.MyRoomStagePanel")) {
                    cc.getDeclaredMethod("updateFrame").insertAfter(
                            "{ if (ga2.client.ui.SkinPicker.hasFile()) ga2.client.ui.SkinPicker.enter(skineditmenu); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.stage.ui.MyRoomStagePanel$ExitSkinEditListener")) {
                    cc.getDeclaredMethod("actionPerformed").instrument(new ExprEditor() {
                        public void edit(MethodCall call) throws CannotCompileException {
                            if (call.getMethodName().equals("tryonSkin")) {
                                call.replace("{ if (!ga2.client.ui.SkinPicker.equip(this.this$0.con, $1)) {"
                                        + " $proceed($$); ga2.client.ui.SkinPicker.setTryon(this.this$0.con.getUserData().info, $1); }"
                                        + " if (this.this$0.intro != null) this.this$0.intro.setPreview(this.this$0.con.getUserData().info); }");
                            }
                        }
                    });
                    hits[0]++;
                }
                if (clsName.equals("ga2.laf.amped2.CharaPreviewPanel")) {
                    cc.getDeclaredMethod("setUserInfo").insertAfter("{ ga2.client.ui.SkinPicker.applyTryon(this, $1); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.client.ui.SkinEditScene$TopMenu")) {
                    cc.getDeclaredMethod("saveSkin").setBody(
                            "{ ga2.client.ui.SkinPicker.save(buildPlayerSkinData(), this.this$0.extraskin); }");
                    cc.getDeclaredMethod("openSkin").setBody(
                            "{ this.this$0.bodyedit.saveParts(); this.this$0.faceedit.saveParts();"
                            + " this.this$0.headedit.saveParts(); ga2.client.ui.SkinPicker.open(this); }");
                    cc.getDeclaredMethod("loadSkinFile").instrument(new ExprEditor() {
                        public void edit(FieldAccess field) throws CannotCompileException {
                            if (field.isWriter() && field.getFieldName().equals("accs"))
                                field.replace("{ $proceed(ga2.client.ui.SkinPicker.equippedAccessory(this.this$0)); }");
                        }
                        public void edit(MethodCall call) throws CannotCompileException {
                            if (call.getMethodName().equals("partsSelect"))
                                call.replace("{ }");
                            else if (call.getClassName().equals("ga2.data.PlayerViewData") && call.getMethodName().equals("set"))
                                call.replace("{ $5 = this.this$0.ui.accs; $proceed($$); }");
                            else if (call.getMethodName().equals("readObject"))
                                call.replace("{ try { $_ = $proceed(); } finally { $0.close(); } }");
                            else if (call.getMethodName().equals("uncompress"))
                                call.replace("{ $_ = kotori.util.KotoriUtil.uncompressUntrusted($1); }");
                            else if (call.getClassName().equals("ga2.data.PlayerSkinCipherData") && call.getMethodName().equals("createruid"))
                                call.replace("{ $_ = this.this$0.ui.useridhash; }");
                            else if (call.getClassName().equals("ga2.data.PlayerSkinCipherData") && call.getMethodName().equals("extraskin"))
                                call.replace("{ $_ = false; }");
                        }
                    });
                    hits[0]++;
                }
                if (clsName.equals("ga2.client.ui.ImageCanvas")) {
                    // Fit after layout. Desktop panning allows half the viewport to be empty.
                    cc.addField(CtField.make("private boolean fitOnPaint;", cc));
                    cc.getDeclaredMethod("setImage").insertAfter("{ if ($4) fitOnPaint = true; }");
                    cc.getDeclaredMethod("paint").insertBefore(
                            "{ if (fitOnPaint && img != null && bnd.w > 0 && bnd.h > 0) {"
                            + " int i = 0; while (i+1 < zooms.length && img.getWidth()*zooms[i+1] <= bnd.w*100"
                            + " && img.getHeight()*zooms[i+1] <= bnd.h*100) i++;"
                            + " fitOnPaint = false; cx = 0; cy = 0; setZoom(i); } }");
                    for (String method : List.of("move", "zoom"))
                        cc.getDeclaredMethod(method).insertAfter("{ setZoom(zoomi); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.client.ui.SkinEditorBand") || clsName.equals("ga2.client.ui.SkinEditorDock")) {
                    cc.getDeclaredMethod("makeButton").insertBefore("{ $1 = ga2.android.ThaiText.display($1); }");
                    if (clsName.endsWith("Band")) {
                        // Keep selection tools together on row one and colour tools on row two.
                        cc.getDeclaredMethod("modeButtons").insertAfter(
                                "{ if (!$1) { $_[3] = clearbtn; $_[4] = fillbtn; $_[5] = colorswapbtn;"
                                + " $_[6] = scopebtn; $_[7] = methodbtn; } }");
                        cc.getDeclaredMethod("modeButtonRects").insertBefore(
                                "{ if ($5 >= 8 && $4 >= 28 + $7) $6 = ($3 + $7) / (($5 + 1) / 2) - $7 - 0.1f; }");
                        cc.getDeclaredMethod("toleranceLabel").setBody("{ return \"ความไว \" + ga2.client.ui.ImageCanvas.wandTolerance; }");
                        cc.getDeclaredMethod("angleLabel").setBody("{ return \"มุม \" + (int)ROTATE_ANGLES[rotateAngle]; }");
                        cc.getDeclaredMethod("axisLabel").insertAfter("{ $_ = $_.replace(\"Axis\", \"แกน\"); }");
                        cc.getDeclaredMethod("setLabel").insertBefore("{ $2 = ga2.android.ThaiText.display($2); }");
                    } else {
                        for (String method : List.of("autoSaveLabel", "outlineLabel"))
                            cc.getDeclaredMethod(method).insertAfter("{ $_ = ga2.android.ThaiText.display($_); }");
                    }
                    hits[0]++;
                }
                if (clsName.equals("ga2.stage.ui.ArcadeStagePanel")) {
                    // Local Arcade uses the same explicit Yes/No dialog as the tutorial.
                    // Keep the original match restrictions and prompts for network play.
                    cc.getDeclaredMethod("processKeyEvent").instrument(new ExprEditor() {
                        @Override public void edit(MethodCall call) throws CannotCompileException {
                            if (!call.getMethodName().equals("showForceExit")) return;
                            call.replace("{ if (this.con instanceof ga2.stage.ArcadeScene) "
                                    + "$_ = \"yes\".equals(ga2.laf.amped2.AmpedPopupWindow.confiemPopup("
                                    + "\"$challenge.confirm.giveup\", this.getKWTManager())); "
                                    + "else $_ = $proceed(); }");
                            hits[0]++;
                        }
                    });
                    if (hits[0] != 1) throw new IllegalStateException("Unexpected Arcade exit handler");
                }
                if (clsName.equals("ga2.client.ui.TutorialExitPanel")) {
                    cc.getDeclaredMethod("setStageConnector").insertAfter(
                            "{ if (exit != null && $1 != null && $1.getStagePanel() instanceof ga2.stage.ui.EventBattleStagePanel) exit.setVisible(false); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.client.ui.TitleScene")) {
                    cc.getDeclaredMethod("start").insertAfter("{ ga2.client.ui.SkinPicker.title(skinedit); }");
                    cc.getConstructor("(ZZ)V").insertAfter(
                            "{ if (cnt != null) ga2.android.TitleArt.install(cnt); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.setting.GameSetting")) {
                    cc.getDeclaredMethod("applyLocalTextOverrides").insertAfter(
                            "{ ga2.android.ThaiText.apply(this.dicts); }");
                    hits[0]++;
                }
                if (clsName.equals("ga2.client.ui.TalkPanel")) {
                    cc.getDeclaredMethod("message").insertBefore("{ $1 = ga2.android.ThaiText.display($1); }");
                    hits[0]++;
                }
                if (clsName.startsWith("ga2.stage.ui.PracticeStagePanel")) {
                    for (CtMethod method : cc.getDeclaredMethods()) {
                        if (!method.getName().equals("setTechName") || !method.getSignature().equals("(Ljava/lang/String;)V")) continue;
                        method.insertBefore("{ $1 = ga2.android.ThaiText.display($1); }");
                        hits[0]++;
                    }
                }
                cc.instrument(new ExprEditor() {
                    @Override
                    public void edit(FieldAccess f) throws CannotCompileException {
                        if (!ui || !f.isReader() || !f.getSignature().equals("Ljava/lang/String;")
                                || !f.getClassName().startsWith("ga2.data.")
                                || !Set.of("name", "desc", "rewardtext").contains(f.getFieldName())
                                || f.getClassName().contains("UserInfo") || f.getClassName().contains("UserData")) return;
                        f.replace("{ $_ = ga2.android.ThaiText.display($proceed()); }");
                        hits[0]++;
                    }

                    @Override
                    public void edit(MethodCall call) throws CannotCompileException {
                        if (!ui) return;
                        if ((clsName.equals("ga2.client.ui.TalkPanel$ChooseDialog")
                                || (clsName.equals("ga2.client.ui.TalkPanel") && call.where().getName().equals("speaker")))
                                && call.getMethodName().equals("setText") && call.getSignature().equals("(Ljava/lang/String;)V")) {
                            call.replace("{ $proceed(ga2.android.ThaiText.display($1)); }");
                            hits[0]++;
                        } else if (call.getClassName().startsWith("ga2.data.")
                                && !call.getClassName().contains("User")
                                && call.getSignature().equals("()Ljava/lang/String;")
                                && Set.of("getName", "getDesc", "getDescription").contains(call.getMethodName())) {
                            call.replace("{ $_ = ga2.android.ThaiText.display($proceed()); }");
                            hits[0]++;
                        }
                    }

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
