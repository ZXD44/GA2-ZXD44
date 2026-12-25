package ga2.compat.imageio.stream;

import java.io.Closeable;
import java.io.IOException;

public interface ImageOutputStream extends Closeable {
    void write(int b) throws IOException;
    void write(byte[] b, int off, int len) throws IOException;
    void flush() throws IOException;
    void close() throws IOException;
}
