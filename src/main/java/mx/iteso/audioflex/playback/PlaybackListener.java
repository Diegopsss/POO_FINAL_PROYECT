/*
 * =============================================================================
 *  PlaybackListener.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Permite que otras clases (por ejemplo la interfaz gráfica) se "suscriban"
 *    al reproductor para enterarse cuando cambia el estado o avanza la posición,
 *    y así actualizar botones o la barra de progreso.
 *
 *  Relación con otras clases:
 *    AudioPlayer mantiene una lista de PlaybackListener y les avisa.
 *    La app JavaFX implementa esta interfaz.
 *
 *  Conceptos de POO aplicados:
 *    - Interfaz: define un contrato sin implementación obligatoria.
 *    - Métodos default (Java 8+): quien implemente la interfaz solo
 *      sobrescribe los métodos que le interesan.
 *    - Patrón Observer: AudioPlayer es el "sujeto" y los listeners son los
 *      "observadores".
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

/**
 * Observador de los eventos de un {@link AudioPlayer}.
 *
 * <p><b>Importante:</b> los métodos se llaman desde el hilo de reproducción, no desde el
 * hilo de la interfaz. En JavaFX hay que usar {@code Platform.runLater(...)} para tocar
 * componentes gráficos.</p>
 */
public interface PlaybackListener {

    /**
     * Se llama cuando el reproductor cambia de estado.
     *
     * @param newState el estado nuevo
     */
    default void onStateChanged(PlaybackState newState) {
        // Por defecto no hace nada.
    }

    /**
     * Se llama periódicamente mientras se reproduce: una vez por cada bloque de 2048
     * frames enviado (unas 20 veces por segundo a 44.1 kHz; menos en sample rates bajos).
     *
     * @param seconds posición actual en segundos
     */
    default void onPositionChanged(double seconds) {
        // Por defecto no hace nada.
    }
}
