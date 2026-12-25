package ga2.compat.sound.sampled;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;

public final class AudioSystem {
    private AudioSystem() {}

    public static Line getLine(Line.Info info) { return null; }
    public static Clip getClip() { return null; }
    public static SourceDataLine getSourceDataLine(AudioFormat format) { return null; }
    public static AudioInputStream getAudioInputStream(AudioFormat targetFormat, AudioInputStream sourceStream) {
        return sourceStream;
    }
    public static int write(AudioInputStream stream, AudioFileFormat.Type fileType, File out) throws IOException {
        return 0;
    }
    public static int write(AudioInputStream stream, AudioFileFormat.Type fileType, OutputStream out) throws IOException {
        return 0;
    }
}
