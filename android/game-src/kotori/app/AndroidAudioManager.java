package kotori.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import ga2.android.AndroidPaths;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Native Android audio manager: MediaPlayer for OGG BGM, AudioTrack pool for PCM SFX. */
public class AndroidAudioManager extends AudioManager implements AudioConstants {
    public static final AndroidAudioManager obj = new AndroidAudioManager();
    private static final int MAX_TRACKS = 8;

    private final KDJAndroidContext kdj = new KDJAndroidContext();
    private final Sound kdjsound = new Sound(kdj, 0L);
    private volatile float masterVol = 1.0f;
    // AudioTrack construction, writes and release can block on the audio service.
    // Keep the newest effects during bursts without ever blocking the game loop.
    private final ThreadPoolExecutor effects = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(MAX_TRACKS), r -> new Thread(r, "GA2-SFX"),
            new ThreadPoolExecutor.DiscardOldestPolicy());
    private final ArrayDeque<AudioTrack> activeTracks = new ArrayDeque<>();

    @Override
    public Sound getKDJSound() {
        return kdjsound;
    }

    @Override
    protected SoundContext createSoundContext(SoundSource ss, int algo, int bufnum) {
        return new ClipAndroidContext(ss);
    }

    @Override
    public boolean setParamf(int id, float v) {
        if (id == PARAM_VOLUME) {
            masterVol = Math.max(0f, Math.min(1f, v));
            kdj.applyVolume();
            return true;
        }
        return false;
    }

    @Override
    public boolean setParamv(int id, Object v) {
        return false;
    }

    @Override
    public float getParamf(int id, float def) {
        return id == PARAM_VOLUME ? masterVol : def;
    }

    @Override
    public Object getParamv(int id, Object v) {
        return null;
    }

    private void registerTrack(AudioTrack track) {
        synchronized (activeTracks) {
            while (activeTracks.size() >= MAX_TRACKS) {
                AudioTrack old = activeTracks.pollFirst();
                if (old != null) {
                    try { old.stop(); } catch (Throwable ignored) {}
                    try { old.release(); } catch (Throwable ignored) {}
                }
            }
            activeTracks.addLast(track);
        }
    }

    private final class KDJAndroidContext extends SoundContext {
        private MediaPlayer player;
        private float volume = 0.8f;
        private boolean prepared;

        void applyVolume() {
            if (player != null && prepared) {
                float v = Math.max(0f, Math.min(1f, volume * masterVol));
                try { player.setVolume(v, v); } catch (Throwable ignored) {}
            }
        }

        private void releasePlayer() {
            prepared = false;
            if (player != null) {
                try { player.stop(); } catch (Throwable ignored) {}
                try { player.release(); } catch (Throwable ignored) {}
                player = null;
            }
        }

        @Override protected void disposeContext() { releasePlayer(); }
        @Override protected Sound createSound() { return new Sound(this, 0L); }
        @Override protected void disposeSound(Sound s) {}

        @Override
        protected synchronized boolean play(Sound s, boolean loop) {
            if (player == null || !prepared) return false;
            try {
                player.setLooping(loop);
                applyVolume();
                player.start();
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        @Override
        protected synchronized void stop(Sound s) {
            if (player != null && prepared) {
                try { player.pause(); player.seekTo(0); } catch (Throwable ignored) {}
            }
        }

        @Override
        protected synchronized boolean playing(Sound s) {
            try { return player != null && prepared && player.isPlaying(); }
            catch (Throwable t) { return false; }
        }

        @Override
        protected synchronized boolean setParamf(Sound s, int id, float v) {
            if (id == PARAM_VOLUME) {
                volume = Math.max(0f, Math.min(1f, v));
                applyVolume();
                return true;
            }
            return false;
        }

        @Override
        protected synchronized boolean setParamv(Sound s, int id, Object v) {
            if (id == PARAM_KDJ_SONG && v instanceof String) {
                releasePlayer();
                File f = AndroidPaths.resolveFile((String) v);
                if (!f.isFile()) return false;
                try {
                    MediaPlayer mp = new MediaPlayer();
                    mp.setDataSource(f.getAbsolutePath());
                    mp.prepare();
                    player = mp;
                    prepared = true;
                    applyVolume();
                    return true;
                } catch (Throwable t) {
                    releasePlayer();
                    return false;
                }
            }
            if (id == PARAM_KDJ_TRICK && v instanceof Number) {
                int trick = ((Number) v).intValue();
                if (trick == TRICK_PLAY) return play(s, true);
                if (trick == TRICK_PAUSE && player != null && prepared) {
                    try { player.pause(); } catch (Throwable ignored) {}
                } else if (trick == TRICK_STOP || trick == TRICK_SHORT_FADEOUT || trick == TRICK_LONG_FADEOUT) {
                    stop(s);
                }
                return true;
            }
            return false;
        }

        @Override protected float getParamf(Sound s, int id, float def) { return id == PARAM_VOLUME ? volume : def; }
        @Override protected Object getParamv(Sound s, int id, Object v) { return null; }
    }

    private final class ClipAndroidContext extends SoundContext {
        private final byte[] pcm;
        private final int sampleRate;
        private final int channelMask;
        private final int encoding;
        private volatile float voiceVol = 1.0f;

        ClipAndroidContext(SoundSource ss) {
            if (ss != null && ss.wave != null && ss.wave.limit() > 0) {
                ByteBuffer dup = ss.wave.duplicate();
                dup.position(0);
                this.pcm = new byte[dup.limit()];
                dup.get(this.pcm);
                this.sampleRate = Math.max(8000, Math.min(48000, (int) ss.freq));
                this.channelMask = ss.channel >= 2 ? AudioFormat.CHANNEL_OUT_STEREO : AudioFormat.CHANNEL_OUT_MONO;
                this.encoding = ss.samplebits == 8 ? AudioFormat.ENCODING_PCM_8BIT : AudioFormat.ENCODING_PCM_16BIT;
                this.voiceVol = ss.getParamf(PARAM_VOLUME, 1.0f);
            } else {
                this.pcm = null;
                this.sampleRate = 22050;
                this.channelMask = AudioFormat.CHANNEL_OUT_MONO;
                this.encoding = AudioFormat.ENCODING_PCM_16BIT;
            }
        }

        @Override protected void disposeContext() {}
        @Override protected Sound createSound() { return new Sound(this, 0L); }
        @Override protected void disposeSound(Sound s) {}

        @Override
        protected boolean play(Sound s, boolean loop) {
            if (pcm == null || pcm.length == 0) return false;
            float gain = voiceVol * masterVol;
            effects.execute(() -> playClip(loop, gain));
            return true;
        }

        private void playClip(boolean loop, float gain) {
            AudioTrack track = null;
            try {
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(encoding)
                                .setSampleRate(sampleRate)
                                .setChannelMask(channelMask)
                                .build())
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(pcm.length)
                        .build();
                if (track.write(pcm, 0, pcm.length) != pcm.length) return;
                float v = Math.max(0f, Math.min(1f, gain));
                track.setVolume(v);
                if (loop) {
                    int frameSize = (channelMask == AudioFormat.CHANNEL_OUT_STEREO ? 2 : 1)
                            * (encoding == AudioFormat.ENCODING_PCM_8BIT ? 1 : 2);
                    track.setLoopPoints(0, pcm.length / Math.max(1, frameSize), -1);
                }
                track.play();
                registerTrack(track);
                track = null;
            } catch (RuntimeException e) {
                android.util.Log.w("GA2-SFX", "Could not play effect", e);
            } finally {
                if (track != null) track.release();
            }
        }

        @Override protected void stop(Sound s) {}
        @Override protected boolean playing(Sound s) { return false; }

        @Override
        protected boolean setParamf(Sound s, int id, float v) {
            if (id == PARAM_VOLUME) { voiceVol = v; return true; }
            return false;
        }

        @Override protected boolean setParamv(Sound s, int id, Object v) { return false; }
        @Override protected float getParamf(Sound s, int id, float def) { return id == PARAM_VOLUME ? voiceVol : def; }
        @Override protected Object getParamv(Sound s, int id, Object v) { return null; }
    }
}
