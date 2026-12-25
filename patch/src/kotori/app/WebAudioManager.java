// Web port audio manager backed by web/audio.js (HTML5 <audio> BGM + WebAudio PCM SFX).
package kotori.app;

import java.nio.ByteBuffer;

public class WebAudioManager
extends AudioManager
implements AudioConstants {
    public static final WebAudioManager obj = new WebAudioManager();
    private final KDJWebContext kdj = new KDJWebContext();
    private final Sound kdjsound = new Sound(kdj, 0L);
    private float masterVol = 1.0f;

    static native void setMasterVolume(float vol);
    static native int bgmLoad(String path);
    static native int bgmPlay(boolean loop);
    static native void bgmStop();
    static native void bgmPause();
    static native int bgmPlaying();
    static native void bgmVolume(float vol);
    static native int clipCreate(byte[] pcm, float freq, int bits, int ch);
    static native void clipDispose(int clipId);
    static native int voiceCreate(int clipId, float vol, float pan, float rate);
    static native void voiceDispose(int voiceId);
    static native int voicePlay(int voiceId, boolean loop);
    static native void voiceStop(int voiceId);
    static native int voicePlaying(int voiceId);
    static native void voiceSetParam(int voiceId, int id, float val);

    public Sound getKDJSound() {
        return kdjsound;
    }

    protected SoundContext createSoundContext(SoundSource ss, int algo, int bufnum) {
        return new ClipWebContext(ss);
    }

    public boolean setParamf(int id, float v) {
        if (id == PARAM_VOLUME) {
            masterVol = v;
            setMasterVolume(v);
            return true;
        }
        return false;
    }

    public boolean setParamv(int id, Object v) {
        return false;
    }

    public float getParamf(int id, float def) {
        return id == PARAM_VOLUME ? masterVol : def;
    }

    public Object getParamv(int id, Object v) {
        return null;
    }

    private static final class KDJWebContext extends SoundContext {
        private float volume = 0.8f;

        protected void disposeContext() {}
        protected Sound createSound() { return new Sound(this, 0L); }
        protected void disposeSound(Sound s) {}
        protected boolean play(Sound s, boolean loop) { return bgmPlay(loop) != 0; }
        protected void stop(Sound s) { bgmStop(); }
        protected boolean playing(Sound s) { return bgmPlaying() != 0; }

        protected boolean setParamf(Sound s, int id, float v) {
            if (id == PARAM_VOLUME) {
                volume = v;
                bgmVolume(v);
                return true;
            }
            return false;
        }

        protected boolean setParamv(Sound s, int id, Object v) {
            if (id == PARAM_KDJ_SONG && v instanceof String) {
                return bgmLoad((String) v) != 0;
            }
            if (id == PARAM_KDJ_TRICK && v instanceof Number) {
                int trick = ((Number) v).intValue();
                if (trick == TRICK_PLAY) bgmPlay(true);
                else if (trick == TRICK_PAUSE) bgmPause();
                else if (trick == TRICK_STOP || trick == TRICK_SHORT_FADEOUT || trick == TRICK_LONG_FADEOUT) bgmStop();
                return true;
            }
            return false;
        }

        protected float getParamf(Sound s, int id, float def) {
            return id == PARAM_VOLUME ? volume : def;
        }

        protected Object getParamv(Sound s, int id, Object v) {
            return null;
        }
    }

    private static final class ClipWebContext extends SoundContext {
        private final SoundSource source;
        private int clipId;

        ClipWebContext(SoundSource ss) {
            this.source = ss;
            if (ss != null && ss.wave != null && ss.wave.limit() > 0) {
                ByteBuffer dup = ss.wave.duplicate();
                dup.position(0);
                byte[] pcm = new byte[dup.limit()];
                dup.get(pcm);
                this.clipId = clipCreate(pcm, ss.freq, ss.samplebits, ss.channel);
            }
        }

        protected void disposeContext() {
            if (clipId != 0) {
                clipDispose(clipId);
                clipId = 0;
            }
        }

        protected Sound createSound() {
            float vol = source.getParamf(PARAM_VOLUME, 1.0f);
            float pan = source.getParamf(PARAM_PAN, 0.5f) * 2.0f - 1.0f;
            float rate = source.getParamf(PARAM_PITCH, 1.0f);
            return new Sound(this, clipId == 0 ? 0L : voiceCreate(clipId, vol, pan, rate));
        }

        protected void disposeSound(Sound s) {
            if (s.getReference() != 0L) voiceDispose((int) s.getReference());
        }

        protected boolean play(Sound s, boolean loop) {
            return s.getReference() != 0L && voicePlay((int) s.getReference(), loop) != 0;
        }

        protected void stop(Sound s) {
            if (s.getReference() != 0L) voiceStop((int) s.getReference());
        }

        protected boolean playing(Sound s) {
            return s.getReference() != 0L && voicePlaying((int) s.getReference()) != 0;
        }

        protected boolean setParamf(Sound s, int id, float v) {
            if (s.getReference() != 0L && (id == PARAM_VOLUME || id == PARAM_PAN || id == PARAM_PITCH)) {
                voiceSetParam((int) s.getReference(), id, v);
                return true;
            }
            return false;
        }

        protected boolean setParamv(Sound s, int id, Object v) { return false; }
        protected float getParamf(Sound s, int id, float def) { return def; }
        protected Object getParamv(Sound s, int id, Object v) { return null; }
    }
}
