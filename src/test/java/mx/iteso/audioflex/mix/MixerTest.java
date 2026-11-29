/*
 * Pruebas de Track y Mixer: validación de controles, paneo, desfase, pistas
 * silenciadas, las tres estrategias de saturación y errores esperables.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.mix;

import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.AudioProcessingException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MixerTest {

    private static final AudioInfo MONO = new AudioInfo(1000, 1, 16);

    private static AudioBuffer constant(int frames, float value) {
        AudioBuffer b = new AudioBuffer(MONO, frames);
        for (int i = 0; i < frames; i++) {
            b.setSample(0, i, value);
        }
        return b;
    }

    @Test
    void trackValidaSusControles() {
        Track t = new Track("A", constant(10, 0.1f));
        assertThrows(IllegalArgumentException.class, () -> t.setVolume(3f));
        assertThrows(IllegalArgumentException.class, () -> t.setPan(-1.5f));
        assertThrows(IllegalArgumentException.class, () -> t.setOffsetSeconds(-1));
        assertThrows(IllegalArgumentException.class,
                () -> new Track("6 canales", new AudioBuffer(new AudioInfo(1000, 6, 16), 1)));
    }

    @Test
    void paneoReparteEntreCanales() {
        Track t = new Track("A", constant(10, 0.1f));
        t.setPan(-1f);
        assertEquals(1f, t.getLeftGain());
        assertEquals(0f, t.getRightGain());
        t.setPan(0.5f);
        assertEquals(0.5f, t.getLeftGain());
        assertEquals(1f, t.getRightGain());
    }

    @Test
    void sumaPistasConVolumenPaneoYDesfase() throws Exception {
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track("Izq", constant(1000, 0.2f), 1f, -1f, 0));      // 1 s, solo izquierda
        mixer.addTrack(new Track("Der", constant(1000, 0.4f), 0.5f, 1f, 0.5));   // empieza en 0.5 s
        AudioBuffer mix = mixer.mix();

        assertEquals(2, mix.getChannelCount());
        assertEquals(1.5, mix.getDurationSeconds(), 1e-9);   // termina con la última pista
        assertEquals(0.2f, mix.getSample(0, 100), 1e-6);      // izquierda: solo la primera
        assertEquals(0f, mix.getSample(1, 100), 1e-6);        // derecha: la segunda aún no empieza
        assertEquals(0.2f, mix.getSample(1, 700), 1e-6);      // 0.4 x volumen 0.5
        assertEquals(0f, mix.getSample(0, 1200), 1e-6);
    }

    @Test
    void pistaSilenciadaNoSuena() throws Exception {
        Mixer mixer = new Mixer();
        Track t = new Track("A", constant(10, 0.5f));
        t.setMuted(true);
        mixer.addTrack(t);
        assertEquals(0f, AudioAnalyzer.peak(mixer.mix()));
    }

    @Test
    void estrategiasDeSaturacion() throws Exception {
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track("A", constant(10, 0.8f)));
        mixer.addTrack(new Track("B", constant(10, 0.7f))); // suma 1.5: satura

        mixer.setClippingStrategy(ClippingStrategy.NONE);
        assertEquals(1.5f, AudioAnalyzer.peak(mixer.mix()), 1e-6);
        assertEquals(20, mixer.getLastClippedSamples());

        mixer.setClippingStrategy(ClippingStrategy.HARD_CLIP);
        assertEquals(1f, AudioAnalyzer.peak(mixer.mix()), 1e-6);

        mixer.setClippingStrategy(ClippingStrategy.NORMALIZE);
        assertEquals(1f, AudioAnalyzer.peak(mixer.mix()), 1e-6);
    }

    @Test
    void erroresEsperables() {
        assertThrows(AudioProcessingException.class, () -> new Mixer().mix());
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track("A", constant(10, 0.1f)));
        mixer.addTrack(new Track("B", new AudioBuffer(new AudioInfo(2000, 1, 16), 10)));
        assertThrows(AudioProcessingException.class, mixer::mix);
        assertThrows(UnsupportedOperationException.class, () -> mixer.getTracks().clear());
    }
}
