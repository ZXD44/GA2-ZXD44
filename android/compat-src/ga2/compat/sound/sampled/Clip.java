package ga2.compat.sound.sampled;

public interface Clip extends Line {
    void open(AudioInputStream stream);
    void start();
    void stop();
    void loop(int count);
}
