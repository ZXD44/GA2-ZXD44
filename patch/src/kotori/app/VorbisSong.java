package kotori.app;

import java.nio.ByteBuffer;

/** Browser Vorbis decoder for packed voice clips. Times are in seconds. */
public final class VorbisSong {
    public float freq;
    public int samplebits = 16, channel, frames;
    private int handle;
    private static int live;
    private static native int open(byte[] data, int[] format);
    private static native void copy(int handle, int start, float volume, byte[] pcm);
    private static native void close(int handle);

    public VorbisSong(byte[] data) {
        if (data == null || data.length == 0) return;
        int[] format = new int[3];
        handle = open(data, format);
        freq = format[0];
        channel = format[1];
        frames = format[2];
        if (handle != 0) synchronized (VorbisSong.class) { live++; }
    }

    public static synchronized int liveDecoders() { return live; }
    public synchronized void dispose() {
        if (handle == 0) return;
        close(handle);
        handle = 0;
        synchronized (VorbisSong.class) { live--; }
    }

    public synchronized SoundSource getSoundSource(float start, float end, float vol) {
        if (handle == 0) return null;
        SoundSource clip = new SoundSource();
        clip.freq = freq;
        clip.channel = channel;
        clip.samplebits = samplebits;
        int first = Math.max(0, clip.getSampleFrame(start));
        int last = Math.min(frames, clip.getSampleFrame(end));
        if (last <= first) return null;
        byte[] samples = new byte[clip.getPCMSize(last-first)];
        copy(handle, first, vol, samples);
        clip.wave = ByteBuffer.wrap(samples);
        return clip;
    }
}
