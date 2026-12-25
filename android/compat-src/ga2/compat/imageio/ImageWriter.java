package ga2.compat.imageio;

import ga2.compat.awt.image.RenderedImage;
import ga2.compat.imageio.metadata.IIOMetadata;
import ga2.compat.imageio.stream.ImageOutputStream;
import java.io.IOException;

public abstract class ImageWriter {
    protected Object output;
    protected final String format;

    protected ImageWriter(String format) { this.format = format; }
    public void setOutput(Object output) { this.output = output; }
    public ImageWriteParam getDefaultWriteParam() { return new ImageWriteParam(); }
    public void write(IIOMetadata streamMetadata, IIOImage image, ImageWriteParam param) throws IOException {
        if (image != null && output instanceof ImageOutputStream) {
            ImageIO.writeToStream(image.getRenderedImage(), format, (ImageOutputStream) output);
        }
    }
    public void write(RenderedImage image) throws IOException {
        write(null, new IIOImage(image, null, null), null);
    }
    public void dispose() {}
}
