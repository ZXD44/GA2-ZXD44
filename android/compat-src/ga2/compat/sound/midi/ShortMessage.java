package ga2.compat.sound.midi;

public class ShortMessage extends MidiMessage {
    public static final int NOTE_ON = 0x90;
    public static final int NOTE_OFF = 0x80;
    public int getCommand() { return 0; }
    public int getData1() { return 0; }
    public int getData2() { return 0; }
    public byte[] getMessage() { return new byte[0]; }
}
