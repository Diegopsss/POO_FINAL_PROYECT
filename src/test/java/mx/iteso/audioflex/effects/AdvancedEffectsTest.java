/*
 * Pruebas de los efectos de la etapa 3: eco (con un impulso se ven las
 * repeticiones), filtros (comparando el volumen RMS de tonos graves y agudos)
 * y velocidad (duración y frecuencia).
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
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

class AdvancedEffectsTest {

    private static final AudioInfo CD_MONO = new AudioInfo(44_100, 1, 16);

    @Test
    void ecoRepiteElImpulsoCadaVezMasDebil() {
        AudioInfo info = new AudioInfo(1000, 1, 16);
        AudioBuffer impulse = new AudioBuffer(info, 1000);
        impulse.setSample(0, 0, 1f); // un solo "clic" al inicio

        AudioBuffer out = new EchoEffect(0.1, 0.5f).apply(impulse); // retardo de 100 frames
        assertEquals(1f, out.getSample(0, 0), 1e-6);
        assertEquals(0.5f, out.getSample(0, 100), 1e-6);
        assertEquals(0.25f, out.getSample(0, 200), 1e-6);
        assertEquals(0.125f, out.getSample(0, 300), 1e-6);
        assertEquals(0f, out.getSample(0, 150), 1e-6);
        assertEquals(1000, out.getFrameCount()); // no cambia la duración
    }

    @Test
    void ecoValidaParametros() {
        assertThrows(IllegalArgumentException.class, () -> new EchoEffect(0, 0.5f));
        assertThrows(IllegalArgumentException.class, () -> new EchoEffect(0.2, 1f));
    }

    @Test
    void pasoBajasAtenuaAgudosYRespetaGraves() {
        LowPassFilter filter = new LowPassFilter(500);
        AudioBuffer low = SignalGenerator.sine(CD_MONO, 100, 0.5, 0.5f);
        AudioBuffer high = SignalGenerator.sine(CD_MONO, 8000, 0.5, 0.5f);
        double lowRatio = AudioAnalyzer.rms(filter.apply(low)) / AudioAnalyzer.rms(low);
        double highRatio = AudioAnalyzer.rms(filter.apply(high)) / AudioAnalyzer.rms(high);
        assertTrue(lowRatio > 0.9, "el grave debería pasar casi completo: " + lowRatio);
        assertTrue(highRatio < 0.1, "el agudo debería atenuarse mucho: " + highRatio);
    }

    @Test
    void pasoAltasAtenuaGravesYRespetaAgudos() {
        HighPassFilter filter = new HighPassFilter(2000);
        AudioBuffer low = SignalGenerator.sine(CD_MONO, 100, 0.5, 0.5f);
        AudioBuffer high = SignalGenerator.sine(CD_MONO, 10_000, 0.5, 0.5f);
        double lowRatio = AudioAnalyzer.rms(filter.apply(low)) / AudioAnalyzer.rms(low);
        double highRatio = AudioAnalyzer.rms(filter.apply(high)) / AudioAnalyzer.rms(high);
        assertTrue(lowRatio < 0.1, "el grave debería atenuarse mucho: " + lowRatio);
        // Un filtro de primer orden es "suave": cerca del límite de lo que el sample rate
        // puede representar deja pasar ~87%, no 100%. Por eso el umbral es 0.8.
        assertTrue(highRatio > 0.8, "el agudo debería pasar casi completo: " + highRatio);
    }

    @Test
    void pasoAltasEliminaUnValorConstante() {
        AudioBuffer dc = new AudioBuffer(CD_MONO, 44_100);
        for (int i = 0; i < dc.getFrameCount(); i++) {
            dc.setSample(0, i, 0.5f);
        }
        AudioBuffer out = new HighPassFilter(100).apply(dc);
        assertEquals(0f, out.getSample(0, 44_099), 1e-3);
    }

    @Test
    void velocidadCambiaDuracionYTono() {
        AudioBuffer tone = SignalGenerator.sine(CD_MONO, 440, 1.0, 0.5f);
        AudioBuffer fast = new SpeedEffect(2.0).apply(tone);
        AudioBuffer slow = new SpeedEffect(0.5).apply(tone);
        assertEquals(0.5, fast.getDurationSeconds(), 0.001);
        assertEquals(2.0, slow.getDurationSeconds(), 0.001);
        // La frecuencia se mide contando cruces por cero: un seno cruza 2 veces por ciclo.
        assertEquals(880, zeroCrossings(fast) / 2.0 / fast.getDurationSeconds(), 5);
        assertEquals(220, zeroCrossings(slow) / 2.0 / slow.getDurationSeconds(), 5);
        assertThrows(IllegalArgumentException.class, () -> new SpeedEffect(10));
    }

    @Test
    void cadenaConEfectosAvanzadosEnUnaSeleccion() {
        AudioBuffer tone = SignalGenerator.sine(CD_MONO, 440, 1.0, 0.5f);
        EffectChain chain = new EffectChain().add(new SpeedEffect(2)).add(new EchoEffect(0.05, 0.3f));
        AudioBuffer out = chain.applyToRange(tone, 0, 22_050); // primera mitad a doble velocidad
        assertEquals(0.75, out.getDurationSeconds(), 0.001);
    }

    private static int zeroCrossings(AudioBuffer b) {
        int count = 0;
        for (int i = 1; i < b.getFrameCount(); i++) {
            if ((b.getSample(0, i - 1) < 0) != (b.getSample(0, i) < 0)) {
                count++;
            }
        }
        return count;
    }
}
