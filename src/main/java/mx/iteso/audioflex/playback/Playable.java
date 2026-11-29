/*
 * =============================================================================
 *  Playable.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Contrato de "algo que se puede reproducir": tiene un título y puede
 *    entregar su audio. Permite que la Playlist acepte archivos, audios en
 *    memoria o cualquier otra cosa que cumpla este contrato.
 *
 *  Relación con otras clases:
 *    La implementan FilePlayable y BufferPlayable. Playlist<T extends Playable>
 *    la usa como límite (bound) de su tipo genérico.
 *
 *  Conceptos de POO aplicados:
 *    - Interfaz.
 *    - Polimorfismo: la Playlist no sabe si el elemento viene de un archivo o
 *      de memoria.
 *    - Excepciones checked declaradas en un método de interfaz.
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioFlexException;

import java.io.IOException;

/**
 * Elemento reproducible de una {@link Playlist}.
 */
public interface Playable {

    /** @return título para mostrar */
    String getTitle();

    /**
     * Obtiene el audio (puede implicar leer un archivo).
     *
     * @return el audio a reproducir
     * @throws IOException        si falla la lectura
     * @throws AudioFlexException si el formato no está soportado
     */
    AudioBuffer loadAudio() throws IOException, AudioFlexException;
}
