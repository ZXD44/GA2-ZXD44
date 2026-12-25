package ga2.compat.awt.datatransfer;

public interface ClipboardOwner {
    void lostOwnership(Clipboard clipboard, Transferable contents);
}
