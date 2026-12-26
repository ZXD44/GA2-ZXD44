package ga2.client.ui;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.widget.Toast;
import java.io.*;
import java.util.Locale;
import kotori.io.StreamTool;
import ga2.data.PlayerSkinCipherData;
import kotori.kwt.Container;
import kotori.kwt.KWTManager;
import kotori.kwt.event.ActionEvent;
import kotori.kwt.event.TimerEvent;

public final class SkinPicker {
    private static final int REQUEST = 6633;
    private static final int CREATE = 6634;
    private static byte[] export;
    private static volatile Uri incoming;
    private static volatile Container titleButton;
    private static volatile SkinEditScene.TopMenu active;
    private static volatile boolean entering;
    private static volatile Activity host;
    private static SkinEditScene.TopMenu pending;
    private static volatile Runnable result;
    private static volatile int tryonUid;
    private static volatile PlayerSkinCipherData tryonSkin;

    public static void attach(Activity a) { host = a; }
    public static void detach(Activity a) {
        if (host == a) {
            host = null;
            pending = null;
            incoming = null;
            active = null;
            titleButton = null;
            export = null;
            result = null;
            tryonSkin = null;
        }
    }

    public static void view(Intent intent) {
        if (!Intent.ACTION_VIEW.equals(intent.getAction()) || intent.getData() == null
                || !("content".equals(intent.getScheme()) || "file".equals(intent.getScheme()))) return;
        if (pending != null || export != null) {
            message("กรุณารอให้โหลดหรือบันทึกชุดเสร็จก่อน");
            return;
        }
        entering = false;
        incoming = intent.getData();
    }

    public static boolean hasFile() { return incoming != null; }
    public static void title(Container button) { titleButton = button; }
    public static void editor(SkinEditScene.TopMenu menu) {
        titleButton = null;
        active = menu;
    }

    public static void enter(Container button) {
        if (active != null || entering || button == null || !button.isEnabled()
                || !button.isVisible() || button.getKWTManager() == null) return;
        entering = true;
        ActionEvent event = new ActionEvent(33024, 0, "");
        event.setSource(button);
        KWTManager.getEventQueue().postEvent(event);
    }

    private static void message(String text) {
        Activity a = host;
        if (a != null) a.runOnUiThread(() -> Toast.makeText(a, text, Toast.LENGTH_LONG).show());
    }

    public static void save(PlayerSkinCipherData skin, boolean shared) {
        Activity a = host;
        if (a == null) return;
        a.runOnUiThread(() -> {
            if (shared) create(a, skin, true);
            else {
                android.widget.CheckBox allow = new android.widget.CheckBox(a);
                allow.setText("อนุญาตให้คนอื่นแก้ไขชุดนี้");
                new android.app.AlertDialog.Builder(a).setTitle("บันทึกชุด .skin2").setView(allow)
                        .setNegativeButton("ยกเลิก", null)
                        .setPositiveButton("เลือกที่บันทึก", (d, i) -> create(a, skin, allow.isChecked())).show();
            }
        });
    }

