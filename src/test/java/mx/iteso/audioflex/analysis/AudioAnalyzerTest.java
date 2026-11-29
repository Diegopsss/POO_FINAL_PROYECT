/*
 * Pruebas de AudioAnalyzer: pico, RMS (un seno de amplitud A tiene RMS A/raíz(2)),
 * conversión a/desde decibeles y conteo de muestras saturadas.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.analysis;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AudioAnalyzerTest {

    private static final AudioInfo STEREO = new AudioInfo(8000, 2, 16);

    @Test
    void picoYRmsDeUnSeno() {
        AudioBuffer sine = SignalGenerator.sine(STEREO, 100, 1, 0.8f);
        assertEquals(0.8f, AudioAnalyzer.peak(sine), 1e-3);
        assertEquals(0.8 / Math.sqrt(2), AudioAnalyzer.rms(sine), 1e-3);
        assertEquals(0.8 / Math.sqrt(2), AudioAnalyzer.rms(sine, 1), 1e-3);
    }

    @Test
    void picoPorCanal() {
        AudioBuffer b = new AudioBuffer(STEREO, new float[][]{{0.1f, -0.7f}, {0.3f, 0.2f}});
        assertEquals(0.7f, AudioAnalyzer.peak(b, 0), 1e-6);
        assertEquals(0.3f, AudioAnalyzer.peak(b, 1), 1e-6);
        assertEquals(0.7f, AudioAnalyzer.peak(b), 1e-6);
    }

    @Test
    void decibeles() {
        assertEquals(0.0, AudioAnalyzer.toDecibels(1.0), 1e-9);
        assertEquals(-6.02, AudioAnalyzer.toDecibels(0.5), 0.01);
        assertEquals(AudioAnalyzer.SILENCE_DB, AudioAnalyzer.toDecibels(0));
        assertEquals(0.5, AudioAnalyzer.fromDecibels(-6.0206), 1e-4);
    }

    @Test
    void silencioYSaturacion() {
        AudioBuffer empty = new AudioBuffer(STEREO, 0);
        assertEquals(0, AudioAnalyzer.rms(empty));
        AudioBuffer loud = new AudioBuffer(STEREO, new float[][]{{1.5f, 0.2f}, {-1.2f, 1f}});
        assertEquals(2, AudioAnalyzer.countClippedSamples(loud));
    }
}
