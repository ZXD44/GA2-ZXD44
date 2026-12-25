import javassist.*;
import javassist.expr.*;
import java.io.*;

public class GetFlixNetwork {
    // This bundled Javassist predates NestMembers. Preserve the original constant pool indices.
    private static void emit(CtClass type, String root) throws Exception {
        File file = new File(root, type.getName().replace('.', '/') + ".class");
        file.getParentFile().mkdirs();
        try (var out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            type.getClassFile().write(out);
        }
    }

    public static void main(String[] args) throws Exception {
        ClassPool pool = ClassPool.getDefault();
        pool.appendClassPath(args[0]);
        pool.appendClassPath(args[1]);
        CtClass resource = pool.get("kotori.io.Resource");
        resource.getDeclaredMethod("fromClass").setBody("""
            { return new kotori.io.JarSource(new java.io.File("/app/game/classes_getflix2_17.jar")).getRoot().getResource($2); }
            """);
        emit(resource, args[1]);
        // Hide legacy My Room orange top bar; replaced by the modern Web HUD bar.
        CtClass myroom = pool.get("ga2.stage.ui.MyRoomStagePanel");
        String hideMyRoomBar = """
            {
                if (this.menucnt != null && this.menucnt.isVisible()) this.menucnt.setVisible(false);
                kotori.kwt.Component intro = ga2.stage.ui.MyRoomStagePanel.findNamedComponent("intro", this);
                if (intro != null && intro.isVisible()) intro.setVisible(false);
                if (this.toppanel != null) {
                    kotori.kwt.Component tm = ga2.client.ui.TopPanel.findNamedComponent("topmenu", this.toppanel);
                    if (tm != null && tm.isVisible()) tm.setVisible(false);
                    kotori.kwt.Component mm = ga2.client.ui.TopPanel.findNamedComponent("mailmenu", this.toppanel);
                    if (mm != null && mm.isVisible()) mm.setVisible(false);
                }
            }""";
        myroom.getConstructors()[0].insertAfter(hideMyRoomBar);
        myroom.getDeclaredMethod("updateFrame").insertAfter(hideMyRoomBar);
        emit(myroom, args[1]);
        // Hide legacy bottom white chat bar; replaced by Floating Chat & Emote Dock.
        CtClass top = pool.get("ga2.client.ui.TopPanel");
        top.getDeclaredMethod("updateFrame").insertAfter("""
            {
                kotori.kwt.Component cb = ga2.client.ui.TopPanel.findNamedComponent("chatboard", this);
                if (cb != null && cb.isVisible()) cb.setVisible(false);
                if (this.helpmenu != null && this.helpmenu.isVisible()) this.helpmenu.setVisible(false);
                kotori.kwt.Component cp = ga2.client.ui.TopPanel.findNamedComponent("chatpop", this);
                if (cp != null && cp.isVisible()) cp.setVisible(false);
            }""");
        emit(top, args[1]);
        CtClass chat = pool.get("ga2.client.ui.TopPanel$ChatHandler");
        chat.getDeclaredMethod("receiveChat", new CtClass[]{pool.get("ga2.data.net.ChatMessage"), CtClass.booleanType}).insertBefore("""
            {
                if ($1 != null && $1.msg != null && !$1.msg.isEmpty()) {
                    ga2.data.UserInfo u = this.getUserInfo($1.speaker);
                    ga2.client.WebClient.chatReceived(u != null ? u.name : "", $1.msg);
                }
            }""");
        emit(chat, args[1]);
        // The two visitor fields are too narrow for the guild member-count suffix.
        CtClass intro = pool.get("ga2.stage.ui.MyRoomStagePanel$Intro");
        intro.getDeclaredMethod("updateVisitors").instrument(new ExprEditor() {
            public void edit(MethodCall call) throws CannotCompileException {
                if (call.getClassName().equals("java.lang.String") && call.getMethodName().equals("format"))
                    call.replace("{ $_ = java.lang.String.valueOf($2[0]); }");
            }
        });
        emit(intro, args[1]);
        CtClass movie = pool.get("kotori.app.VecMovie");
        movie.getDeclaredMethod("drawToTexture").setBody("""
            {
                if (rootclip != null && w > 0 && h > 0)
                    kotori.gfx.MovieTexture.upload(renderFrame(rootclip.getCurrentFrame()), $1, $2, $3);
            }""");
        emit(movie, args[1]);
        // CheerpJ has no native lcms. Decode to the same bottom-up RGB buffer in the browser.
        CtClass jpeg = pool.get("kotori.gfx.img.JpegGLImage");
        jpeg.getDeclaredMethod("toArrayGLImage").setBody("""
            {
                kotori.gfx.img.ArrayGLImage image = new kotori.gfx.img.ArrayGLImage(width, height, 6407, 5121);
                kotori.gfx.MovieTexture.decodeJpeg(data, width, height, (byte[])image.getPixels());
                return image;
            }""");
        emit(jpeg, args[1]);
        CtClass bgm = pool.get("ga2.client.BGMManager");
        bgm.instrument(new ExprEditor() {
            public void edit(NewExpr call) throws CannotCompileException {
                if (call.getSignature().equals("(Ljava/lang/String;)V") &&
                    (call.getClassName().equals("java.io.File") || call.getClassName().equals("java.io.FileInputStream")))
                    call.replace("{ $_ = $proceed(\"/app/game/\" + $1); }");
            }
        });
        emit(bgm, args[1]);
        // A standalone character preview passes no MotionData.Parts and uses the model itself.
        CtClass stageData = pool.get("ga2.data.AmpedStageData");
        stageData.getDeclaredMethod("getCollisionModel").insertBefore("{ if ($1 == null) return null; }");
        emit(stageData, args[1]);
        CtClass tcp = pool.get("kotori.net.TCPConnection");
        tcp.getDeclaredMethod("connect").setBody("""
            {
                if (connected) return;
                if (kotori.net.LocalTransport.connectGuest(this)) { connected = true; return; }
                kotori.net.TCPConnection peer = kotori.net.LocalTransport.connect(this);
                connected = true;
                peer.connected = true;
                kotori.net.LocalTransport.accept(peer);
            }""");
        tcp.getDeclaredMethod("lanconnecttest").setBody("{ connect(); }");
        tcp.getDeclaredMethod("getLocalSocketAddress").setBody("{ return kotori.net.LocalTransport.localAddress(this); }");
        tcp.getDeclaredMethod("getRemoteSocketAddress").setBody("{ return connected ? addr : null; }");
        // Preserve the original framing, sequence counters and NetCrypto on both ends.
        CtMethod write = tcp.getDeclaredMethod("write", new CtClass[]{CtClass.intType, pool.get("java.lang.Object")});
        write.instrument(new ExprEditor() {
            public void edit(MethodCall call) throws CannotCompileException {
                if (call.getClassName().equals("java.nio.channels.SocketChannel") && call.getMethodName().equals("write"))
                    call.replace("{ $_ = kotori.net.LocalTransport.send(this, $1); }");
            }
        });
        var code = write.getMethodInfo().getCodeAttribute().iterator();
        // The first guard in write(int,Object) checks sockchannel != null. Check connected instead.
        var cp = write.getMethodInfo().getConstPool();
        while (code.hasNext()) {
            int pos = code.next();
            if (code.byteAt(pos) != javassist.bytecode.Opcode.GETFIELD ||
                !cp.getFieldrefName(code.u16bitAt(pos + 1)).equals("sockchannel")) continue;
            if (code.byteAt(pos + 3) != javassist.bytecode.Opcode.IFNONNULL) throw new IllegalStateException("Unexpected TCP guard");
            code.write16bit(cp.addFieldrefInfo(cp.getThisClassInfo(), "connected", "Z"), pos + 1);
            code.writeByte(javassist.bytecode.Opcode.IFNE, pos + 3);
            break;
        }
        for (String name : new String[]{"close", "closeInternal"})
            tcp.getDeclaredMethod(name).insertBefore("{ kotori.net.LocalTransport.disconnect(this); }");
        tcp.getDeclaredMethod("read", new CtClass[]{CtClass.intType})
            .insertBefore("{ if ($1 > 0 && $1 < 60000) $1 = 60000; }");
        emit(tcp, args[1]);
        CtClass server = pool.get("kotori.net.TCPConnectionServer");
        server.getDeclaredMethod("bind").setBody("{ kotori.net.LocalTransport.bind(this, $1); }");
        server.getDeclaredMethod("close").setBody("{ kotori.net.LocalTransport.closeServer(this); }");
        emit(server, args[1]);
        CtClass remote = pool.get("ga2.stage.StageConnector$Remote");
        for (CtMethod m : remote.getDeclaredMethods()) {
            if (!m.getName().equals("login")) continue;
            m.instrument(new ExprEditor() {
                public void edit(FieldAccess f) throws CannotCompileException {
                    if (f.isWriter() && f.getFieldName().equals("setuptimeout"))
                        f.replace("{ $proceed($1 == 0L ? 0L : $1 + 52000L); }");
                }
            });
        }
        remote.getDeclaredMethod("checkReceiveTime")
            .insertBefore("{ if (getGameState() < 2 || getStagePanel() == null || kotori.util.Clock.time() - lastrecvtime < 180000) return; }");
        emit(remote, args[1]);
        CtClass titleScene = pool.get("ga2.client.ui.TitleScene");
        for (CtMethod m : titleScene.getDeclaredMethods()) {
            if (m.getName().equals("start")) m.setBody("{ ga2.client.WebClient.returnToWebLogin(); }");
        }
        emit(titleScene, args[1]);
    }
}
