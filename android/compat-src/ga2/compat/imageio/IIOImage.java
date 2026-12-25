package ga2.compat.imageio;

import ga2.compat.awt.image.RenderedImage;
import ga2.compat.imageio.metadata.IIOMetadata;

public class IIOImage {
    private final RenderedImage image;
    public IIOImage(RenderedImage image, Object thumbnails, IIOMetadata metadata) {
        this.image = image;
    }
    public RenderedImage getRenderedImage() { return image; }
}
