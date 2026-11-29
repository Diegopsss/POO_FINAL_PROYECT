/*
 * Pruebas de SignalGenerator: duración, amplitud, repetibilidad del ruido y
 * validación de parámetros.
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

class SignalGeneratorTest {

    private static final AudioInfo MONO = new AudioInfo(8000, 1, 16);

    @Test
    void elSenoTieneLaDuracionYAmplitudPedidas() {
        AudioBuffer sine = SignalGenerator.sine(MONO, 100, 1.0, 0.5f);
        assertEquals(8000, sine.getFrameCount());
        float max = 0;
        for (int i = 0; i < sine.getFrameCount(); i++) {
            max = Math.max(max, Math.abs(sine.getSample(0, i)));
        }
        assertEquals(0.5f, max, 1e-3);
        assertEquals(0f, sine.getSample(0, 0), 1e-6); // sin(0) = 0
    }

    @Test
    void elRuidoConLaMismaSemillaEsIgual() {
        assertEquals(SignalGenerator.whiteNoise(MONO, 0.1, 1f, 7), SignalGenerator.whiteNoise(MONO, 0.1, 1f, 7));
        assertNotEquals(SignalGenerator.whiteNoise(MONO, 0.1, 1f, 7), SignalGenerator.whiteNoise(MONO, 0.1, 1f, 8));
    }

    @Test
    void silencioYBarrido() {
        assertEquals(new AudioBuffer(MONO, 4000), SignalGenerator.silence(MONO, 0.5));
        assertEquals(16_000, SignalGenerator.sweep(MONO, 100, 1000, 2.0, 0.5f).getFrameCount());
    }

    @Test
    void rechazaParametrosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> SignalGenerator.sine(MONO, -5, 1, 0.5f));
        assertThrows(IllegalArgumentException.class, () -> SignalGenerator.sine(MONO, 440, 1, 1.5f));
        assertThrows(IllegalArgumentException.class, () -> SignalGenerator.silence(MONO, -1));
    }
}
