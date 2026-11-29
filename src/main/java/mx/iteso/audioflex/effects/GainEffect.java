/*
 * =============================================================================
 *  GainEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Sube o baja el volumen multiplicando cada muestra por un factor.
 *    Factor 2 = el doble, 0.5 = la mitad. También se puede crear en decibeles.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect. Usa AudioAnalyzer para convertir dB a factor.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia (extends AbstractEffect) y sobrescritura de process()/toString().
 *    - Método fábrica static (fromDecibels) como alternativa al constructor.
 *    - Encapsulamiento: el factor es private final y se valida.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.analysis.AudioAnalyzer;
import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Cambio de volumen (ganancia). Si el resultado pasa de 1.0 se saturará al guardar.
 */
public class GainEffect extends AbstractEffect {

    private final float factor;

    /**
     * @param factor multiplicador de volumen (0 = silencio, 1 = sin cambio, 2 = doble)
     * @throws IllegalArgumentException si es negativo
     */
    public GainEffect(float factor) {
        super("Ganancia");
        if (factor < 0) {
            throw new IllegalArgumentException("El factor de ganancia no puede ser negativo: " + factor);
        }
        this.factor = factor;
    }

    /**
     * Crea una ganancia a partir de decibeles: +6 dB es aproximadamente el doble,
     * -6 dB la mitad.
     *
     * @param decibels cambio en dB
     * @return el efecto equivalente
     */
    public static GainEffect fromDecibels(double decibels) {
        return new GainEffect((float) AudioAnalyzer.fromDecibels(decibels));
    }

    /** @return el factor multiplicador */
    public float getFactor() {
        return factor;
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        for (int ch = 0; ch < copy.getChannelCount(); ch++) {
            for (int i = 0; i < copy.getFrameCount(); i++) {
                copy.setSample(ch, i, copy.getSample(ch, i) * factor);
            }
        }
        return copy;
    }

    @Override
    public String toString() {
        return String.format("%s x%.2f (%+.1f dB)", getName(), factor, AudioAnalyzer.toDecibels(factor));
    }
}
