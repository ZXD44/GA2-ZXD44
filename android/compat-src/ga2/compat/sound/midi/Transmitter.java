package ga2.compat.sound.midi;

public interface Transmitter extends AutoCloseable {
    void setReceiver(Receiver receiver);
    Receiver getReceiver();
    void close();
}
