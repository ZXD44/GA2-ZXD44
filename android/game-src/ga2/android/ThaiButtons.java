package ga2.android;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;
import kotori.gfx.img.ArrayGLImage;
import kotori.gfx.img.CLUGLImage;
import kotori.io.Resource;

/** Render Thai captions at texture upload, retaining the original UVs, icons and hit areas. */
public final class ThaiButtons {
    private static final Map<String, String> labels = new HashMap<>();
    private ThaiButtons() {}

    static {
        add("", "title_login=เข้าเกม|title_skinedit=แก้สกิน|new_account=สมัคร|arcademode=อาร์เคด"
                + "|help_mail=เมล|help_move=ย้ายที่|myroom_enterlv0=ทุกคน|myroom_enterlv1=เพื่อน|myroom_enterlv2=ปิด"
                + "|yes=ใช่|no=ไม่|chat_send=ส่ง|next=ถัดไป");
        add("", "btn_setting2=ตั้งค่า|arcade_message=เล่นคนเดียวเลย!|arcade_easy=ง่าย|arcade_normal=ปกติ"
                + "|arcade_hard=ยาก|help_setting=ตั้งค่า|help_settingmyroom=ตั้งห้อง|help_settingstadiumm=กติกา"
                + "|help_help=ช่วยเหลือ|help_calendar=ปฏิทิน|help_chara=ตัวละคร|help_duel=ดวล"
                + "|help_guild=กิลด์|help_ranking=อันดับ|help_shop=ร้านค้า|help_myroom=ห้องฉัน"
                + "|help_skinedit=แก้สกิน|help_marketbuy=ซื้อ|help_marketsell=ขาย|help_ready=พร้อม");
        add("shop_ct", "1=สไตล์|2=ประดับ|3=อาวุธ|4=แฟชั่น|5=ห้องฉัน|6=อื่น ๆ|7=โซน VIP|11=วัสดุ|12=ชุดไอเทม|s=สกิน");
        add("tab_playerlist_", "area=พื้นที่|ch=ช่อง|friend=เพื่อน|guild=กิลด์|party=ปาร์ตี้");
        add("btn_", "action1=ท่า 1|action2=ท่า 2|action3=ท่า 3|addcart=ใส่รถเข็น|automatchcancel=ยกเลิก"
                + "|back=กลับ|booking=จองห้อง|bookingcancel=ยกเลิก|buy=ซื้อ|cancel=ยกเลิก|charge=เติม"
                + "|clearcart=ล้างรถเข็น|close=ปิด|duelcancel=ยกเลิก|duelentry=เข้าร่วม|eplist=บันทึกเกม"
                + "|gotitle=หน้าหลัก|lrefresh=รีเฟรช|makeroom=สร้างห้อง|myroomchange=เปลี่ยนห้อง"
                + "|myroomclear=เก็บของ|newthread=ตั้งกระทู้|ok=ตกลง|oneplay=ฝึกคนเดียว|open=ตกลง"
                + "|potential_close=ผนึก|potential_open=ปลุกพลัง|potential_pwup=เสริมพลัง|present=ตกลง"
                + "|quickjoin=เริ่มเร็ว|quitgame=ออกเกม|rec=บันทึกเกม|sell=ขาย|sendmail=ส่งจดหมาย"
                + "|setting=ตั้งค่า|sfexit=ออก|skinopen=เปิด|skinsave=บันทึก|terms=ซื้อ|tutorial_look=ดูทั้งหมด"
                + "|tutorial_next=ถัดไป|viewer=ชม|web=เว็บไซต์|write=เขียน");
        add("placebannername_", "boss_m=สำนักงานนายพล|dojo_m=โรงฝึก|downtown_s=ใจกลางเมือง"
                + "|guildroom_m=ห้องกิลด์|hihills_s=เกรตเอเวียน|labo_m=แล็บอนาคต|market_l=ตลาดไพรม์"
                + "|matsuri_s=เทศกาล|megaforce_l=ฐานเมกะฟอร์ซ|myroom_m=ห้องของฉัน|shrine_m=ศาลเจ้าโมรา"
                + "|square_m=ลานสปิน|stadium_l=สนาม GAT|unitedfight_m=แนวร่วม|valshark_m=ฐานวาลชาร์ก");
        add("equip_", "accs=ประดับ|body=ลำตัว|deco=ตกแต่ง|emo=ท่าทาง|event=กิจกรรม|face=หน้า"
                + "|furniture=ของแต่ง|head=หัว|material=วัสดุ|rank=ฉายา|rank_s=ฉายา|skin=สกิน"
                + "|skill1=สกิล 1|skill2=สกิล 2|skill3=สกิล 3|style=สไตล์|voice=เสียง|weapon=อาวุธ");
    }

