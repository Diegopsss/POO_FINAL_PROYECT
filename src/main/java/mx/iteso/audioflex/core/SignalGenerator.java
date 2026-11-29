/*
 * =============================================================================
 *  SignalGenerator.java  -  paquete mx.iteso.audioflex.core
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Genera audio sintético con matemáticas: tonos senoidales, ruido blanco,
 *    barridos de frecuencia y silencio. Sirve para crear los archivos de
 *    samples/ y para las pruebas unitarias (así no dependemos de archivos reales).
 *
 *  Relación con otras clases:
 *    Devuelve objetos AudioBuffer. Lo usan SampleGenerator (examples) y las pruebas.
 *
 *  Conceptos de POO aplicados:
 *    - Clase utilitaria: final, constructor private, métodos static.
 *    - Métodos fábrica: cada método "fabrica" un AudioBuffer listo para usarse.
 *    - Validación de parámetros con excepciones (IllegalArgumentException).
 * =============================================================================
 */
package mx.iteso.audioflex.core;

import java.util.Random;

/**
 * Fábrica de señales de audio sintéticas.
 *
 * <p>Un tono senoidal de frecuencia {@code f} se calcula con
 * {@code muestra(t) = amplitud * sin(2 * PI * f * t)}, donde {@code t = frame / sampleRate}
 * es el tiempo en segundos.</p>
 */
public final class SignalGenerator {

    private SignalGenerator() {
        // Clase utilitaria: no se instancia.
    }

    /**
     * Genera un tono senoidal puro, igual en todos los canales.
     *
     * @param info      formato del buffer resultante
     * @param frequency frecuencia en Hz (por ejemplo 440 = nota La)
     * @param seconds   duración en segundos
     * @param amplitude volumen entre 0 y 1
     * @return buffer con el tono
     * @throws IllegalArgumentException si algún parámetro está fuera de rango
     */
    public static AudioBuffer sine(AudioInfo info, double frequency, double seconds, float amplitude) {
        checkCommon(seconds, amplitude);
        if (frequency <= 0) {
            throw new IllegalArgumentException("La frecuencia debe ser positiva: " + frequency);
        }
        AudioBuffer buffer = new AudioBuffer(info, info.secondsToFrames(seconds));
        for (int frame = 0; frame < buffer.getFrameCount(); frame++) {
            double t = (double) frame / info.getSampleRate();
            float value = (float) (amplitude * Math.sin(2 * Math.PI * frequency * t));
            for (int ch = 0; ch < info.getChannels(); ch++) {
                buffer.setSample(ch, frame, value);
            }
        }
        return buffer;
    }

    /**
     * Genera ruido blanco: valores aleatorios uniformes. Con la misma semilla se obtiene
     * siempre el mismo ruido (útil para pruebas repetibles).
     *
     * @param info      formato del buffer resultante
     * @param seconds   duración en segundos
     * @param amplitude volumen entre 0 y 1
     * @param seed      semilla del generador aleatorio
     * @return buffer con ruido
     */
    public static AudioBuffer whiteNoise(AudioInfo info, double seconds, float amplitude, long seed) {
        checkCommon(seconds, amplitude);
        Random random = new Random(seed);
        AudioBuffer buffer = new AudioBuffer(info, info.secondsToFrames(seconds));
        for (int frame = 0; frame < buffer.getFrameCount(); frame++) {
            for (int ch = 0; ch < info.getChannels(); ch++) {
                // nextFloat() da [0, 1); lo pasamos a [-1, 1)
                buffer.setSample(ch, frame, amplitude * (random.nextFloat() * 2f - 1f));
            }
        }
        return buffer;
    }

    /**
     * Genera un barrido (chirp): un tono cuya frecuencia sube linealmente de
     * {@code startHz} a {@code endHz}. Muy útil para escuchar el efecto de los filtros.
     *
     * @param info      formato del buffer resultante
     * @param startHz   frecuencia inicial en Hz
     * @param endHz     frecuencia final en Hz
     * @param seconds   duración en segundos
     * @param amplitude volumen entre 0 y 1
     * @return buffer con el barrido
     */
    public static AudioBuffer sweep(AudioInfo info, double startHz, double endHz, double seconds, float amplitude) {
        checkCommon(seconds, amplitude);
        if (startHz <= 0 || endHz <= 0) {
            throw new IllegalArgumentException("Las frecuencias deben ser positivas");
        }
        AudioBuffer buffer = new AudioBuffer(info, info.secondsToFrames(seconds));
        // La fase es la "integral" de la frecuencia: acumulamos un pedacito en cada frame
        // para que el tono cambie suavemente sin saltos (que sonarían como clics).
        double phase = 0;
        int frames = buffer.getFrameCount();
        for (int frame = 0; frame < frames; frame++) {
            double progress = frames > 1 ? (double) frame / (frames - 1) : 0;
            double frequency = startHz + (endHz - startHz) * progress;
            float value = (float) (amplitude * Math.sin(phase));
            for (int ch = 0; ch < info.getChannels(); ch++) {
                buffer.setSample(ch, frame, value);
            }
            phase += 2 * Math.PI * frequency / info.getSampleRate();
        }
        return buffer;
    }

    /**
     * Genera silencio.
     *
     * @param info    formato del buffer resultante
     * @param seconds duración en segundos
     * @return buffer en silencio
     */
    public static AudioBuffer silence(AudioInfo info, double seconds) {
        checkCommon(seconds, 0f);
        return new AudioBuffer(info, info.secondsToFrames(seconds));
    }

    private static void checkCommon(double seconds, float amplitude) {
        if (seconds < 0) {
            throw new IllegalArgumentException("La duración no puede ser negativa: " + seconds);
        }
        if (amplitude < 0 || amplitude > 1) {
            throw new IllegalArgumentException("La amplitud debe estar entre 0 y 1: " + amplitude);
        }
    }
}
