package ga2.compat.imageio.stream;

import java.io.Closeable;
import java.io.IOException;

public interface ImageInputStream extends Closeable {
    int read() throws IOException;
    int read(byte[] b, int off, int len) throws IOException;
    void close() throws IOException;
}
