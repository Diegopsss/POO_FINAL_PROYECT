/*
 * =============================================================================
 *  FadeOutEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Hace que el audio "desaparezca" poco a poco: el volumen baja linealmente
 *    de 100% a 0 durante los últimos N segundos.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect. Es el espejo de FadeInEffect.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura de process()/toString().
 *    - Encapsulamiento y validación en el constructor.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Salida gradual (fade out) lineal.
 */
public class FadeOutEffect extends AbstractEffect {

    private final double seconds;

    /**
     * @param seconds duración del fade; si es mayor que el audio, el fade ocupa todo el audio
     * @throws IllegalArgumentException si no es positiva
     */
    public FadeOutEffect(double seconds) {
        super("Fade out");
        if (seconds <= 0) {
            throw new IllegalArgumentException("La duración del fade debe ser positiva: " + seconds);
        }
        this.seconds = seconds;
    }

    /** @return duración del fade en segundos */
    public double getSeconds() {
        return seconds;
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        int total = copy.getFrameCount();
        int fadeFrames = Math.min(copy.getInfo().secondsToFrames(seconds), total);
        int start = total - fadeFrames;
        for (int i = 0; i < fadeFrames; i++) {
            // El factor baja de casi 1 ((N-1)/N en el primer frame del fade) hasta 0 exacto
            // en el último frame del audio, para que termine en silencio total.
            float factor = (float) (fadeFrames - 1 - i) / fadeFrames;
            for (int ch = 0; ch < copy.getChannelCount(); ch++) {
                copy.setSample(ch, start + i, copy.getSample(ch, start + i) * factor);
            }
        }
        return copy;
    }

    @Override
    public String toString() {
        return String.format("%s %.2f s", getName(), seconds);
    }
}