    private static void create(Activity a, PlayerSkinCipherData skin, boolean shared) {
        try {
            skin.extraskin(shared);
            export = ga2.client.SkinAutoSave.skinFileBytes(skin);
            a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream")
                    .putExtra(Intent.EXTRA_TITLE, "GetFlix2-" + System.currentTimeMillis() + ".skin2"), CREATE);
        } catch (Exception e) {
            export = null;
            message("สร้างไฟล์ชุดไม่ได้");
        }
    }

    public static void open(SkinEditScene.TopMenu menu) {
        Activity a = host;
        if (a == null) return;
        a.runOnUiThread(() -> {
            if (host != a || pending != null || result != null) return;
            pending = menu;
            if (incoming != null) {
                Uri uri = incoming;
                incoming = null;
                receive(a, REQUEST, Activity.RESULT_OK, new Intent().setData(uri));
                return;
            }
            try {
                a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQUEST);
            } catch (RuntimeException e) {
                pending = null;
                Toast.makeText(a, "เปิดตัวเลือกไฟล์ไม่ได้", Toast.LENGTH_LONG).show();
            }
        });
    }

    public static void receive(Activity a, int request, int status, Intent data) {
        if (request == CREATE && host == a) {
            byte[] bytes = export;
            export = null;
            if (bytes == null || status != Activity.RESULT_OK || data == null || data.getData() == null) return;
            new Thread(() -> {
                try (OutputStream out = a.getContentResolver().openOutputStream(data.getData(), "wt")) {
                    out.write(bytes);
                } catch (Exception e) {
                    message("บันทึกชุดไม่ได้");
                    return;
                }
                message("บันทึกชุดแล้ว");
            }, "SkinExport").start();
            return;
        }
        if (request != REQUEST || host != a || pending == null) return;
        SkinEditScene.TopMenu menu = pending;
        if (status != Activity.RESULT_OK || data == null || data.getData() == null) {
            pending = null;
            return;
        }
        new Thread(() -> {
            Uri uri = data.getData();
            File tmp = null;
            try {
                String name;
                if ("file".equals(uri.getScheme())) {
                    File source = new File(uri.getPath()).getCanonicalFile();
                    String root = android.os.Environment.getExternalStorageDirectory().getCanonicalPath();
                    if (!(source.getPath().startsWith("/mnt/shared/") || source.getPath().startsWith(root + "/"))
                            || !source.isFile()) throw new IOException();
                    name = source.getName();
                    uri = Uri.fromFile(source);
                } else if ("content".equals(uri.getScheme())) try (Cursor c = a.getContentResolver().query(uri,
                        new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (c == null || !c.moveToFirst()) throw new IOException();
                    name = c.getString(0);
                } else throw new IOException();
                if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".skin2")
                        || name.contains("/") || name.contains("\\")) throw new IOException();
                tmp = File.createTempFile("import-", ".skin2", a.getCacheDir());
                try (InputStream in = a.getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[32768];
                    int total = 0;
                    for (int n; (n = in.read(buf)) != -1;) {
                        if ((total += n) > 16 * 1024 * 1024) throw new IOException();
                        out.write(buf, 0, n);
                    }
                }
                validate(tmp);
                File file = tmp;
                result = () -> {
                    try {
                        if (host == a && menu == active && menu.cnt.getKWTManager() != null && menu.cnt.isVisible()) {
                            menu.loadSkinFile(file, name);
                            menu.updateItems();
                        }
                    } finally {
                        file.delete();
                        a.runOnUiThread(() -> { if (pending == menu) pending = null; });
                    }
                };
            } catch (Exception e) {
                if (tmp != null) tmp.delete();
                a.runOnUiThread(() -> {
                    if (pending != menu) return;
                    pending = null;
                    Toast.makeText(a, "เลือกไฟล์ .skin2 ที่อ่านได้ ขนาดไม่เกิน 16 MB", Toast.LENGTH_LONG).show();
                });
            }
        }, "SkinImport").start();
    }

    static void validate(File file) throws IOException {
        // 66334 Externalizer header, optional first reference, then a packed byte array.
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            if (in.readUnsignedShort() != 777) throw new IOException();
            int type = in.readUnsignedByte();
            if (type == 253 && StreamTool.readPackedInt(in) == 0) type = in.readUnsignedByte();
            if (type != 10) throw new IOException();
            int length = StreamTool.readPackedInt(in);
            if (length <= 0 || length > in.available()) throw new IOException();
            byte[] payload = new byte[length];
            in.readFully(payload);
            // The game appends an optional JPEG, its size and the ASCII marker SKIN.
            int tail = in.available();
            if (tail != 0 && (tail < 8 || in.skipBytes(tail - 8) != tail - 8
                    || in.readInt() != tail - 8 || in.readInt() != 0x534b494e)) throw new IOException();
            if (!(kotori.util.KotoriUtil.uncompressUntrusted(payload) instanceof ga2.data.PlayerSkinData))
                throw new IOException();
        }
    }

    public static boolean equip(ga2.stage.StageConnector con, PlayerSkinCipherData skin) {
        if (con == null || skin == null) return false;
        try {
            ga2.client.GetAmped2 app = ga2.client.GetAmped2.getAmped2();
            if (app == null) return false;
            byte[] raw = ga2.client.SkinAutoSave.skinFileBytes(skin);
            Object res = app.command("write_mydata", raw);
            if (res == null) return false;
            app.updateUserData(res);
            if (con != app.getStageConnector()) con.updateUserData(res);
            ga2.data.UserInfo ui = app.getUserInfo();
            if (ui != null && con.getPlayer() != null) {
                con.sendToServer(ga2.stage.event.BasicAmpedEvent.create(con.getPlayer().getID(), 110, ui));
            }
            tryonSkin = null;
            return true;
        } catch (Throwable t) {
            android.util.Log.w("SkinPicker", "equip skin failed, falling back to tryon: " + t);
            return false;
        }
    }

    public static void setTryon(ga2.data.UserInfo ui, PlayerSkinCipherData skin) {
        if (ui != null) { tryonUid = ui.useridhash; tryonSkin = skin; }
    }

    public static void applyTryon(ga2.laf.amped2.CharaPreviewPanel panel, ga2.data.UserInfo ui) {
        PlayerSkinCipherData skin = tryonSkin;
        if (panel == null || ui == null || skin == null || ui.skin != 0 || ui.useridhash != tryonUid) return;
        ga2.data.UserInfo copy = panel.getUserInfo();
        if (copy == null) return;
        copy.body = (short) skin.bodyid();
        copy.face = (short) skin.faceid();
        copy.head = (short) skin.headid();
        copy.deco = (short) skin.decoid();
        panel.setSkin(skin);
    }

    public static short equippedAccessory(SkinEditScene scene) {
        if (scene.set.skineditequipaccsenabled && scene.ui.accs != 0) {
            for (ga2.data.UserItems.Item item : scene.items.getEquipableListEditable(scene.ui, 5, true))
                if (item != null && item.id == scene.ui.accs) return scene.ui.accs;
        }
        return 0;
    }

    public static void dispatch() {
        if (incoming != null) {
            SkinEditScene.TopMenu menu = active;
            if (menu != null && menu.cnt.isVisible() && menu.cnt.getKWTManager() != null) {
                if (!opening) {
                    opening = true;
                    KWTManager.getEventQueue().postEvent(new TimerEvent(e -> menu.openSkin(), 0, null));
                }
            } else enter(titleButton);
        } else opening = false;
        Runnable task = result;
        if (task != null) {
            result = null;
            // Run on KWT EventDispatchThread so modal dialogs inside loadSkinFile do not deadlock GA2-Main.
            KWTManager.getEventQueue().postEvent(new TimerEvent(e -> task.run(), 0, null));
        }
    }
    private static boolean opening;
}
