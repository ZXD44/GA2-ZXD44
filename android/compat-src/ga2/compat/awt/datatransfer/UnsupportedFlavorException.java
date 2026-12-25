package ga2.compat.awt.datatransfer;

public class UnsupportedFlavorException extends Exception {
    public UnsupportedFlavorException(DataFlavor flavor) {
        super(flavor != null ? flavor.getMimeType() : "unsupported");
    }
}
