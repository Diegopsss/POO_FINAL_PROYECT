/*
 * =============================================================================
 *  BufferPlayable.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Elemento de playlist que ya tiene su audio en MEMORIA (por ejemplo el
 *    resultado de una mezcla que todavía no se guarda).
 *
 *  Relación con otras clases:
 *    Implementa Playable. Contiene un AudioBuffer (core).
 *
 *  Conceptos de POO aplicados:
 *    - Implementación de interfaz (Playable).
 *    - Composición: TIENE un AudioBuffer.
 *    - Sobrescritura de un método que declara excepciones SIN declararlas:
 *      una implementación puede lanzar menos excepciones que la interfaz.
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.Objects;

/**
 * Elemento reproducible con el audio ya cargado.
 */
public final class BufferPlayable implements Playable {

    private final String title;
    private final AudioBuffer audio;

    /**
     * @param title título para mostrar
     * @param audio audio en memoria
     */
    public BufferPlayable(String title, AudioBuffer audio) {
        this.title = Objects.requireNonNull(title);
        this.audio = Objects.requireNonNull(audio);
    }

    @Override
    public String getTitle() {
        return title;
    }

    /** @return el audio (nunca falla: ya está en memoria) */
    @Override
    public AudioBuffer loadAudio() {
        return audio;
    }

    @Override
    public String toString() {
        return title;
    }
}
