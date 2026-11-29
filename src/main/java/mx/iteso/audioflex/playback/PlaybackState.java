/*
 * =============================================================================
 *  PlaybackState.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Enumera los estados posibles del reproductor: detenido, reproduciendo o
 *    en pausa.
 *
 *  Relación con otras clases:
 *    AudioPlayer guarda su estado actual con este enum y lo comunica a los
 *    PlaybackListener cuando cambia.
 *
 *  Conceptos de POO aplicados:
 *    - Enum: un tipo con un conjunto fijo de valores (más seguro que usar
 *      int o String "mágicos").
 *    - Un enum también puede tener atributos, constructor y métodos
 *      (displayName / getDisplayName).
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

/**
 * Estados del {@link AudioPlayer}.
 */
public enum PlaybackState {
    /** No se está reproduciendo; la posición vuelve al inicio (o a donde se haya buscado). */
    STOPPED("Detenido"),
    /** Se está enviando audio a la tarjeta de sonido. */
    PLAYING("Reproduciendo"),
    /** Reproducción suspendida; al reanudar sigue desde la misma posición. */
    PAUSED("En pausa");

    private final String displayName;

    PlaybackState(String displayName) {
        this.displayName = displayName;
    }

    /** @return nombre en español para mostrar en la interfaz */
    public String getDisplayName() {
        return displayName;
    }
}
