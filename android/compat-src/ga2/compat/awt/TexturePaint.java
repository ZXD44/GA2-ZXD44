package ga2.compat.awt;

import ga2.compat.awt.geom.Rectangle2D;
import ga2.compat.awt.image.BufferedImage;

public class TexturePaint implements Paint {
    public final BufferedImage image;
    public final Rectangle2D anchor;

    public TexturePaint(BufferedImage image, Rectangle2D anchor) {
        this.image = image;
        this.anchor = anchor;
    }

    public BufferedImage getImage() { return image; }
    public Rectangle2D getAnchorRect() { return anchor; }
}
