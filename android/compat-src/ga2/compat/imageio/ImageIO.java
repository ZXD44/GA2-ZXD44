package ga2.compat.imageio;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import ga2.compat.awt.image.BufferedImage;
import ga2.compat.awt.image.RenderedImage;
import ga2.compat.imageio.stream.ImageInputStream;
import ga2.compat.imageio.stream.ImageOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.Collections;
import java.util.Iterator;

public final class ImageIO {
    private ImageIO() {}

    public static void setUseCache(boolean useCache) {}
    public static boolean getUseCache() { return false; }

    public static BufferedImage read(InputStream in) throws IOException {
        if (in == null) return null;
        Bitmap bmp = BitmapFactory.decodeStream(in);
        return BufferedImage.fromBitmap(bmp);
    }

    public static BufferedImage read(File file) throws IOException {
        if (file == null || !file.isFile()) return null;
        try (InputStream in = new FileInputStream(file)) {
            return read(in);
        }
    }

    public static BufferedImage read(URL url) throws IOException {
        if (url == null) return null;
        try (InputStream in = url.openStream()) {
            return read(in);
        }
    }

    static BufferedImage readFromStream(ImageInputStream iis) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = iis.read(buf, 0, buf.length)) >= 0) {
            bos.write(buf, 0, n);
        }
        byte[] raw = bos.toByteArray();
        Bitmap bmp = BitmapFactory.decodeByteArray(raw, 0, raw.length);
        return BufferedImage.fromBitmap(bmp);
    }

    public static boolean write(RenderedImage im, String formatName, OutputStream out) throws IOException {
        if (!(im instanceof BufferedImage) || out == null) return false;
        Bitmap.CompressFormat fmt = "jpg".equalsIgnoreCase(formatName) || "jpeg".equalsIgnoreCase(formatName)
                ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.PNG;
        return ((BufferedImage) im).toBitmap().compress(fmt, 92, out);
    }

    public static boolean write(RenderedImage im, String formatName, File file) throws IOException {
        if (file == null) return false;
        try (OutputStream out = new FileOutputStream(file)) {
            return write(im, formatName, out);
        }
    }

    static void writeToStream(RenderedImage im, String formatName, ImageOutputStream ios) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        write(im, formatName, bos);
        byte[] data = bos.toByteArray();
        ios.write(data, 0, data.length);
    }

    public static ImageInputStream createImageInputStream(Object input) throws IOException {
        final InputStream in;
        if (input instanceof InputStream) in = (InputStream) input;
        else if (input instanceof File) in = new FileInputStream((File) input);
        else return null;
        return new ImageInputStream() {
            public int read() throws IOException { return in.read(); }
            public int read(byte[] b, int off, int len) throws IOException { return in.read(b, off, len); }
            public void close() throws IOException { in.close(); }
        };
    }

    public static ImageOutputStream createImageOutputStream(Object output) throws IOException {
        final OutputStream out;
        if (output instanceof OutputStream) out = (OutputStream) output;
        else if (output instanceof File) out = new FileOutputStream((File) output);
        else return null;
        return new ImageOutputStream() {
            public void write(int b) throws IOException { out.write(b); }
            public void write(byte[] b, int off, int len) throws IOException { out.write(b, off, len); }
            public void flush() throws IOException { out.flush(); }
            public void close() throws IOException { out.close(); }
        };
    }

    public static Iterator<ImageReader> getImageReadersByFormatName(String formatName) {
        return Collections.<ImageReader>singletonList(new ImageReader() {}).iterator();
    }

    public static Iterator<ImageWriter> getImageWritersByFormatName(String formatName) {
        return Collections.<ImageWriter>singletonList(new ImageWriter(formatName) {}).iterator();
    }
}
