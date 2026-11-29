/*
 * =============================================================================
 *  AudioInfo.java  -  paquete mx.iteso.audioflex.core
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Describe el FORMATO de un audio: cuántas muestras por segundo tiene
 *    (sample rate), cuántos canales (1 = mono, 2 = estéreo) y con cuántos bits
 *    se guarda cada muestra en disco (8, 16, 24 o 32). No contiene sonido,
 *    solo la "ficha técnica".
 *
 *  Relación con otras clases:
 *    Cada AudioBuffer tiene un AudioInfo. Los lectores/escritores (paquete io)
 *    lo usan para convertir bytes <-> muestras con SampleConverter, y la
 *    compresión crea un AudioInfo nuevo con menos calidad.
 *
 *  Conceptos de POO aplicados:
 *    - Encapsulamiento: atributos private final, solo se leen con getters.
 *    - Clase inmutable: la clase es final y no tiene setters; para "cambiar"
 *      algo se crea otro objeto (withSampleRate, withChannels, ...).
 *    - Validación en el constructor con IllegalArgumentException (excepciones).
 *    - Sobrescritura (@Override) de equals, hashCode y toString de Object.
 *    - Miembros static: constantes (CD_SAMPLE_RATE) y método fábrica cdQuality().
 * =============================================================================
 */
package mx.iteso.audioflex.core;

import javax.sound.sampled.AudioFormat;
import java.util.Objects;

/**
 * Formato de un audio PCM: sample rate, número de canales y bits por muestra.
 *
 * <p>Es <b>inmutable</b>: una vez creado no cambia. Esto permite compartir el mismo
 * objeto entre varios {@link AudioBuffer} sin miedo a que uno lo modifique.</p>
 *
 * <p>Convención usada en todo el proyecto: las muestras de 8 bits se guardan
 * <i>sin signo</i> (así lo define el formato WAV) y las de 16, 24 y 32 bits
 * <i>con signo</i>, siempre en orden little-endian.</p>
 */
public final class AudioInfo {

    /** Sample rate de un CD de audio: 44,100 muestras por segundo. */
    public static final int CD_SAMPLE_RATE = 44_100;

    private final int sampleRate;
    private final int channels;
    private final int bitsPerSample;