    private static void add(String prefix, String entries) {
        for (String entry : entries.split("[|]")) {
            int i = entry.indexOf('=');
            labels.put(prefix + entry.substring(0, i) + ".agi", entry.substring(i + 1));
        }
    }

    public static Object caption(Resource resource, Object original) {
        if (!(original instanceof CLUGLImage image)) return original;
        String name = resource.getName();
        String text = labels.get(name);
        if (text == null || !resource.getPath().contains("/kwtamped2/")) return original;
        int w = image.getWidth(), h = image.getHeight();
        ArrayGLImage result = image.toArrayGLImage();
        int[] rgba = (int[]) result.getPixels();
        boolean equip = name.startsWith("equip_");
        boolean place = name.startsWith("placebannername_");
        boolean bubble = name.equals("arcade_message.agi");
        boolean difficulty = name.startsWith("arcade_") && !bubble;
        boolean outlined = difficulty || bubble || place || name.equals("title_login.agi") || name.equals("new_account.agi")
                || name.startsWith("help_") || name.equals("arcademode.agi");
        int left = switch (name) {
            case "yes.agi", "no.agi", "chat_send.agi", "next.agi", "btn_ok.agi", "btn_open.agi",
                    "btn_present.agi", "btn_setting.agi" -> 16;
            case "btn_close.agi", "btn_eplist.agi", "btn_rec.agi", "btn_back.agi" -> 19;
            case "btn_buy.agi", "btn_terms.agi", "btn_sell.agi", "btn_oneplay.agi",
                    "btn_quickjoin.agi", "btn_tutorial_next.agi", "btn_sfexit.agi" -> 35;
            case "btn_booking.agi" -> 51;
            case "btn_makeroom.agi" -> 28;
            case "btn_bookingcancel.agi", "btn_cancel.agi", "btn_myroomchange.agi", "btn_skinopen.agi",
                    "btn_skinsave.agi", "btn_web.agi", "btn_sendmail.agi", "btn_newthread.agi",
                    "btn_write.agi", "btn_myroomclear.agi", "btn_tutorial_look.agi", "btn_addcart.agi" -> 26;
            case "btn_lrefresh.agi", "btn_charge.agi", "btn_automatchcancel.agi", "btn_duelcancel.agi",
                    "btn_potential_close.agi", "btn_potential_open.agi", "btn_potential_pwup.agi",
                    "btn_viewer.agi" -> 22;
            case "btn_duelentry.agi" -> 46;
            default -> 0;
        };
        if (name.startsWith("shop_ct")) left = 37;
        if (name.startsWith("tab_playerlist_")) left = 22;
        // Place banners keep their icon on the left third; a caption starting at 0 collides with it.
        if (place) left = w * 3 / 10;
        int band = equip || name.equals("btn_setting2.agi") ? Math.min(17, h) : h;
        int ink = name.equals("help_move.agi") ? 0xff467800 :
                name.equals("help_mail.agi") ? 0xffc54a00 : Color.BLACK;
        Bitmap bitmap = Bitmap.createBitmap(w, band, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        if (equip) {
            int bg = rgba[2 * w + 2];
            canvas.drawColor(Integer.rotateRight(bg, 8));
        }
        if (bubble) canvas.drawColor(0xffff9900);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(Math.min(band, place ? 16 : difficulty ? 64 : bubble ? 36 : 26));
        Rect bounds = new Rect();
        paint.getTextBounds(text, 0, text.length(), bounds);
        int pad = bubble ? 14 : outlined ? 3 : 1;
        float scale = Math.min((float)(w - left - 2 * pad) / Math.max(1, bounds.width()),
                (float)(band - 2 * pad) / Math.max(1, bounds.height()));
        paint.setTextSize(paint.getTextSize() * Math.min(1, scale));
        paint.getTextBounds(text, 0, text.length(), bounds);
        float x = (w + left) * .5f - bounds.exactCenterX();
        float y = band * .5f - bounds.exactCenterY();
        if (place) y -= 4;
        if (bubble) y -= 9;
        if (outlined) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(3);
            paint.setColor(ink);
            canvas.drawText(text, x, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawText(text, x, y, paint);
        int[] row = new int[w];
        for (int r = 0; r < band; r++) {
            bitmap.getPixels(row, 0, w, 0, band - r - 1, w, 1);
            for (int c = left; c < w; c++) {
                if (bubble && (c < 10 || c >= w - 10 || r < 25 || r > h - 10)) continue;
                int pixel = row[c];
                rgba[r * w + c] = Integer.rotateLeft(pixel, 8);
            }
        }
        bitmap.recycle();
        return result;
    }
}
