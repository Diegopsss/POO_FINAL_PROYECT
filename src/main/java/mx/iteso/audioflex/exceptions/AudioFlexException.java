/*
 * =============================================================================
 *  AudioFlexException.java  -  paquete mx.iteso.audioflex.exceptions
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Es la excepción BASE de toda la librería. Cualquier error propio de
 *    AudioFlex (formato no soportado, error al procesar, error al reproducir)
 *    hereda de ella, así quien use la librería puede atraparlos todos con un
 *    solo catch (AudioFlexException e).
 *
 *  Relación con otras clases:
 *    Superclase de UnsupportedFormatException, AudioProcessingException y
 *    PlaybackException.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende java.lang.Exception (excepción "checked": el
 *      compilador obliga a atraparla o declararla con throws).
 *    - Jerarquía de excepciones propia.
 *    - Sobrecarga de constructores (con y sin causa).
 *    - Constante static final serialVersionUID (Exception es Serializable).
 * =============================================================================
 */
package mx.iteso.audioflex.exceptions;

/**
 * Excepción base de AudioFlex Studio.
 *
 * <p>Es <i>checked</i> (hereda de {@link Exception}) porque los errores que representa
 * son esperables y recuperables: un archivo con formato raro o una tarjeta de sonido
 * ocupada no son bugs del programa, y quien llama debería decidir qué hacer.</p>
 */
public class AudioFlexException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * @param message descripción del error, en español y entendible para el usuario
     */
    public AudioFlexException(String message) {
        super(message);
    }

    /**
     * @param message descripción del error
     * @param cause   excepción original que provocó este error (se conserva para depurar)
     */
    public AudioFlexException(String message, Throwable cause) {
        super(message, cause);
    }
}
