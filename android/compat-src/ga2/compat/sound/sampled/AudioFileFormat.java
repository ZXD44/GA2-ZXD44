package ga2.compat.sound.sampled;

public class AudioFileFormat {
    public static final class Type {
        public static final Type WAVE = new Type("WAVE", "wav");
        private final String name, ext;
        public Type(String name, String ext) { this.name = name; this.ext = ext; }
        @Override public String toString() { return name; }
        public String getExtension() { return ext; }
    }
}
