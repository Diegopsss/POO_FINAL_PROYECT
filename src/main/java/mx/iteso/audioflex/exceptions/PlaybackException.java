/*
 * =============================================================================
 *  PlaybackException.java  -  paquete mx.iteso.audioflex.exceptions
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Indica un problema al reproducir: no hay audio cargado, o el sistema
 *    operativo no dio acceso a la salida de sonido.
 *
 *  Relación con otras clases:
 *    Hereda de AudioFlexException.
 *    La lanza AudioPlayer (paquete playback).
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende AudioFlexException (jerarquía de excepciones propia).
 *    - Sobrecarga de constructores; uso de super(...) para reutilizar el padre.
 *    - Polimorfismo: puede atraparse como AudioFlexException o como Exception.
 * =============================================================================
 */
package mx.iteso.audioflex.exceptions;

/**
 * Se lanza cuando no es posible reproducir audio (no hay nada cargado o la
 * salida de audio del sistema no está disponible).
 */
public class PlaybackException extends AudioFlexException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message descripción del error
     */
    public PlaybackException(String message) {
        super(message);
    }

    /**
     * @param message descripción del error
     * @param cause   excepción original que provocó este error
     */
    public PlaybackException(String message, Throwable cause) {
        super(message, cause);
    }
}
