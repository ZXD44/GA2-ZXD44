package ga2.compat.awt;

import ga2.compat.awt.event.KeyEvent;
import ga2.compat.awt.event.MouseListener;
import ga2.compat.awt.event.MouseMotionListener;
import ga2.compat.awt.image.ImageObserver;

public class Component implements ImageObserver {
    protected int x, y, width, height;
    protected boolean visible = true;
    protected boolean enabled = true;
    protected Color background = Color.BLACK;
    protected Color foreground = Color.WHITE;
    protected Font font = new Font("SansSerif", Font.PLAIN, 12);
    protected Cursor cursor = Cursor.getDefaultCursor();
    protected Container parent;

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Dimension getSize() { return new Dimension(width, height); }
    public void setSize(int w, int h) { this.width = w; this.height = h; }
    public void setSize(Dimension d) { if (d != null) setSize(d.width, d.height); }
    public void setBounds(int x, int y, int w, int h) { this.x = x; this.y = y; this.width = w; this.height = h; }
    public void setBounds(Rectangle r) { if (r != null) setBounds(r.x, r.y, r.width, r.height); }
    public Rectangle getBounds() { return new Rectangle(x, y, width, height); }
    public void setLocation(int x, int y) { this.x = x; this.y = y; }
    public Point getLocation() { return new Point(x, y); }
    public Point getLocationOnScreen() { return new Point(x, y); }
    public Dimension getPreferredSize() { return new Dimension(width, height); }
    public void setPreferredSize(Dimension d) { if (d != null) setSize(d); }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean v) { this.visible = v; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean e) { this.enabled = e; }
    public Color getBackground() { return background; }
    public void setBackground(Color c) { if (c != null) this.background = c; }
    public Color getForeground() { return foreground; }
    public void setForeground(Color c) { if (c != null) this.foreground = c; }
    public Font getFont() { return font; }
    public void setFont(Font f) { if (f != null) this.font = f; }
    public void setCursor(Cursor c) { if (c != null) this.cursor = c; }
    public Container getParent() { return parent; }
    public void repaint() {}
    public void repaint(int x, int y, int w, int h) {}
    public void revalidate() {}
    public void requestFocus() {}
    public void setFocusable(boolean f) {}
    public void paint(Graphics g) {}
    public void update(Graphics g) { paint(g); }
    public void addMouseListener(MouseListener l) {}
    public void removeMouseListener(MouseListener l) {}
    public void addMouseMotionListener(MouseMotionListener l) {}
    public void removeMouseMotionListener(MouseMotionListener l) {}
    public void addKeyListener(Object l) {}
    public void removeKeyListener(Object l) {}
    public Graphics getGraphics() { return null; }
    public void setToolTipText(String s) {}
    public boolean imageUpdate(Image img, int infoflags, int x, int y, int width, int height) { return false; }
    protected void processKeyEvent(KeyEvent e) {}
}
