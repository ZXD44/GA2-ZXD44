package ga2.compat.awt;

public class FileDialog extends Dialog {
    public static final int LOAD = 0;
    public static final int SAVE = 1;
    private String directory;
    private String file;

    public FileDialog(Frame parent) { super(parent); }
    public FileDialog(Frame parent, String title) { super(parent, title); }
    public FileDialog(Frame parent, String title, int mode) { super(parent, title, true); }
    public FileDialog(Dialog parent, String title, int mode) { super(parent, title, true); }

    public String getDirectory() { return directory; }
    public void setDirectory(String dir) { this.directory = dir; }
    public String getFile() { return file; }
    public void setFile(String file) { this.file = file; }
    public void setMode(int mode) {}
}
