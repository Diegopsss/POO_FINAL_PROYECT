/*
 * Pruebas de AudioEditor: recortar, borrar, insertar y concatenar, incluyendo
 * el error al unir audios con formatos distintos.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Métodos auxiliares private static para no repetir código de prueba.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.AudioProcessingException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AudioEditorTest {

    private static final AudioInfo MONO = new AudioInfo(1000, 1, 16);

    private static AudioBuffer of(float... values) {
        return new AudioBuffer(MONO, new float[][]{values});
    }

    @Test
    void recortarConservaSoloElFragmento() {
        assertEquals(of(2, 3), AudioEditor.trim(of(1, 2, 3, 4), 1, 3));
    }

    @Test
    void borrarQuitaElFragmento() {
        assertEquals(of(1, 4), AudioEditor.delete(of(1, 2, 3, 4), 1, 3));
    }

    @Test
    void insertarRecorreLoQueSigue() throws Exception {
        assertEquals(of(1, 9, 9, 2), AudioEditor.insert(of(1, 2), 1, of(9, 9)));
        assertEquals(of(1, 2, 9), AudioEditor.insert(of(1, 2), 2, of(9)));
    }

    @Test
    void concatenarUneEnOrden() throws Exception {
        assertEquals(of(1, 2, 3, 4, 5), AudioEditor.concatenate(of(1), of(2, 3), of(4, 5)));
        AudioBuffer single = of(7);
        assertNotSame(single, AudioEditor.concatenate(single));
    }

    @Test
    void formatosIncompatiblesLanzanExcepcion() {
        AudioBuffer stereo = new AudioBuffer(AudioInfo.cdQuality(), 10);
        assertThrows(AudioProcessingException.class, () -> AudioEditor.concatenate(of(1), stereo));
        assertThrows(AudioProcessingException.class, () -> AudioEditor.insert(of(1), 0, stereo));
        assertThrows(AudioProcessingException.class, () -> AudioEditor.concatenate());
    }

    @Test
    void distintaProfundidadDeBitsSiEsCompatible() throws Exception {
        AudioBuffer eightBits = new AudioBuffer(MONO.withBitsPerSample(8), new float[][]{{0.5f}});
        assertEquals(2, AudioEditor.concatenate(of(1), eightBits).getFrameCount());
    }
}
