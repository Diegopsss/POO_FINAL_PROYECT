/*
 * =============================================================================
 *  ReverseEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Invierte el audio en el tiempo: lo reproduce "al revés", del final al
 *    principio.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura de process().
 *    - Clase sin atributos propios: todo el estado lo hereda (el nombre).
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Reversa: el último frame pasa a ser el primero.
 */
public class ReverseEffect extends AbstractEffect {

    /** Crea el efecto de reversa (no tiene parámetros). */
    public ReverseEffect() {
        super("Reversa");
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        int last = copy.getFrameCount() - 1;
        // Intercambiamos el frame i con su "espejo" (last - i) hasta llegar a la mitad.
        for (int i = 0; i < copy.getFrameCount() / 2; i++) {
            for (int ch = 0; ch < copy.getChannelCount(); ch++) {
                float temp = copy.getSample(ch, i);
                copy.setSample(ch, i, copy.getSample(ch, last - i));
                copy.setSample(ch, last - i, temp);
            }
        }
        return copy;
    }
}
