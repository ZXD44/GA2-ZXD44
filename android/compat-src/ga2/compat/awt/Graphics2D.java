package ga2.compat.awt;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import ga2.compat.awt.geom.AffineTransform;
import ga2.compat.awt.geom.GeneralPath;
import ga2.compat.awt.geom.Line2D;
import ga2.compat.awt.geom.Rectangle2D;
import ga2.compat.awt.geom.RoundRectangle2D;
import ga2.compat.awt.image.BufferedImage;
import ga2.compat.awt.image.ImageObserver;
import java.util.Map;

public class Graphics2D extends Graphics {
    private final Canvas canvas;
    private final android.graphics.Paint paint;
    private Color color = Color.BLACK;
    private ga2.compat.awt.Paint awtPaint = Color.BLACK;
    private Font font = new Font("SansSerif", Font.PLAIN, 12);
    private Stroke stroke = new BasicStroke();
    private Composite composite = AlphaComposite.SrcOver;
    private AffineTransform transform = new AffineTransform();

    private final BufferedImage owner;

    private Canvas drawingCanvas() {
        if (owner != null) owner.beforeDraw();
        return canvas;
    }

    public Graphics2D(Canvas canvas) { this(canvas, null); }

    public Graphics2D(Canvas canvas, BufferedImage owner) {
        this.owner = owner;
        this.canvas = canvas;
        this.paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        applyColor();
        applyFont();
    }

    private void applyColor() {
        paint.setShader(null);
        int argb = color != null ? color.getRGB() : 0xFF000000;
        if (composite instanceof AlphaComposite) {
            AlphaComposite ac = (AlphaComposite) composite;
            int a = Math.round(((argb >>> 24) & 0xFF) * ac.getAlpha());
            argb = (a << 24) | (argb & 0x00FFFFFF);
            paint.setXfermode(new PorterDuffXfermode(toPorterDuff(ac.getRule())));
        } else {
            paint.setXfermode(null);
        }
        paint.setColor(argb);
    }

    private static PorterDuff.Mode toPorterDuff(int rule) {
        switch (rule) {
            case AlphaComposite.CLEAR: return PorterDuff.Mode.CLEAR;
            case AlphaComposite.SRC: return PorterDuff.Mode.SRC;
            case AlphaComposite.DST: return PorterDuff.Mode.DST;
            case AlphaComposite.DST_OVER: return PorterDuff.Mode.DST_OVER;
            case AlphaComposite.SRC_IN: return PorterDuff.Mode.SRC_IN;
            case AlphaComposite.DST_IN: return PorterDuff.Mode.DST_IN;
            case AlphaComposite.SRC_OUT: return PorterDuff.Mode.SRC_OUT;
            case AlphaComposite.DST_OUT: return PorterDuff.Mode.DST_OUT;
            case AlphaComposite.SRC_ATOP: return PorterDuff.Mode.SRC_ATOP;
            case AlphaComposite.DST_ATOP: return PorterDuff.Mode.DST_ATOP;
            case AlphaComposite.XOR: return PorterDuff.Mode.XOR;
            default: return PorterDuff.Mode.SRC_OVER;
        }
    }

    private void applyFont() {
        paint.setTypeface(font.getTypeface());
        paint.setTextSize(font.getSize2D());
    }

    private void applyStroke() {
        if (stroke instanceof BasicStroke) {
            BasicStroke bs = (BasicStroke) stroke;
            paint.setStrokeWidth(bs.getLineWidth());
            paint.setStrokeCap(bs.getEndCap() == BasicStroke.CAP_ROUND ? android.graphics.Paint.Cap.ROUND
                    : bs.getEndCap() == BasicStroke.CAP_SQUARE ? android.graphics.Paint.Cap.SQUARE : android.graphics.Paint.Cap.BUTT);
            paint.setStrokeJoin(bs.getLineJoin() == BasicStroke.JOIN_ROUND ? android.graphics.Paint.Join.ROUND
                    : bs.getLineJoin() == BasicStroke.JOIN_BEVEL ? android.graphics.Paint.Join.BEVEL : android.graphics.Paint.Join.MITER);
        }
    }

    private void syncPaintForDraw() {
        applyColor();
        if (awtPaint instanceof GradientPaint) {
            GradientPaint gp = (GradientPaint) awtPaint;
            paint.setShader(new LinearGradient(gp.x1, gp.y1, gp.x2, gp.y2,
                    gp.color1.getRGB(), gp.color2.getRGB(),
                    gp.cyclic ? Shader.TileMode.MIRROR : Shader.TileMode.CLAMP));
        } else if (awtPaint instanceof TexturePaint) {
            TexturePaint tp = (TexturePaint) awtPaint;
            Bitmap bmp = tp.image != null ? tp.image.toBitmap() : null;
            if (bmp != null) {
                BitmapShader bs = new BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                if (tp.anchor != null) {
                    Matrix m = new Matrix();
                    m.setTranslate((float) tp.anchor.getX(), (float) tp.anchor.getY());
                    bs.setLocalMatrix(m);
                }
                paint.setShader(bs);
            }
        }
    }

