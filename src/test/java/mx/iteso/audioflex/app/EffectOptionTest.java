/*
 * Pruebas de EffectOption (no necesitan pantalla): cada opción crea un efecto
 * válido con su valor sugerido, y los valores inválidos se rechazan. La parte
 * gráfica (AudioFlexApp, WaveformView, MixPanel) se prueba a mano siguiendo
 * docs/GUIA_REVISION.md.
 *
 *  Conceptos de POO aplicados:
 *    - Pruebas unitarias con JUnit 5: cada método @Test verifica un
 *      comportamiento y su nombre (en español) dice cuál.
 *    - Excepciones: assertThrows comprueba que se lancen las esperadas.
 *    - Polimorfismo: se verifica el objeto real detrás de una variable de
 *      tipo interfaz o clase abstracta.
 *    - Misma ruta de paquete que la clase probada: puede usar miembros con
 *      visibilidad de paquete.
 */
package mx.iteso.audioflex.app;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.effects.EffectChain;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EffectOptionTest {

    @Test
    void cadaOpcionCreaUnEfectoQueFunciona() {
        AudioBuffer tone = SignalGenerator.sine(new AudioInfo(8000, 1, 16), 200, 0.5, 0.5f);
        for (EffectOption option : EffectOption.values()) {
            AudioEffect effect = option.create(option.getDefaultValue());
            assertNotNull(effect, option.name());
            assertFalse(effect.apply(tone).isEmpty(), option.name());
            assertEquals(option.hasParameter(), !option.getParameterLabel().isEmpty());
        }
    }

    @Test
    void elPresetDeRadioEsUnaCadena() {
        assertInstanceOf(EffectChain.class, EffectOption.RADIO.create(0));
        assertEquals(3, ((EffectChain) EffectOption.RADIO.create(0)).size());
    }

    @Test
    void valoresInvalidosLosRechazaElEfecto() {
        assertThrows(IllegalArgumentException.class, () -> EffectOption.SPEED.create(20));
        assertThrows(IllegalArgumentException.class, () -> EffectOption.FADE_IN.create(-1));
    }
}
