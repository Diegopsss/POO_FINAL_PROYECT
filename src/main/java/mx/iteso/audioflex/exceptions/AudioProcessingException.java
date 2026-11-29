/*
 * =============================================================================
 *  AudioProcessingException.java  -  paquete mx.iteso.audioflex.exceptions
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Indica que una operación sobre el audio no se pudo realizar: por ejemplo
 *    mezclar pistas con distinto sample rate o pegar sin nada en el portapapeles.
 *
 *  Relación con otras clases:
 *    Hereda de AudioFlexException.
 *    La lanzan los paquetes edit (AudioEditor, comandos, Clipboard,
 *    CommandHistory) y mix (Mixer). Los efectos NO la usan (ver D13).
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende AudioFlexException (jerarquía de excepciones propia).
 *    - Sobrecarga de constructores; uso de super(...) para reutilizar el padre.
 *    - Polimorfismo: puede atraparse como AudioFlexException o como Exception.
 * =============================================================================
 */
package mx.iteso.audioflex.exceptions;

/**
 * Se lanza cuando una operación de procesamiento (edición o mezcla) no se puede completar con los datos recibidos.
 */
public class AudioProcessingException extends AudioFlexException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message descripción del error
     */
    public AudioProcessingException(String message) {
        super(message);
    }

    /**
     * @param message descripción del error
     * @param cause   excepción original que provocó este error
     */
    public AudioProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
