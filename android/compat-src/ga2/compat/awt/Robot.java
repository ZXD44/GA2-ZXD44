package ga2.compat.awt;

import ga2.compat.awt.image.BufferedImage;

public class Robot {
    public Robot() throws AWTException {}
    public Color getPixelColor(int x, int y) { return Color.BLACK; }
    public BufferedImage createScreenCapture(Rectangle screenRect) {
        return new BufferedImage(Math.max(1, screenRect.width), Math.max(1, screenRect.height), BufferedImage.TYPE_INT_ARGB);
    }
}
