package ga2.compat.awt.image;

public class DataBufferUShort extends DataBuffer {
    private final short[] data;

    public DataBufferUShort(int size) { super(TYPE_USHORT, size); this.data = new short[size]; }
    public DataBufferUShort(short[] data, int size) { super(TYPE_USHORT, size); this.data = data; }
    public short[] getData() { return data; }
    public int getElem(int i) { return data[i] & 0xFFFF; }
    public void setElem(int i, int val) { data[i] = (short) val; }
}
