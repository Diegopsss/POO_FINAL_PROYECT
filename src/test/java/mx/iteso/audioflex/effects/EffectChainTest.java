/*
 * Pruebas de EffectChain (patrón Composite): orden de aplicación, cadenas
 * anidadas, cadena vacía y protección contra contenerse a sí misma.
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

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EffectChainTest {

    private static final AudioInfo MONO = new AudioInfo(1000, 1, 16);

    @Test
    void aplicaLosEfectosEnOrden() {
        AudioBuffer in = new AudioBuffer(MONO, new float[][]{{0.1f, 0.2f}});
        EffectChain chain = new EffectChain().add(new GainEffect(2)).add(new ReverseEffect());
        assertArrayEquals(new float[]{0.4f, 0.2f}, chain.apply(in).getChannelData(0), 1e-6f);
        assertEquals(2, chain.size());
    }

    @Test
    void unaCadenaPuedeContenerOtraCadena() {
        EffectChain inner = new EffectChain("Interna").add(new GainEffect(2));
        EffectChain outer = new EffectChain("Externa").add(inner).add(inner);
        AudioBuffer in = new AudioBuffer(MONO, new float[][]{{0.1f}});
        assertEquals(0.4f, outer.apply(in).getSample(0, 0), 1e-6);
        assertEquals("Externa [Interna [Ganancia x2.00 (+6.0 dB)] -> Interna [Ganancia x2.00 (+6.0 dB)]]",
                outer.toString());
    }

    @Test
    void cadenaVaciaDevuelveUnaCopia() {
        AudioBuffer in = new AudioBuffer(MONO, new float[][]{{0.3f}});
        AudioBuffer out = new EffectChain().apply(in);
        assertEquals(in, out);
        assertNotSame(in, out);
    }

    @Test
    void noPuedeContenerseASiMisma() {
        EffectChain chain = new EffectChain();
        assertThrows(IllegalArgumentException.class, () -> chain.add(chain));
    }

    @Test
    void laListaPublicaEsDeSoloLectura() {
        EffectChain chain = new EffectChain().add(new ReverseEffect());
        assertThrows(UnsupportedOperationException.class, () -> chain.getEffects().clear());
        int count = 0;
        for (AudioEffect e : chain) { // Iterable
            count++;
        }
        assertEquals(1, count);
        assertTrue(chain.remove(chain.getEffects().get(0)));
        assertTrue(chain.isEmpty());
    }

    @Test
    void noSePermitenCiclosIndirectos() {
        EffectChain a = new EffectChain("A");
        EffectChain b = new EffectChain("B").add(a);   // B contiene a A
        assertTrue(b.contains(a));
        assertThrows(IllegalArgumentException.class, () -> a.add(b)); // A contendría a B: ciclo
        EffectChain c = new EffectChain("C").add(b);    // C -> B -> A
        assertThrows(IllegalArgumentException.class, () -> a.add(c));
        assertDoesNotThrow(() -> c.add(new EffectChain("D").add(a))); // compartir sin ciclo sí se vale
    }
}
