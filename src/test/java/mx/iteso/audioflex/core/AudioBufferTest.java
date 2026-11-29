/*
 * Pruebas de AudioBuffer: construcción, copias profundas (constructor copia y
 * clone), slice, validación de índices y equals/hashCode.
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

class AudioBufferTest {

    private static final AudioInfo STEREO = AudioInfo.cdQuality();

    private AudioBuffer sampleBuffer() {
        return new AudioBuffer(STEREO, new float[][]{{0.1f, 0.2f, 0.3f, 0.4f}, {-0.1f, -0.2f, -0.3f, -0.4f}});
    }

    @Test
    void bufferNuevoEstaEnSilencio() {
        AudioBuffer buffer = new AudioBuffer(STEREO, 100);
        assertEquals(100, buffer.getFrameCount());
        assertEquals(2, buffer.getChannelCount());
        assertEquals(0f, buffer.getSample(1, 99));
        assertFalse(buffer.isEmpty());
    }

    @Test
    void elConstructorCopiaElArregloRecibido() {
        float[][] data = {{0.5f, 0.5f}};
        AudioBuffer buffer = new AudioBuffer(new AudioInfo(8000, 1, 16), data);
        data[0][0] = 0.9f; // modificar el arreglo original no debe afectar al buffer
        assertEquals(0.5f, buffer.getSample(0, 0));
    }

    @Test
    void rechazaCanalesInconsistentes() {
        assertThrows(IllegalArgumentException.class, () -> new AudioBuffer(STEREO, new float[][]{{0f}}));
        assertThrows(IllegalArgumentException.class, () -> new AudioBuffer(STEREO, new float[][]{{0f}, {0f, 0f}}));
        assertThrows(IllegalArgumentException.class, () -> new AudioBuffer(STEREO, -1));
    }

    @Test
    void constructorCopiaYCloneSonProfundos() {
        AudioBuffer original = sampleBuffer();
        AudioBuffer copy = new AudioBuffer(original);
        AudioBuffer clone = original.clone();
        assertEquals(original, copy);
        assertEquals(original, clone);

        original.setSample(0, 0, 0.99f);
        assertEquals(0.1f, copy.getSample(0, 0));
        assertEquals(0.1f, clone.getSample(0, 0));
        assertNotEquals(original, clone);
    }

    @Test
    void getChannelDataDevuelveCopia() {
        AudioBuffer buffer = sampleBuffer();
        buffer.getChannelData(0)[0] = 5f;
        buffer.getSamplesCopy()[0][0] = 5f;
        assertEquals(0.1f, buffer.getSample(0, 0));
    }

    @Test
    void sliceDevuelveElFragmentoPedido() {
        AudioBuffer part = sampleBuffer().slice(1, 3);
        assertEquals(2, part.getFrameCount());
        assertEquals(0.2f, part.getSample(0, 0));
        assertEquals(-0.3f, part.getSample(1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> sampleBuffer().slice(3, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> sampleBuffer().slice(0, 5));
    }

    @Test
    void validaIndices() {
        AudioBuffer buffer = sampleBuffer();
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.getSample(2, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.setSample(0, 4, 0f));
    }

    @Test
    void equalsHashCodeYToString() {
        assertEquals(sampleBuffer(), sampleBuffer());
        assertEquals(sampleBuffer().hashCode(), sampleBuffer().hashCode());
        assertTrue(new AudioBuffer(STEREO, 44_100).toString().contains("1.00 s"));
    }

    @Test
    void calculaLaDuracion() {
        assertEquals(1.5, new AudioBuffer(STEREO, 66_150).getDurationSeconds(), 1e-9);
    }

    @Test
    void replaceRangeSustituyeElFragmento() {
        AudioInfo mono = new AudioInfo(8000, 1, 16);
        AudioBuffer base = new AudioBuffer(mono, new float[][]{{1, 2, 3, 4}});
        AudioBuffer clip = new AudioBuffer(mono, new float[][]{{9}});
        assertArrayEquals(new float[]{1, 9, 4}, base.replaceRange(1, 3, clip).getChannelData(0));
        assertArrayEquals(new float[]{9, 1, 2, 3, 4}, base.replaceRange(0, 0, clip).getChannelData(0));
        assertThrows(IllegalArgumentException.class, () -> base.replaceRange(0, 1, sampleBuffer()));
        assertTrue(base.isCompatibleWith(clip));
        assertFalse(base.isCompatibleWith(sampleBuffer()));
    }
}