    private Path toPath(Shape s) {
        if (s instanceof GeneralPath) return ((GeneralPath) s).toAndroidPath();
        Path p = new Path();
        if (s instanceof Rectangle2D) {
            Rectangle2D r = (Rectangle2D) s;
            p.addRect((float) r.getX(), (float) r.getY(), (float) (r.getX() + r.getWidth()), (float) (r.getY() + r.getHeight()), Path.Direction.CW);
        } else if (s instanceof RoundRectangle2D) {
            RoundRectangle2D r = (RoundRectangle2D) s;
            p.addRoundRect(new RectF((float) r.getX(), (float) r.getY(), (float) (r.getX() + r.getWidth()), (float) (r.getY() + r.getHeight())),
                    (float) r.getArcWidth() * 0.5f, (float) r.getArcHeight() * 0.5f, Path.Direction.CW);
        } else if (s instanceof Line2D) {
            Line2D l = (Line2D) s;
            p.moveTo((float) l.getX1(), (float) l.getY1());
            p.lineTo((float) l.getX2(), (float) l.getY2());
        } else if (s != null) {
            Rectangle b = s.getBounds();
            if (b != null) p.addRect(b.x, b.y, b.x + b.width, b.y + b.height, Path.Direction.CW);
        }
        return p;
    }

    public Graphics create() {
        Graphics2D g = new Graphics2D(canvas, owner);
        g.color = this.color;
        g.awtPaint = this.awtPaint;
        g.font = this.font;
        g.stroke = this.stroke;
        g.composite = this.composite;
        g.transform = new AffineTransform(this.transform);
        return g;
    }

    public void dispose() {}

    public void translate(int x, int y) { translate((double) x, (double) y); }
    public void translate(double tx, double ty) {
        transform.translate(tx, ty);
        canvas.translate((float) tx, (float) ty);
    }
    public void rotate(double theta) {
        transform.rotate(theta);
        canvas.rotate((float) Math.toDegrees(theta));
    }
    public void scale(double sx, double sy) {
        transform.scale(sx, sy);
        canvas.scale((float) sx, (float) sy);
    }
    public void transform(AffineTransform tx) {
        if (tx == null) return;
        transform.concatenate(tx);
        canvas.concat(tx.toAndroidMatrix());
    }
    public void setTransform(AffineTransform tx) {
        transform = tx != null ? new AffineTransform(tx) : new AffineTransform();
        canvas.setMatrix(transform.toAndroidMatrix());
    }
    public AffineTransform getTransform() { return new AffineTransform(transform); }

    public Color getColor() { return color; }
    public void setColor(Color c) {
        if (c != null) {
            this.color = c;
            this.awtPaint = c;
            applyColor();
        }
    }
    public ga2.compat.awt.Paint getPaint() { return awtPaint; }
    public void setPaint(ga2.compat.awt.Paint p) {
        if (p == null) return;
        this.awtPaint = p;
        if (p instanceof Color) this.color = (Color) p;
    }
    public Stroke getStroke() { return stroke; }
    public void setStroke(Stroke s) { if (s != null) { this.stroke = s; applyStroke(); } }
    public Composite getComposite() { return composite; }
    public void setComposite(Composite c) { if (c != null) { this.composite = c; applyColor(); } }
    public Font getFont() { return font; }
    public void setFont(Font font) { if (font != null) { this.font = font; applyFont(); } }
    public void setRenderingHint(RenderingHints.Key key, Object value) {
        if (key == RenderingHints.KEY_ANTIALIASING) {
            paint.setAntiAlias(value != RenderingHints.VALUE_ANTIALIAS_OFF);
        }
    }
    public void setRenderingHints(Map<?, ?> hints) {}
    public void addRenderingHints(Map<?, ?> hints) {}
    public void setBackground(Color c) {}
    public Color getBackground() { return Color.BLACK; }

    public Rectangle getClipBounds() {
        Rect r = canvas.getClipBounds();
        return r == null ? null : new Rectangle(r.left, r.top, r.width(), r.height());
    }
    public Shape getClip() { return getClipBounds(); }
    public void setClip(int x, int y, int width, int height) { canvas.clipRect(x, y, x + width, y + height); }
    public void setClip(Shape clip) {
        if (clip != null) canvas.clipPath(toPath(clip));
    }
    public void clip(Shape s) {
        if (s != null) canvas.clipPath(toPath(s));
    }
    public void clipRect(int x, int y, int width, int height) { canvas.clipRect(x, y, x + width, y + height); }

    public void clearRect(int x, int y, int width, int height) {
        android.graphics.Paint p = new android.graphics.Paint();
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        drawingCanvas().drawRect(x, y, x + width, y + height, p);
    }

    public void fillRect(int x, int y, int width, int height) {
        syncPaintForDraw();
        paint.setStyle(android.graphics.Paint.Style.FILL);
        drawingCanvas().drawRect(x, y, x + width, y + height, paint);
    }

