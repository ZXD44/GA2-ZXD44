package ga2.compat.awt.image;

public class DataBufferByte extends DataBuffer {
    private final byte[] data;

    public DataBufferByte(int size) { super(TYPE_BYTE, size); this.data = new byte[size]; }
    public DataBufferByte(byte[] data, int size) { super(TYPE_BYTE, size); this.data = data; }
    public byte[] getData() { return data; }
    public int getElem(int i) { return data[i] & 0xFF; }
    public void setElem(int i, int val) { data[i] = (byte) val; }
}
