package ga2.compat.awt;

import ga2.compat.awt.image.ImageObserver;

public abstract class Graphics {
    public abstract Graphics create();
    public abstract void dispose();
    public abstract void translate(int x, int y);
    public abstract Color getColor();
    public abstract void setColor(Color c);
    public abstract Font getFont();
    public abstract void setFont(Font font);
    public FontMetrics getFontMetrics() { return new FontMetrics(getFont()); }
    public FontMetrics getFontMetrics(Font f) { return new FontMetrics(f); }
    public abstract Rectangle getClipBounds();
    public abstract Shape getClip();
    public abstract void setClip(int x, int y, int width, int height);
    public abstract void setClip(Shape clip);
    public abstract void clipRect(int x, int y, int width, int height);
    public abstract void clearRect(int x, int y, int width, int height);
    public abstract void fillRect(int x, int y, int width, int height);
    public abstract void drawRect(int x, int y, int width, int height);
    public abstract void fillRoundRect(int x, int y, int width, int height, int arcW, int arcH);
    public abstract void drawRoundRect(int x, int y, int width, int height, int arcW, int arcH);
    public abstract void fillOval(int x, int y, int width, int height);
    public abstract void drawOval(int x, int y, int width, int height);
    public abstract void drawLine(int x1, int y1, int x2, int y2);
    public abstract void fillPolygon(int[] xPoints, int[] yPoints, int nPoints);
    public abstract void drawPolygon(int[] xPoints, int[] yPoints, int nPoints);
    public abstract void drawString(String str, int x, int y);
    public abstract boolean drawImage(Image img, int x, int y, ImageObserver observer);
    public abstract boolean drawImage(Image img, int x, int y, int width, int height, ImageObserver observer);
    public abstract boolean drawImage(Image img, int x, int y, Color bgcolor, ImageObserver observer);
    public abstract boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, ImageObserver observer);
    public abstract void setPaintMode();
    public abstract void setXORMode(Color c1);
}
