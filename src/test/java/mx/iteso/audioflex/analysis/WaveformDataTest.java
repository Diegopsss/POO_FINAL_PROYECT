/*
 * Pruebas de WaveformData: número de columnas, mínimo/máximo por columna,
 * zoom a un fragmento y validaciones.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.analysis;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaveformDataTest {

    private final AudioBuffer buffer = new AudioBuffer(new AudioInfo(1000, 2, 16),
            new float[][]{{0.1f, -0.2f, 0.5f, 0.3f}, {0.0f, 0.4f, -0.6f, 0.2f}});

    @Test
    void calculaMinYMaxPorColumna() {
        WaveformData w = WaveformData.of(buffer, 2); // 2 frames por columna
        assertEquals(2, w.getColumnCount());
        assertEquals(-0.2f, w.getMin(0), 1e-6);
        assertEquals(0.4f, w.getMax(0), 1e-6);   // el máximo puede venir de otro canal
        assertEquals(-0.6f, w.getMin(1), 1e-6);
        assertEquals(0.5f, w.getMax(1), 1e-6);
    }

    @Test
    void masColumnasQueFrames() {
        WaveformData w = WaveformData.of(buffer, 8);
        assertEquals(8, w.getColumnCount());
        assertEquals(0.1f, w.getMax(0), 1e-6);
    }

    @Test
    void zoomAUnFragmento() {
        WaveformData w = WaveformData.of(buffer, 2, 4, 1);
        assertEquals(-0.6f, w.getMin(0), 1e-6);
        assertEquals(2, w.getStartFrame());
        assertEquals(4, w.getEndFrame());
        w.getMins()[0] = 99; // copia defensiva
        assertEquals(-0.6f, w.getMin(0), 1e-6);
    }

    @Test
    void validaciones() {
        assertThrows(IllegalArgumentException.class, () -> WaveformData.of(buffer, 0));
        assertThrows(IllegalArgumentException.class, () -> WaveformData.of(buffer, 3, 1, 5));
    }
}
