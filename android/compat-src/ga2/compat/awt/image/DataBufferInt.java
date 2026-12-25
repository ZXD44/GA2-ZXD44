package ga2.compat.awt.image;

public class DataBufferInt extends DataBuffer {
    private final int[] data;

    public DataBufferInt(int size) { super(TYPE_INT, size); this.data = new int[size]; }
    public DataBufferInt(int[] data, int size) { super(TYPE_INT, size); this.data = data; }
    public int[] getData() { return data; }
    public int getElem(int i) { return data[i]; }
    public void setElem(int i, int val) { data[i] = val; }
}
