package mx.iteso.audioflex;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;

/** Genera audios sencillos para las pruebas. */
public final class TestAudio {

    private TestAudio() {
    }

    /** Tono senoidal de 440 Hz. */
    public static AudioBuffer tone(int sampleRate, int channels, double seconds, float amplitude) {
        AudioInfo info = new AudioInfo(sampleRate, channels, 16);
        AudioBuffer buffer = new AudioBuffer(info, info.secondsToFrames(seconds));
        for (int i = 0; i < buffer.getFrameCount(); i++) {
            float value = (float) (amplitude * Math.sin(2 * Math.PI * 440 * i / sampleRate));
            for (int ch = 0; ch < channels; ch++) {
                buffer.setSample(ch, i, value);
            }
        }
        return buffer;
    }

    /** Audio mono donde cada muestra vale su índice / 10 (fácil de revisar). */
    public static AudioBuffer ramp(int frames) {
        AudioBuffer buffer = new AudioBuffer(new AudioInfo(8000, 1, 16), frames);
        for (int i = 0; i < frames; i++) {
            buffer.setSample(0, i, i / 10f);
        }
        return buffer;
    }
}
