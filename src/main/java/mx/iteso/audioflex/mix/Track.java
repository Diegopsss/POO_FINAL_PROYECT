package mx.iteso.audioflex.mix;

import mx.iteso.audioflex.core.AudioBuffer;

/** Una pista del mezclador: un audio con su volumen, paneo y desfase. */
public class Track {

    private final AudioBuffer audio;
    private final float volume;         // 0 a 2
    private final float pan;            // -1 izquierda, 0 centro, 1 derecha
    private final double offsetSeconds; // en qué segundo empieza a sonar

    public Track(AudioBuffer audio, float volume, float pan, double offsetSeconds) {
        if (audio.getChannels() > 2) {
            throw new IllegalArgumentException("Solo se pueden mezclar pistas mono o estéreo");
        }
        if (volume < 0 || volume > 2) {
            throw new IllegalArgumentException("El volumen debe estar entre 0 y 2: " + volume);
        }
        if (pan < -1 || pan > 1) {
            throw new IllegalArgumentException("El paneo debe estar entre -1 y 1: " + pan);
        }
        if (offsetSeconds < 0) {
            throw new IllegalArgumentException("El desfase no puede ser negativo: " + offsetSeconds);
        }
        this.audio = audio;
        this.volume = volume;
        this.pan = pan;
        this.offsetSeconds = offsetSeconds;
    }

    public Track(AudioBuffer audio) {
        this(audio, 1f, 0f, 0);
    }

    public AudioBuffer getAudio() {
        return audio;
    }

    public double getOffsetSeconds() {
        return offsetSeconds;
    }

    /** Si el paneo va a la derecha, la izquierda se escucha menos (y al revés). */
    public float getLeftGain() {
        return volume * (pan <= 0 ? 1 : 1 - pan);
    }

    public float getRightGain() {
        return volume * (pan >= 0 ? 1 : 1 + pan);
    }

    public double getEndSeconds() {
        return offsetSeconds + audio.getDurationSeconds();
    }
}
