/*
 * =============================================================================
 *  AudioAnalyzer.java  -  paquete mx.iteso.audioflex.analysis
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Calcula medidas del audio: el PICO (la muestra más alta, para saber si
 *    satura) y el RMS (el volumen "promedio" que percibe el oído), además de
 *    convertirlos a decibeles (dBFS) y contar muestras saturadas.
 *
 *  Relación con otras clases:
 *    Lee un AudioBuffer (core). Lo usan NormalizeEffect (effects), Mixer (mix),
 *    la app (para mostrar niveles) y las pruebas.
 *
 *  Conceptos de POO aplicados:
 *    - Clase utilitaria: final, constructor private, métodos static.
 *    - Sobrecarga de métodos: peak(buffer) y peak(buffer, canal); rms igual.
 *    - Constantes static final.
 * =============================================================================
 */
package mx.iteso.audioflex.analysis;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Mediciones de nivel de un {@link AudioBuffer}.
 *
 * <p><b>Pico vs RMS:</b> el pico es el valor absoluto más grande; indica si el audio
 * satura (pico &gt; 1). El RMS (raíz del promedio de los cuadrados) mide la energía
 * promedio y se parece más a qué tan fuerte "se oye". Un seno de amplitud 1 tiene pico
 * 1.0 y RMS 0.707.</p>
 *
 * <p><b>dBFS</b> (decibeles respecto a la escala completa): 0 dBFS es el máximo posible
 * (1.0); -6 dBFS es aproximadamente la mitad; el silencio total es -infinito.</p>
 */
public final class AudioAnalyzer {

    /** Valor en dB que usamos para representar el silencio (en vez de -infinito). */
    public static final double SILENCE_DB = -120.0;

    private AudioAnalyzer() {
    }

    /**
     * Pico de todos los canales.
     *
     * @param buffer audio a medir
     * @return el valor absoluto máximo (0 si está vacío)
     */
    public static float peak(AudioBuffer buffer) {
        float max = 0f;
        for (int ch = 0; ch < buffer.getChannelCount(); ch++) {
            max = Math.max(max, peak(buffer, ch));
        }
        return max;
    }

    /**
     * Pico de un canal.
     *
     * @param buffer  audio a medir
     * @param channel índice del canal
     * @return el valor absoluto máximo del canal
     */
    public static float peak(AudioBuffer buffer, int channel) {
        float max = 0f;
        for (int i = 0; i < buffer.getFrameCount(); i++) {
            max = Math.max(max, Math.abs(buffer.getSample(channel, i)));
        }
        return max;
    }

    /**
     * RMS de todos los canales juntos.
     *
     * @param buffer audio a medir
     * @return el valor RMS (0 si está vacío)
     */
    public static double rms(AudioBuffer buffer) {
        double sumOfSquares = 0;
        long count = 0;
        for (int ch = 0; ch < buffer.getChannelCount(); ch++) {
            for (int i = 0; i < buffer.getFrameCount(); i++) {
                double s = buffer.getSample(ch, i);
                sumOfSquares += s * s;
                count++;
            }
        }
        return count == 0 ? 0 : Math.sqrt(sumOfSquares / count);
    }

    /**
     * RMS de un canal.
     *
     * @param buffer  audio a medir
     * @param channel índice del canal
     * @return el valor RMS del canal
     */
    public static double rms(AudioBuffer buffer, int channel) {
        double sumOfSquares = 0;
        for (int i = 0; i < buffer.getFrameCount(); i++) {
            double s = buffer.getSample(channel, i);
            sumOfSquares += s * s;
        }
        return buffer.isEmpty() ? 0 : Math.sqrt(sumOfSquares / buffer.getFrameCount());
    }

    /**
     * Cuenta cuántas muestras están fuera del rango [-1, 1] y por lo tanto se recortarán
     * (saturación) al guardar o reproducir.
     *
     * @param buffer audio a revisar
     * @return número de muestras saturadas
     */
    public static int countClippedSamples(AudioBuffer buffer) {
        int count = 0;
        for (int ch = 0; ch < buffer.getChannelCount(); ch++) {
            for (int i = 0; i < buffer.getFrameCount(); i++) {
                if (Math.abs(buffer.getSample(ch, i)) > 1f) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Convierte una amplitud lineal a decibeles: {@code dB = 20 * log10(amplitud)}.
     *
     * @param amplitude amplitud lineal (por ejemplo un pico o un RMS)
     * @return el valor en dBFS, o {@link #SILENCE_DB} si la amplitud es 0
     */
    public static double toDecibels(double amplitude) {
        if (amplitude <= 0) {
            return SILENCE_DB;
        }
        return Math.max(SILENCE_DB, 20 * Math.log10(amplitude));
    }

    /**
     * Convierte decibeles a amplitud lineal: {@code amplitud = 10^(dB / 20)}.
     *
     * @param decibels valor en dB (por ejemplo -6)
     * @return factor lineal (por ejemplo 0.501)
     */
    public static double fromDecibels(double decibels) {
        return Math.pow(10, decibels / 20.0);
    }
}