    public void drawRect(int x, int y, int width, int height) {
        syncPaintForDraw();
        applyStroke();
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        drawingCanvas().drawRect(x, y, x + width, y + height, paint);
    }

    public void fillRoundRect(int x, int y, int width, int height, int arcW, int arcH) {
        syncPaintForDraw();
        paint.setStyle(android.graphics.Paint.Style.FILL);
        drawingCanvas().drawRoundRect(new RectF(x, y, x + width, y + height), arcW * 0.5f, arcH * 0.5f, paint);
    }

    public void drawRoundRect(int x, int y, int width, int height, int arcW, int arcH) {
        syncPaintForDraw();
        applyStroke();
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        drawingCanvas().drawRoundRect(new RectF(x, y, x + width, y + height), arcW * 0.5f, arcH * 0.5f, paint);
    }

    public void fillOval(int x, int y, int width, int height) {
        syncPaintForDraw();
        paint.setStyle(android.graphics.Paint.Style.FILL);
        drawingCanvas().drawOval(new RectF(x, y, x + width, y + height), paint);
    }

    public void drawOval(int x, int y, int width, int height) {
        syncPaintForDraw();
        applyStroke();
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        drawingCanvas().drawOval(new RectF(x, y, x + width, y + height), paint);
    }

    public void drawLine(int x1, int y1, int x2, int y2) {
        syncPaintForDraw();
        applyStroke();
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        drawingCanvas().drawLine(x1, y1, x2, y2, paint);
    }

    public void fillPolygon(int[] xPoints, int[] yPoints, int nPoints) {
        if (nPoints < 3) return;
        Path p = new Path();
        p.moveTo(xPoints[0], yPoints[0]);
        for (int i = 1; i < nPoints; i++) p.lineTo(xPoints[i], yPoints[i]);
        p.close();
        syncPaintForDraw();
        paint.setStyle(android.graphics.Paint.Style.FILL);
        drawingCanvas().drawPath(p, paint);
    }

    public void drawPolygon(int[] xPoints, int[] yPoints, int nPoints) {
        if (nPoints < 2) return;
        Path p = new Path();
        p.moveTo(xPoints[0], yPoints[0]);
        for (int i = 1; i < nPoints; i++) p.lineTo(xPoints[i], yPoints[i]);
        p.close();
        syncPaintForDraw();
        applyStroke();
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        drawingCanvas().drawPath(p, paint);
    }

    public void draw(Shape s) {
        if (s == null) return;
        syncPaintForDraw();
        applyStroke();
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        drawingCanvas().drawPath(toPath(s), paint);
    }

    public void fill(Shape s) {
        if (s == null) return;
        syncPaintForDraw();
        paint.setStyle(android.graphics.Paint.Style.FILL);
        drawingCanvas().drawPath(toPath(s), paint);
    }

    public void drawString(String str, int x, int y) { drawString(str, (float) x, (float) y); }
    public void drawString(String str, float x, float y) {
        if (str == null || str.isEmpty()) return;
        syncPaintForDraw();
        applyFont();
        paint.setStyle(android.graphics.Paint.Style.FILL);
        drawingCanvas().drawText(str, x, y, paint);
    }

    private Bitmap unwrap(Image img) {
        return img instanceof BufferedImage ? ((BufferedImage) img).toBitmap() : null;
    }

    public boolean drawImage(Image img, int x, int y, ImageObserver observer) {
        Bitmap bmp = unwrap(img);
        if (bmp == null) return false;
        applyColor();
        drawingCanvas().drawBitmap(bmp, x, y, paint);
        return true;
    }

    public boolean drawImage(Image img, int x, int y, int width, int height, ImageObserver observer) {
        Bitmap bmp = unwrap(img);
        if (bmp == null) return false;
        applyColor();
        drawingCanvas().drawBitmap(bmp, null, new Rect(x, y, x + width, y + height), paint);
        return true;
    }

    public boolean drawImage(Image img, int x, int y, Color bgcolor, ImageObserver observer) {
        if (bgcolor != null && img != null) {
            Color old = this.color;
            setColor(bgcolor);
            fillRect(x, y, img.getWidth(observer), img.getHeight(observer));
            setColor(old);
        }
        return drawImage(img, x, y, observer);
    }

    public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, ImageObserver observer) {
        Bitmap bmp = unwrap(img);
        if (bmp == null) return false;
        applyColor();
        drawingCanvas().drawBitmap(bmp, new Rect(sx1, sy1, sx2, sy2), new Rect(dx1, dy1, dx2, dy2), paint);
        return true;
    }

    public boolean drawImage(Image img, AffineTransform xform, ImageObserver observer) {
        Bitmap bmp = unwrap(img);
        if (bmp == null) return false;
        applyColor();
        drawingCanvas().drawBitmap(bmp, xform != null ? xform.toAndroidMatrix() : new Matrix(), paint);
        return true;
    }

    public void setPaintMode() { composite = AlphaComposite.SrcOver; applyColor(); }
    public void setXORMode(Color c1) {}
}
