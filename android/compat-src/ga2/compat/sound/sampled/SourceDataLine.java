package ga2.compat.sound.sampled;

public interface SourceDataLine extends Line {
    void open(AudioFormat format);
    void open(AudioFormat format, int bufferSize);
    void start();
    void stop();
    void flush();
    void drain();
    int write(byte[] b, int off, int len);
}
