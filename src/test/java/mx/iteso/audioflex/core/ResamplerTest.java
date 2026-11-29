/*
 * Pruebas de Resampler: longitud del resultado, interpolación lineal y que
 * cambiar el sample rate conserve la duración.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResamplerTest {

    private static final AudioInfo MONO = new AudioInfo(1000, 1, 16);

    @Test
    void interpolaValoresIntermedios() {
        AudioBuffer in = new AudioBuffer(MONO, new float[][]{{0f, 1f}});
        AudioBuffer out = Resampler.stretch(in, 3, MONO);
        assertArrayEquals(new float[]{0f, 0.5f, 1f}, out.getChannelData(0), 1e-6f);
    }

    @Test
    void cambiarSampleRateConservaLaDuracion() {
        AudioBuffer in = SignalGenerator.sine(new AudioInfo(44_100, 2, 16), 440, 1.0, 0.5f);
        AudioBuffer out = Resampler.toSampleRate(in, 22_050);
        assertEquals(22_050, out.getSampleRate());
        assertEquals(22_050, out.getFrameCount());
        assertEquals(1.0, out.getDurationSeconds(), 1e-6);
        assertEquals(in, Resampler.toSampleRate(in, 44_100));
    }

    @Test
    void casosLimite() {
        // Estirar un audio vacío da la longitud pedida, en silencio.
        assertEquals(new AudioBuffer(MONO, 10), Resampler.stretch(new AudioBuffer(MONO, 0), 10, MONO));
        assertEquals(0, Resampler.stretch(new AudioBuffer(MONO, 10), 0, MONO).getFrameCount());
        assertThrows(IllegalArgumentException.class,
                () -> Resampler.stretch(new AudioBuffer(MONO, 10), 5, MONO.withChannels(2)));
    }
}
