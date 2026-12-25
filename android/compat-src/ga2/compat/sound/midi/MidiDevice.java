package ga2.compat.sound.midi;

public interface MidiDevice extends AutoCloseable {
    void open();
    void close();
    boolean isOpen();
    Transmitter getTransmitter();
    Receiver getReceiver();
}
