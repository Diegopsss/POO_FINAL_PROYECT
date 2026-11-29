/*
 * =============================================================================
 *  ClippingStrategy.java  -  paquete mx.iteso.audioflex.mix
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Define qué hace el mezclador cuando la suma de las pistas pasa del
 *    máximo (1.0) y se saturaría: dejarla así, recortarla, o bajar el volumen
 *    de toda la mezcla para que quepa.
 *
 *  Relación con otras clases:
 *    Mixer guarda una ClippingStrategy y la aplica al final de mix().
 *
 *  Conceptos de POO aplicados:
 *    - Enum con atributos y métodos.
 *    - Idea del patrón Strategy: el algoritmo de control de saturación se
 *      elige en tiempo de ejecución sin cambiar el código del Mixer.
 * =============================================================================
 */
package mx.iteso.audioflex.mix;

/**
 * Estrategias para controlar la saturación (clipping) de una mezcla.
 *
 * <p><b>¿Qué es saturar?</b> Si dos pistas tienen un pico de 0.7 en el mismo instante, la
 * suma da 1.4, pero el formato solo puede representar hasta 1.0. Al guardar se recorta a
 * 1.0 y la onda queda "aplanada", lo que se oye como distorsión.</p>
 */
public enum ClippingStrategy {

    /** No hacer nada; si satura, se recortará al guardar o reproducir. */
    NONE("Sin control"),

    /** Recortar cada muestra al rango [-1, 1] (distorsiona, pero conserva el volumen). */
    HARD_CLIP("Recortar"),

    /** Si el pico pasa de 1, bajar el volumen de TODA la mezcla para que quepa (sin distorsión). */
    NORMALIZE("Normalizar si satura");

    private final String displayName;

    ClippingStrategy(String displayName) {
        this.displayName = displayName;
    }

    /** @return nombre en español para la interfaz */
    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
