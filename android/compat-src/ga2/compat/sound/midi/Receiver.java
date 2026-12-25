package ga2.compat.sound.midi;

public interface Receiver extends AutoCloseable {
    void send(MidiMessage message, long timeStamp);
    void close();
}
