package ga2.compat.awt;

import java.util.HashMap;

public class RenderingHints extends HashMap<Object, Object> {
    public static abstract class Key {
        private final int privateKey;
        protected Key(int key) { this.privateKey = key; }
        public boolean isCompatibleValue(Object val) { return true; }
        @Override public int hashCode() { return privateKey; }
        @Override public boolean equals(Object o) { return o == this; }
    }

    private static final class SimpleKey extends Key {
        SimpleKey(int k) { super(k); }
    }

    public static final Key KEY_ANTIALIASING = new SimpleKey(1);
    public static final Object VALUE_ANTIALIAS_ON = "ANTIALIAS_ON";
    public static final Object VALUE_ANTIALIAS_OFF = "ANTIALIAS_OFF";
    public static final Object VALUE_ANTIALIAS_DEFAULT = "ANTIALIAS_DEFAULT";

    public static final Key KEY_RENDERING = new SimpleKey(2);
    public static final Object VALUE_RENDER_QUALITY = "RENDER_QUALITY";
    public static final Object VALUE_RENDER_SPEED = "RENDER_SPEED";

    public static final Key KEY_INTERPOLATION = new SimpleKey(3);
    public static final Object VALUE_INTERPOLATION_NEAREST_NEIGHBOR = "NEAREST";
    public static final Object VALUE_INTERPOLATION_BILINEAR = "BILINEAR";
    public static final Object VALUE_INTERPOLATION_BICUBIC = "BICUBIC";

    public static final Key KEY_TEXT_ANTIALIASING = new SimpleKey(4);
    public static final Object VALUE_TEXT_ANTIALIAS_ON = "TEXT_AA_ON";
    public static final Object VALUE_TEXT_ANTIALIAS_OFF = "TEXT_AA_OFF";

    public static final Key KEY_ALPHA_INTERPOLATION = new SimpleKey(5);
    public static final Object VALUE_ALPHA_INTERPOLATION_QUALITY = "ALPHA_QUALITY";

    public static final Key KEY_STROKE_CONTROL = new SimpleKey(6);
    public static final Object VALUE_STROKE_PURE = "STROKE_PURE";

    public RenderingHints(Key key, Object value) { put(key, value); }
}
