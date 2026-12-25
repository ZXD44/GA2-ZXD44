package ga2.client.ui;

import ga2web.WebRuntime;
import kotori.kwt.ImageFigure;
import kotori.kwt.KWTGraphics;

public final class WebLobby extends ImageFigure {
    private static final int GOLD = 0xffcc14ff;
    public void paint(KWTGraphics g) {
        int texture = WebRuntime.posterTexture();
        g.kglSetEnable(3042, false);
        g.kglBindTexture(texture);
        g.kglColor1ui(texture == 0 ? GOLD : -1);
        float left = Math.max(0, 1 - w / h * 9 / 16);
        g.kglBegin(7);
        g.kglT2fV2f(left, 0, 0, 0);
        g.kglT2fV2f(left, 1, 0, h);
        g.kglT2fV2f(1, 1, w, h);
        g.kglT2fV2f(1, 0, w, 0);
        g.kglEnd();
        g.kglBindTexture(0);
    }

}
