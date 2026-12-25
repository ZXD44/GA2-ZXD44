package ga2.compat.sound.sampled;

public class AudioFormat {
    public static final class Encoding {
        public static final Encoding PCM_SIGNED = new Encoding("PCM_SIGNED");
        public static final Encoding PCM_UNSIGNED = new Encoding("PCM_UNSIGNED");
        private final String name;
        public Encoding(String name) { this.name = name; }
        @Override public String toString() { return name; }
    }

    private final float sampleRate;
    private final int sampleSizeInBits, channels;
    private final boolean signed, bigEndian;
    private final Encoding encoding;

    public AudioFormat(float sampleRate, int sampleSizeInBits, int channels, boolean signed, boolean bigEndian) {
        this(signed ? Encoding.PCM_SIGNED : Encoding.PCM_UNSIGNED, sampleRate, sampleSizeInBits, channels,
                (sampleSizeInBits / 8) * channels, sampleRate, bigEndian);
    }

    public AudioFormat(Encoding encoding, float sampleRate, int sampleSizeInBits, int channels,
                       int frameSize, float frameRate, boolean bigEndian) {
        this.encoding = encoding;
        this.sampleRate = sampleRate;
        this.sampleSizeInBits = sampleSizeInBits;
        this.channels = channels;
        this.signed = Encoding.PCM_SIGNED.equals(encoding);
        this.bigEndian = bigEndian;
    }

    public Encoding getEncoding() { return encoding; }
    public float getSampleRate() { return sampleRate; }
    public int getSampleSizeInBits() { return sampleSizeInBits; }
    public int getChannels() { return channels; }
    public boolean isBigEndian() { return bigEndian; }
    public boolean isSigned() { return signed; }
}
