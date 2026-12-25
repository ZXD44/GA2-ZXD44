package ga2.compat.awt.image;

public interface RenderedImage {
    int getWidth();
    int getHeight();
    ColorModel getColorModel();
    Raster getData();
}
