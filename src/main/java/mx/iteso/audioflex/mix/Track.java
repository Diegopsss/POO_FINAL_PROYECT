/*
 * =============================================================================
 *  Track.java  -  paquete mx.iteso.audioflex.mix
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Representa una pista dentro de una mezcla: un audio más sus controles de
 *    mezcla (volumen, paneo izquierda/derecha, en qué segundo empieza y si
 *    está silenciada). Es como un canal en una consola de audio.
 *
 *  Relación con otras clases:
 *    Contiene un AudioBuffer (core). Mixer combina varias Track en una sola.
 *
 *  Conceptos de POO aplicados:
 *    - Encapsulamiento: atributos private con getters y setters que VALIDAN
 *      (a diferencia de AudioInfo, Track es mutable porque el usuario mueve
 *      sus controles todo el tiempo).
 *    - Composición: una Track TIENE un AudioBuffer.
 *    - Sobrecarga de constructores; sobrescritura de toString.
 * =============================================================================
 */
package mx.iteso.audioflex.mix;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.Objects;

/**
 * Una pista de la mezcla.
 *
 * <p><b>Paneo:</b> -1 = todo a la izquierda, 0 = centro, 1 = todo a la derecha. Se usa
 * un paneo lineal simple: al mover hacia la derecha se baja el canal izquierdo, y
 * viceversa (ver {@link #getLeftGain()} y {@link #getRightGain()}).</p>
 */
public class Track {

    /** Volumen máximo permitido (2 = el doble). */
    public static final float MAX_VOLUME = 2.0f;

    private final String name;
    private final AudioBuffer audio;
    private float volume = 1.0f;
    private float pan = 0.0f;
    private double offsetSeconds = 0.0;
    private boolean muted = false;

    /**
     * Crea una pista centrada, a volumen normal, que empieza en el segundo 0.
     *
     * @param name  nombre para mostrar
     * @param audio audio de la pista (mono o estéreo)
     * @throws IllegalArgumentException si el audio tiene más de 2 canales
     */
    public Track(String name, AudioBuffer audio) {
        this.name = Objects.requireNonNull(name, "El nombre no puede ser null");
        this.audio = Objects.requireNonNull(audio, "El audio no puede ser null");
        if (audio.getChannelCount() > 2) {
            throw new IllegalArgumentException("Solo se pueden mezclar pistas mono o estéreo");
        }
    }

    /**
     * Crea una pista con todos sus controles.
     *
     * @param name          nombre
     * @param audio         audio
     * @param volume        volumen entre 0 y {@value #MAX_VOLUME}
     * @param pan           paneo entre -1 y 1
     * @param offsetSeconds segundo en el que empieza (no negativo)
     */
    public Track(String name, AudioBuffer audio, float volume, float pan, double offsetSeconds) {
        this(name, audio);
        setVolume(volume);
        setPan(pan);
        setOffsetSeconds(offsetSeconds);
    }

    /** @return nombre de la pista */
    public String getName() {
        return name;
    }

    /** @return el audio de la pista */
    public AudioBuffer getAudio() {
        return audio;
    }

    /** @return volumen entre 0 y {@value #MAX_VOLUME} */
    public float getVolume() {
        return volume;
    }

    /**
     * @param volume volumen entre 0 y {@value #MAX_VOLUME}
     * @throws IllegalArgumentException si está fuera de rango
     */
    public void setVolume(float volume) {
        if (volume < 0 || volume > MAX_VOLUME) {
            throw new IllegalArgumentException("El volumen debe estar entre 0 y " + MAX_VOLUME + ": " + volume);
        }
        this.volume = volume;
    }

    /** @return paneo entre -1 (izquierda) y 1 (derecha) */
    public float getPan() {
        return pan;
    }

    /**
     * @param pan paneo entre -1 (izquierda) y 1 (derecha)
     * @throws IllegalArgumentException si está fuera de rango
     */
    public void setPan(float pan) {
        if (pan < -1 || pan > 1) {
            throw new IllegalArgumentException("El paneo debe estar entre -1 y 1: " + pan);
        }
        this.pan = pan;
    }

    /** @return segundo en el que empieza la pista dentro de la mezcla */
    public double getOffsetSeconds() {
        return offsetSeconds;
    }

    /**
     * @param offsetSeconds segundo en el que empieza (no negativo)
     * @throws IllegalArgumentException si es negativo
     */
    public void setOffsetSeconds(double offsetSeconds) {
        if (offsetSeconds < 0) {
            throw new IllegalArgumentException("El desfase no puede ser negativo: " + offsetSeconds);
        }
        this.offsetSeconds = offsetSeconds;
    }

    /** @return {@code true} si la pista está silenciada */
    public boolean isMuted() {
        return muted;
    }

    /** @param muted {@code true} para silenciar la pista sin quitarla de la mezcla */
    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    /** @return ganancia que recibe el canal izquierdo (1 en el centro, 0 con paneo total a la derecha) */
    public float getLeftGain() {
        return pan <= 0 ? 1f : 1f - pan;
    }

    /** @return ganancia que recibe el canal derecho (1 en el centro, 0 con paneo total a la izquierda) */
    public float getRightGain() {
        return pan >= 0 ? 1f : 1f + pan;
    }

    /** @return segundo en el que termina la pista dentro de la mezcla */
    public double getEndSeconds() {
        return offsetSeconds + audio.getDurationSeconds();
    }

    @Override
    public String toString() {
        return String.format("%s (vol %.0f%%, paneo %+.2f, inicia en %.2f s%s)",
                name, volume * 100, pan, offsetSeconds, muted ? ", silenciada" : "");
    }
}
