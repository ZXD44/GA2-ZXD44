package ga2.compat.sound.sampled;

import java.io.IOException;
import java.io.InputStream;

public class AudioInputStream extends InputStream {
    private final InputStream in;
    private final AudioFormat format;
    private final long frameLength;

    public AudioInputStream(InputStream stream, AudioFormat format, long length) {
        this.in = stream;
        this.format = format;
        this.frameLength = length;
    }

    public AudioFormat getFormat() { return format; }
    public long getFrameLength() { return frameLength; }
    public int read() throws IOException { return in != null ? in.read() : -1; }
    public int read(byte[] b, int off, int len) throws IOException { return in != null ? in.read(b, off, len) : -1; }
    public void close() throws IOException { if (in != null) in.close(); }
}
