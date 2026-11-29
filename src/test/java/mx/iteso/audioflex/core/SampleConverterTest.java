/*
 * Pruebas de SampleConverter: ida y vuelta bytes <-> float en todas las
 * profundidades, orden little-endian, intercalado de canales y clipping.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Pruebas parametrizadas (@ParameterizedTest): una prueba, varios valores.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.core;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SampleConverterTest {

    @ParameterizedTest
    @ValueSource(ints = {8, 16, 24, 32})
    void idaYVueltaConservaLasMuestras(int bits) {
        AudioInfo info = new AudioInfo(8000, 2, bits);
        float[][] original = {{0f, 0.5f, -0.5f, 0.25f}, {-1f, 0.75f, 0.1f, -0.9f}};

        byte[] bytes = SampleConverter.samplesToBytes(original, info);
        assertEquals(4 * info.getBytesPerFrame(), bytes.length);

        float[][] back = SampleConverter.bytesToSamples(bytes, info);
        float tolerance = (float) (1.5 / Math.pow(2, bits - 1)); // un "escalón" de cuantización
        for (int ch = 0; ch < 2; ch++) {
            assertArrayEquals(original[ch], back[ch], tolerance);
        }
    }

    @Test
    void usaLittleEndianEIntercalaCanales() {
        AudioInfo info = new AudioInfo(8000, 2, 16);
        // L = 0.5 -> 16384 = 0x4000 ; R = -1 -> -32768 = 0x8000
        byte[] bytes = SampleConverter.samplesToBytes(new float[][]{{0.5f}, {-1f}}, info);
        assertArrayEquals(new byte[]{0x00, 0x40, 0x00, (byte) 0x80}, bytes);
    }

    @Test
    void ochoBitsNoTienenSigno() {
        AudioInfo info = new AudioInfo(8000, 1, 8);
        byte[] bytes = SampleConverter.samplesToBytes(new float[][]{{0f}}, info);
        assertEquals(128, bytes[0] & 0xFF); // el silencio en 8 bits es 128
    }

    @Test
    void recortaValoresFueraDeRango() {
        AudioInfo info = new AudioInfo(8000, 1, 16);
        byte[] bytes = SampleConverter.samplesToBytes(new float[][]{{2f, -3f}}, info);
        float[][] back = SampleConverter.bytesToSamples(bytes, info);
        assertEquals(32_767 / 32_768f, back[0][0], 1e-6);
        assertEquals(-1f, back[0][1], 1e-6);
        assertEquals(1f, SampleConverter.clamp(1.7f));
    }

    @Test
    void ignoraBytesQueNoCompletanUnFrame() {
        AudioInfo info = new AudioInfo(8000, 2, 16);
        assertEquals(1, SampleConverter.bytesToSamples(new byte[6], info)[0].length);
    }
}
