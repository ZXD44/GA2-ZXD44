package ga2.compat.awt.image;

public abstract class DataBuffer {
    public static final int TYPE_BYTE = 0;
    public static final int TYPE_USHORT = 1;
    public static final int TYPE_SHORT = 2;
    public static final int TYPE_INT = 3;
    public static final int TYPE_FLOAT = 4;
    public static final int TYPE_DOUBLE = 5;

    protected final int dataType;
    protected final int size;

    protected DataBuffer(int dataType, int size) {
        this.dataType = dataType;
        this.size = size;
    }

    public int getDataType() { return dataType; }
    public int getSize() { return size; }
    public abstract int getElem(int i);
    public abstract void setElem(int i, int val);
}
