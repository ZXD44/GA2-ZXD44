package ga2.compat.imageio;

import ga2.compat.awt.image.BufferedImage;
import ga2.compat.imageio.stream.ImageInputStream;
import java.io.IOException;

public abstract class ImageReader {
    protected Object input;
    public void setInput(Object input) { this.input = input; }
    public void setInput(Object input, boolean seekForwardOnly) { this.input = input; }
    public ImageReadParam getDefaultReadParam() { return new ImageReadParam(); }
    public BufferedImage read(int imageIndex) throws IOException {
        return read(imageIndex, null);
    }
    public BufferedImage read(int imageIndex, ImageReadParam param) throws IOException {
        if (input instanceof ImageInputStream) {
            return ImageIO.readFromStream((ImageInputStream) input);
        }
        return null;
    }
    public void dispose() {}
}
