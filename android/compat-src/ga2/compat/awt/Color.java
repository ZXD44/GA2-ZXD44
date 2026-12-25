package ga2.compat.awt;

public class Color implements Paint {
    public static final Color white = new Color(255, 255, 255);
    public static final Color WHITE = white;
    public static final Color lightGray = new Color(192, 192, 192);
    public static final Color LIGHT_GRAY = lightGray;
    public static final Color gray = new Color(128, 128, 128);
    public static final Color GRAY = gray;
    public static final Color darkGray = new Color(64, 64, 64);
    public static final Color DARK_GRAY = darkGray;
    public static final Color black = new Color(0, 0, 0);
    public static final Color BLACK = black;
    public static final Color red = new Color(255, 0, 0);
    public static final Color RED = red;
    public static final Color pink = new Color(255, 175, 175);
    public static final Color PINK = pink;
    public static final Color orange = new Color(255, 200, 0);
    public static final Color ORANGE = orange;
    public static final Color yellow = new Color(255, 255, 0);
    public static final Color YELLOW = yellow;
    public static final Color green = new Color(0, 255, 0);
    public static final Color GREEN = green;
    public static final Color magenta = new Color(255, 0, 255);
    public static final Color MAGENTA = magenta;
    public static final Color cyan = new Color(0, 255, 255);
    public static final Color CYAN = cyan;
    public static final Color blue = new Color(0, 0, 255);
    public static final Color BLUE = blue;

    private final int value;

    public Color(int rgb) {
        this.value = 0xFF000000 | rgb;
    }

    public Color(int rgba, boolean hasalpha) {
        this.value = hasalpha ? rgba : (0xFF000000 | rgba);
    }

    public Color(int r, int g, int b) {
        this(r, g, b, 255);
    }

    public Color(int r, int g, int b, int a) {
        this.value = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public Color(float r, float g, float b) {
        this(clamp(r), clamp(g), clamp(b), 255);
    }

    public Color(float r, float g, float b, float a) {
        this(clamp(r), clamp(g), clamp(b), clamp(a));
    }

    private static int clamp(float v) {
        int i = Math.round(v * 255f);
        return i < 0 ? 0 : Math.min(255, i);
    }

    public int getRGB() { return value; }
    public int getAlpha() { return (value >>> 24) & 0xFF; }
    public int getRed() { return (value >> 16) & 0xFF; }
    public int getGreen() { return (value >> 8) & 0xFF; }
    public int getBlue() { return value & 0xFF; }

    public Color brighter() {
        return new Color(Math.min(255, (int) (getRed() / 0.7f)),
                Math.min(255, (int) (getGreen() / 0.7f)),
                Math.min(255, (int) (getBlue() / 0.7f)), getAlpha());
    }

    public Color darker() {
        return new Color(Math.max(0, (int) (getRed() * 0.7f)),
                Math.max(0, (int) (getGreen() * 0.7f)),
                Math.max(0, (int) (getBlue() * 0.7f)), getAlpha());
    }

    @Override
    public int hashCode() { return value; }

    @Override
    public boolean equals(Object o) { return (o instanceof Color) && ((Color) o).value == value; }

    @Override
    public String toString() {
        return "Color[r=" + getRed() + ",g=" + getGreen() + ",b=" + getBlue() + ",a=" + getAlpha() + "]";
    }
}