    /**
     * Crea la descripción de un formato de audio.
     *
     * @param sampleRate    muestras por segundo (por ejemplo 44100); debe ser positivo
     * @param channels      número de canales; 1 = mono, 2 = estéreo
     * @param bitsPerSample bits por muestra al guardar en disco: 8, 16, 24 o 32
     * @throws IllegalArgumentException si algún valor no es válido
     */
    public AudioInfo(int sampleRate, int channels, int bitsPerSample) {
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("El sample rate debe ser positivo, se recibió: " + sampleRate);
        }
        if (channels < 1) {
            throw new IllegalArgumentException("Debe haber al menos un canal, se recibió: " + channels);
        }
        if (!isSupportedBitDepth(bitsPerSample)) {
            throw new IllegalArgumentException(
                    "Bits por muestra no soportados: " + bitsPerSample + " (usa 8, 16, 24 o 32)");
        }
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.bitsPerSample = bitsPerSample;
    }

    /**
     * Método fábrica para el formato más común: calidad CD (44.1 kHz, estéreo, 16 bits).
     *
     * @return un AudioInfo con calidad de CD
     */
    public static AudioInfo cdQuality() {
        return new AudioInfo(CD_SAMPLE_RATE, 2, 16);
    }

    /**
     * Indica si una profundidad de bits está soportada por el proyecto.
     *
     * @param bits bits por muestra
     * @return {@code true} si es 8, 16, 24 o 32
     */
    public static boolean isSupportedBitDepth(int bits) {
        return bits == 8 || bits == 16 || bits == 24 || bits == 32;
    }

    /** @return muestras por segundo */
    public int getSampleRate() {
        return sampleRate;
    }

    /** @return número de canales (1 = mono, 2 = estéreo) */
    public int getChannels() {
        return channels;
    }

    /** @return bits por muestra al guardar en disco */
    public int getBitsPerSample() {
        return bitsPerSample;
    }

    /** @return bytes que ocupa una sola muestra de un canal */
    public int getBytesPerSample() {
        return bitsPerSample / 8;
    }

    /**
     * Un <i>frame</i> es el conjunto de muestras de todos los canales en un mismo
     * instante. En estéreo de 16 bits un frame ocupa 2 canales x 2 bytes = 4 bytes.
     *
     * @return bytes que ocupa un frame completo
     */
    public int getBytesPerFrame() {
        return getBytesPerSample() * channels;
    }

    /**
     * Calcula cuántos bytes ocuparía el audio sin comprimir (PCM) con este formato.
     *
     * @param frames número de frames
     * @return tamaño en bytes de los datos PCM (sin contar el encabezado del archivo)
     */
    public long getPcmSizeInBytes(long frames) {
        return frames * getBytesPerFrame();
    }

    /**
     * Convierte un número de frames a segundos.
     *
     * @param frames número de frames
     * @return duración en segundos
     */
    public double framesToSeconds(long frames) {
        return (double) frames / sampleRate;
    }

    /**
     * Convierte segundos a número de frames (redondeando al más cercano).
     *
     * @param seconds tiempo en segundos (no negativo)
     * @return número de frames equivalente
     */
    public int secondsToFrames(double seconds) {
        return (int) Math.round(seconds * sampleRate);
    }

    /**
     * Crea un AudioInfo igual a este pero con otro sample rate.
     *
     * @param newSampleRate nuevo sample rate
     * @return un objeto nuevo (este no cambia)
     */
    public AudioInfo withSampleRate(int newSampleRate) {
        return new AudioInfo(newSampleRate, channels, bitsPerSample);
    }

    /**
     * Crea un AudioInfo igual a este pero con otro número de canales.
     *
     * @param newChannels nuevo número de canales
     * @return un objeto nuevo (este no cambia)
     */
    public AudioInfo withChannels(int newChannels) {
        return new AudioInfo(sampleRate, newChannels, bitsPerSample);
    }

    /**
     * Crea un AudioInfo igual a este pero con otra profundidad de bits.
     *
     * @param newBitsPerSample nueva profundidad: 8, 16, 24 o 32
     * @return un objeto nuevo (este no cambia)
     */
    public AudioInfo withBitsPerSample(int newBitsPerSample) {
        return new AudioInfo(sampleRate, channels, newBitsPerSample);
    }

    /**
     * Traduce este formato a la clase {@link AudioFormat} de Java Sound, que es la que
     * entienden {@code AudioSystem} y las líneas de reproducción.
     *
     * @return el AudioFormat PCM equivalente (little-endian)
     */
    public AudioFormat toAudioFormat() {
        if (bitsPerSample == 8) {
            // En WAV las muestras de 8 bits no llevan signo (0..255, el silencio es 128).
            return new AudioFormat(AudioFormat.Encoding.PCM_UNSIGNED, sampleRate, 8,
                    channels, channels, sampleRate, false);
        }
        // Constructor corto: (sampleRate, bits, canales, conSigno, bigEndian)
        return new AudioFormat(sampleRate, bitsPerSample, channels, true, false);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AudioInfo)) {
            return false;
        }
        AudioInfo other = (AudioInfo) o;
        return sampleRate == other.sampleRate
                && channels == other.channels
                && bitsPerSample == other.bitsPerSample;
    }

    @Override
    public int hashCode() {
        return Objects.hash(sampleRate, channels, bitsPerSample);
    }

    @Override
    public String toString() {
        String channelName;
        if (channels == 1) {
            channelName = "mono";
        } else if (channels == 2) {
            channelName = "estéreo";
        } else {
            channelName = channels + " canales";
        }
        return sampleRate + " Hz, " + channelName + ", " + bitsPerSample + " bits";
    }
}
