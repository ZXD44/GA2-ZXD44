// Web port: native-memory GLArray replaced by plain Java arrays.
// The data array is passed straight to JS (GLWeb.n_kglPointer / n_kglDrawIndexed).
package kotori.gfx;

import java.lang.reflect.Array;

public class GLArray {
    public static final Object GL_LOCK = new Object();
    private int version;

    static boolean hasDrawableIndices(Object indices) {
        return indices != null && (!(indices instanceof GLArray) || ((GLArray)indices).isDrawable());
    }

    public boolean isDrawable() { return nativeref != 0; }
    public int getVersion() { return version; }
    public static void reportFailure(String message) { System.err.println("GLArray: " + message); }
    private final int type;
    private final int size;
    private Object data;
    private long nativeref;

    public GLArray(int type, int size, Object data) {
        this.type = type;
        this.size = size;
        this.data = data != null ? cloneArray(data) : allocArray(type, size);
        this.nativeref = 1L;
    }

    public int getType() {
        return this.type;
    }

    public int getSize() {
        return this.size;
    }

    public long getNativeRef() {
        return this.nativeref;
    }

    /** Payload array handed to JS (Float32Array / Int16Array / byte[] ...). */
    public Object getData() {
        return this.data;
    }

    public void unbind(GLGraphics g) {
    }

    public static void arraycopy(GLArray src, int soffs, GLArray dst, int doffs, int len) {
        copyBytes(src.data, soffs, dst.data, doffs, len);
        dst.version++;
    }

    public void getArray(Object v, int soffs, int doffs, int len, GLGraphics g) {
        copyBytes(this.data, soffs, v, doffs, len);
    }

    public void update(Object v, int soffs, int doffs, int len, GLGraphics g) {
        copyBytes(v, soffs, this.data, doffs, len);
        version++;
    }

    public void dispose() {
        this.nativeref = 0L;
    }

    public String toString() {
        return this.getClass() + " size:" + this.size + " ptr:" + this.nativeref;
    }

    // ---- internal ----

    private static Object cloneArray(Object a) {
        int n = Array.getLength(a);
        Object c = Array.newInstance(a.getClass().getComponentType(), n);
        System.arraycopy(a, 0, c, 0, n);
        return c;
    }

    private static Object allocArray(int type, int size) {
        switch (type) {
            case 32884: // GL_VERTEX_ARRAY
            case 32885: // GL_NORMAL_ARRAY
            case 32888: // GL_TEXTURE_COORD_ARRAY
            case 32889: // GL_WEIGHT_ARRAY
                return new float[size / 4];
            case 32886: // GL_COLOR_ARRAY (RGBA bytes)
                return new byte[size];
            case 32887: // GL_INDEX_ARRAY (short indices)
                return new short[size / 2];
            default:
                return new byte[size];
        }
    }

    private static int elemSize(Object a) {
        Class<?> t = a.getClass().getComponentType();
        if (t == byte.class || t == boolean.class) return 1;
        if (t == short.class || t == char.class) return 2;
        if (t == int.class || t == float.class) return 4;
        if (t == long.class || t == double.class) return 8;
        return 4;
    }

    /** Byte-offset copy; fast path when both sides have the same component type. */
    private static void copyBytes(Object src, int srcByteOff, Object dst, int dstByteOff, int lenBytes) {
        if (src == null || dst == null || lenBytes <= 0) return;
        if (src.getClass() == dst.getClass()) {
            int es = elemSize(src);
            System.arraycopy(src, srcByteOff / es, dst, dstByteOff / es, lenBytes / es);
        } else {
            // cross-type: element-wise element size 4 assumed (rare in practice)
            int n = lenBytes / 4;
            for (int i = 0; i < n; i++) {
                Array.set(dst, dstByteOff / 4 + i, Array.get(src, srcByteOff / 4 + i));
            }
        }
    }

    static final synchronized void compact(boolean b) {
    }
}
