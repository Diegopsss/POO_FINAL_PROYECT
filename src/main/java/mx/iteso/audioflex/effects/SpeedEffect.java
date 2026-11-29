/*
 * =============================================================================
 *  SpeedEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Cambia la velocidad de reproducción, como acelerar o frenar un disco:
 *    a 2x dura la mitad y suena más agudo ("voz de ardilla"); a 0.5x dura el
 *    doble y suena más grave. Es el único efecto que cambia la duración.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEffect y delega el cálculo en Resampler (core).
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura: process() devuelve un buffer NUEVO (de otra
 *      longitud) en lugar de modificar la copia; AbstractEffect lo permite.
 *    - Reutilización: usa Resampler en vez de repetir la interpolación.
 *    - Constantes static final para los límites.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.Resampler;

/**
 * Cambio de velocidad (y de tono a la vez).
 *
 * <p><b>Cómo funciona:</b> para ir al doble de rápido tomamos "una muestra sí y una no":
 * el resultado tiene la mitad de frames pero se reproduce con el mismo sample rate, así
 * que dura la mitad y todas las frecuencias se duplican. Cambiar la velocidad sin cambiar
 * el tono requiere algoritmos mucho más complejos (time-stretching) que quedan fuera del
 * alcance del proyecto.</p>
 */
public class SpeedEffect extends AbstractEffect {

    /** Velocidad mínima permitida. */
    public static final double MIN_FACTOR = 0.25;
    /** Velocidad máxima permitida. */
    public static final double MAX_FACTOR = 4.0;

    private final double factor;

    /**
     * @param factor velocidad: 1 = igual, 2 = doble de rápido, 0.5 = la mitad
     * @throws IllegalArgumentException si está fuera de [{@value #MIN_FACTOR}, {@value #MAX_FACTOR}]
     */
    public SpeedEffect(double factor) {
        super("Velocidad");
        if (factor < MIN_FACTOR || factor > MAX_FACTOR) {
            throw new IllegalArgumentException("La velocidad debe estar entre " + MIN_FACTOR
                    + " y " + MAX_FACTOR + ": " + factor);
        }
        this.factor = factor;
    }

    /** @return factor de velocidad */
    public double getFactor() {
        return factor;
    }

    @Override
    protected AudioBuffer process(AudioBuffer copy) {
        int newFrames = (int) Math.round(copy.getFrameCount() / factor);
        return Resampler.stretch(copy, Math.max(1, newFrames), copy.getInfo());
    }

    @Override
    public String toString() {
        return String.format("%s %.2fx", getName(), factor);
    }
}
