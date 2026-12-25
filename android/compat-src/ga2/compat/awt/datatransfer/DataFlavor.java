package ga2.compat.awt.datatransfer;

public class DataFlavor {
    public static final DataFlavor stringFlavor = new DataFlavor("text/plain;class=java.lang.String");
    private final String mimeType;
    public DataFlavor(String mimeType) { this.mimeType = mimeType; }
    public String getMimeType() { return mimeType; }
    @Override public boolean equals(Object o) { return (o instanceof DataFlavor) && mimeType.equals(((DataFlavor) o).mimeType); }
    @Override public int hashCode() { return mimeType.hashCode(); }
}
