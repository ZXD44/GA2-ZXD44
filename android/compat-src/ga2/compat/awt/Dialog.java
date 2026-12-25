package ga2.compat.awt;

public class Dialog extends Window {
    protected String title = "";
    protected boolean modal;
    public Dialog() {}
    public Dialog(Frame owner) { super(owner); }
    public Dialog(Frame owner, String title) { super(owner); this.title = title; }
    public Dialog(Frame owner, String title, boolean modal) { super(owner); this.title = title; this.modal = modal; }
    public Dialog(Dialog owner, String title, boolean modal) { super(owner); this.title = title; this.modal = modal; }
    public void setTitle(String title) { this.title = title; }
    public String getTitle() { return title; }
    public void setModal(boolean modal) { this.modal = modal; }
    public void setResizable(boolean resizable) {}
    public void setUndecorated(boolean undecorated) {}
}
