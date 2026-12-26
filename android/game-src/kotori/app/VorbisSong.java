package kotori.app;

import android.media.MediaCodec;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Android MediaCodec Vorbis decoder for packed voice clips. Times are in seconds. */
public final class VorbisSong {
    public float freq = 22050f;
    public int samplebits = 16;
    public int channel = 1;
    public int frames;
    private static final ExecutorService decoder = Executors.newSingleThreadExecutor(
            r -> new Thread(r, "GA2-VoiceDecode"));
    private volatile boolean disposed;
    private byte[] pcm;

    public VorbisSong(final byte[] data) {
        decode(data);
    }

    private VorbisSong() {}

    public static VorbisSong prepare(byte[] data) {
        VorbisSong song = new VorbisSong();
        decoder.execute(() -> song.decode(data));
        return song;
    }

    private void decode(final byte[] data) {
        if (disposed || data == null || data.length == 0) return;
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            extractor.setDataSource(new MediaDataSource() {
                @Override
                public int readAt(long position, byte[] buffer, int offset, int size) {
                    if (position >= data.length) return -1;
                    int n = (int) Math.min(size, data.length - position);
                    System.arraycopy(data, (int) position, buffer, offset, n);
                    return n;
                }
                @Override public long getSize() { return data.length; }
                @Override public void close() {}
            });
            int trackIndex = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    trackIndex = i;
                    format = f;
                    break;
                }
            }
            if (trackIndex < 0 || format == null) return;
            extractor.selectTrack(trackIndex);
            String mime = format.getString(MediaFormat.KEY_MIME);
            freq = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            channel = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();

            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(4096, data.length * 4));
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            byte[] chunk = new byte[8192];
            boolean inDone = false;
            boolean outDone = false;
            while (!outDone && !disposed) {
                if (!inDone) {
                    int idx = codec.dequeueInputBuffer(10_000L);
                    if (idx >= 0) {
                        ByteBuffer ib = codec.getInputBuffer(idx);
                        int sz = extractor.readSampleData(ib, 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            codec.queueInputBuffer(idx, 0, sz, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int oidx = codec.dequeueOutputBuffer(info, 10_000L);
                if (oidx >= 0) {
                    if (info.size > 0) {
                        ByteBuffer ob = codec.getOutputBuffer(oidx);
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        if (info.size > chunk.length) chunk = new byte[info.size];
                        ob.get(chunk, 0, info.size);
                        out.write(chunk, 0, info.size);
                    }
                    codec.releaseOutputBuffer(oidx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                } else if (oidx == MediaCodec.INFO_TRY_AGAIN_LATER && inDone) {
                    break;
                }
            }
            if (disposed) return;
            byte[] samples = out.toByteArray();
            synchronized (this) {
                if (disposed) return;
                pcm = samples;
                frames = samples.length / Math.max(1, channel * 2);
            }
            android.util.Log.i("GA2-Voice", "Decoded " + frames + " frames on " + Thread.currentThread().getName());
        } catch (Exception e) {
            android.util.Log.w("GA2-Voice", "Could not decode voice", e);
        } finally {
            try { if (codec != null) codec.release(); } catch (RuntimeException ignored) {}
            try { extractor.release(); } catch (Throwable ignored) {}
        }
    }

    public static int liveDecoders() { return 0; }

    public synchronized void dispose() {
        disposed = true;
        pcm = null;
        frames = 0;
    }

    public synchronized SoundSource getSoundSource(float start, float end, float vol) {
        if (pcm == null || frames <= 0) return null;
        SoundSource clip = new SoundSource();
        clip.freq = freq;
        clip.channel = channel;
        clip.samplebits = samplebits;
        int first = Math.max(0, clip.getSampleFrame(start));
        int last = Math.min(frames, clip.getSampleFrame(end));
        if (last <= first) return null;
        int frameBytes = Math.max(1, channel * 2);
        int byteStart = first * frameBytes;
        int byteLen = Math.min(pcm.length - byteStart, (last - first) * frameBytes);
        if (byteLen <= 0) return null;
        byte[] samples = new byte[byteLen];
        if (vol == 1.0f) {
            System.arraycopy(pcm, byteStart, samples, 0, byteLen);
        } else {
            for (int i = 0; i + 1 < byteLen; i += 2) {
                short s = (short) ((pcm[byteStart + i] & 0xFF) | (pcm[byteStart + i + 1] << 8));
                int v = Math.max(-32768, Math.min(32767, Math.round(s * vol)));
                samples[i] = (byte) (v & 0xFF);
                samples[i + 1] = (byte) ((v >>> 8) & 0xFF);
            }
        }
        clip.wave = ByteBuffer.wrap(samples);
        return clip;
    }
}
