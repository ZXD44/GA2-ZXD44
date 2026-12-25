package ga2.compat.swing;

import ga2.compat.awt.Color;
import ga2.compat.swing.border.Border;
import ga2.compat.swing.border.TitledBorder;

public final class BorderFactory {
    private BorderFactory() {}
    public static Border createEmptyBorder(int t, int l, int b, int r) { return new Border() {}; }
    public static Border createLineBorder(Color color) { return new Border() {}; }
    public static TitledBorder createTitledBorder(String title) { return new TitledBorder(title); }
}
