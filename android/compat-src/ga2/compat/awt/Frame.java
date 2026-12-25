package ga2.compat.awt;

public class Frame extends Window {
    protected String title = "";
    public Frame() {}
    public Frame(String title) { this.title = title; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public void setResizable(boolean resizable) {}
    public void setUndecorated(boolean undecorated) {}
    public void setIconImage(Image image) {}
    public void setExtendedState(int state) {}
    public static final int MAXIMIZED_BOTH = 6;
    public static final int NORMAL = 0;
}
