/*
 * =============================================================================
 *  EchoEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Agrega eco: repeticiones cada vez más débiles del sonido, separadas por un
 *    retardo fijo (como gritar frente a una montaña).
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura de process()/toString().
 *    - Encapsulamiento y validación de los dos parámetros en el constructor.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Eco con retroalimentación.
 *
 * <p><b>Cómo funciona:</b> el eco se logra sumando la señal original con una copia
 * retrasada y más baja de volumen:</p>
 * <pre>
 *     salida[i] = entrada[i] + decay * salida[i - retardo]
 * </pre>
 * <p>Como se suma la <i>salida</i> (que ya incluye ecos anteriores) y no solo la entrada,
 * cada eco genera a su vez otro eco más débil: con decay = 0.5 se oyen repeticiones al
 * 50%, 25%, 12.5%... Esto se llama retroalimentación (feedback). La duración del audio
 * no cambia, así que los ecos que caerían después del final se pierden.</p>
 */
public class EchoEffect extends AbstractEffect {

    private final double delaySeconds;
    private final float decay;

    /**
     * @param delaySeconds tiempo entre repeticiones, en segundos (mayor que 0)
     * @param decay        volumen de cada repetición respecto a la anterior, entre 0 y 1 (exclusivo)
     * @throws IllegalArgumentException si algún parámetro está fuera de rango
     */
    public EchoEffect(double delaySeconds, float decay) {
        super("Eco");
        if (delaySeconds <= 0) {
            throw new IllegalArgumentException("El retardo debe ser positivo: " + delaySeconds);
        }
        if (decay < 0 || decay >= 1) {
            // Con decay >= 1 cada eco sería igual o más fuerte que el anterior: crecería sin fin.
            throw new IllegalArgumentException("El decay debe estar entre 0 y 1 (sin incluir el 1): " + decay);
        }
        this.delaySeconds = delaySeconds;
        this.decay = decay;
    }

    /** @return retardo entre repeticiones en segundos */
    public double getDelaySeconds() {
        return delaySeconds;
    }

    /** @return factor de volumen de cada repetición */
    public float getDecay() {
        return decay;
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        int delayFrames = copy.getInfo().secondsToFrames(delaySeconds);
        if (delayFrames <= 0) {
            return copy;
        }
        for (int ch = 0; ch < copy.getChannelCount(); ch++) {
            // Recorremos de izquierda a derecha: copy[i - delay] ya contiene sus propios ecos.
            for (int i = delayFrames; i < copy.getFrameCount(); i++) {
                float delayed = copy.getSample(ch, i - delayFrames);
                copy.setSample(ch, i, copy.getSample(ch, i) + decay * delayed);
            }
        }
        return copy;
    }

    @Override
    public String toString() {
        return String.format("%s %.2f s, %.0f%%", getName(), delaySeconds, decay * 100);
    }
}
