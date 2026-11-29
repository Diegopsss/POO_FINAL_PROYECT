/*
 * =============================================================================
 *  UnsupportedFormatException.java  -  paquete mx.iteso.audioflex.exceptions
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Indica que un archivo no se puede leer o escribir porque su formato
 *    (extensión, codificación o profundidad de bits) no está soportado.
 *
 *  Relación con otras clases:
 *    Hereda de AudioFlexException.
 *    La lanzan AudioIOFactory y los lectores/escritores del paquete io.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende AudioFlexException (jerarquía de excepciones propia).
 *    - Sobrecarga de constructores; uso de super(...) para reutilizar el padre.
 *    - Polimorfismo: puede atraparse como AudioFlexException o como Exception.
 * =============================================================================
 */
package mx.iteso.audioflex.exceptions;

/**
 * Se lanza cuando un archivo o formato de audio no está soportado, por ejemplo al
 * intentar abrir un ".ogg" o un WAV con una codificación que Java no sabe convertir.
 */
public class UnsupportedFormatException extends AudioFlexException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message descripción del error
     */
    public UnsupportedFormatException(String message) {
        super(message);
    }

    /**
     * @param message descripción del error
     * @param cause   excepción original que provocó este error
     */
    public UnsupportedFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
