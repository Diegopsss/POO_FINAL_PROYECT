/*
 * Pruebas de los efectos básicos (ganancia, fades, normalizar, reversa), de la
 * regla "no modificar la entrada" y de applyToRange (efecto en una selección).
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Polimorfismo: se verifica el objeto real detrás de una variable de
 *      tipo interfaz o clase abstracta.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EffectsTest {

    private static final AudioInfo MONO = new AudioInfo(1000, 1, 16);

    /** Buffer constante: todas las muestras valen {@code value}. */
    private static AudioBuffer constant(int frames, float value) {
        AudioBuffer b = new AudioBuffer(MONO, frames);
        for (int i = 0; i < frames; i++) {
            b.setSample(0, i, value);
        }
        return b;
    }

    @Test
    void ningunEfectoModificaLaEntrada() {
        AudioBuffer input = SignalGenerator.sine(MONO, 50, 1, 0.5f);
        AudioBuffer before = input.clone();
        AudioEffect[] effects = {new GainEffect(2), new FadeInEffect(0.5), new FadeOutEffect(0.5),
                new NormalizeEffect(), new ReverseEffect()};
        for (AudioEffect effect : effects) { // polimorfismo
            effect.apply(input);
            assertEquals(before, input, effect.getName() + " modificó la entrada");
        }
    }

    @Test
    void gananciaMultiplica() {
        AudioBuffer out = new GainEffect(2f).apply(constant(10, 0.25f));
        assertEquals(0.5f, out.getSample(0, 5), 1e-6);
        assertEquals(2.0, GainEffect.fromDecibels(6.0206).getFactor(), 1e-3);
        assertThrows(IllegalArgumentException.class, () -> new GainEffect(-1));
    }

    @Test
    void fadeInEmpiezaEnSilencioYTerminaCompleto() {
        AudioBuffer out = new FadeInEffect(0.1).apply(constant(1000, 1f)); // fade de 100 frames
        assertEquals(0f, out.getSample(0, 0), 1e-6);
        assertEquals(0.5f, out.getSample(0, 50), 1e-6);
        assertEquals(1f, out.getSample(0, 100), 1e-6);
        assertEquals(1f, out.getSample(0, 999), 1e-6);
    }

    @Test
    void fadeOutTerminaEnSilencio() {
        AudioBuffer out = new FadeOutEffect(0.1).apply(constant(1000, 1f));
        assertEquals(1f, out.getSample(0, 899), 1e-6);
        assertEquals(0f, out.getSample(0, 999), 1e-6);
        assertTrue(out.getSample(0, 950) < 1f);
    }

    @Test
    void fadeMasLargoQueElAudioNoFalla() {
        AudioBuffer out = new FadeOutEffect(10).apply(constant(100, 1f));
        assertEquals(100, out.getFrameCount());
        assertEquals(0f, out.getSample(0, 99), 1e-6);
    }

    @Test
    void normalizarLlevaElPicoAlObjetivo() {
        AudioBuffer quiet = SignalGenerator.sine(MONO, 50, 1, 0.1f);
        assertEquals(0.98f, AudioAnalyzer.peak(new NormalizeEffect().apply(quiet)), 1e-4);
        assertEquals(0.5f, AudioAnalyzer.peak(new NormalizeEffect(0.5f).apply(quiet)), 1e-4);
        AudioBuffer silence = new AudioBuffer(MONO, 10);
        assertEquals(silence, new NormalizeEffect().apply(silence)); // no divide entre cero
    }

    @Test
    void reversaInvierteElOrden() {
        AudioBuffer in = new AudioBuffer(MONO, new float[][]{{0.1f, 0.2f, 0.3f}});
        AudioBuffer out = new ReverseEffect().apply(in);
        assertArrayEquals(new float[]{0.3f, 0.2f, 0.1f}, out.getChannelData(0));
        assertEquals(in, new ReverseEffect().apply(out)); // dos reversas = original
    }

    @Test
    void aplicarSoloAUnaSeleccion() {
        AudioBuffer out = new GainEffect(0f).applyToRange(constant(10, 1f), 3, 6);
        assertArrayEquals(new float[]{1, 1, 1, 0, 0, 0, 1, 1, 1, 1}, out.getChannelData(0));
    }

    @Test
    void bufferVacioNoFalla() {
        AudioBuffer empty = new AudioBuffer(MONO, 0);
        assertTrue(new FadeInEffect(1).apply(empty).isEmpty());
    }
}
