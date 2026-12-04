package mx.iteso.audioflex.exceptions;

/** Error propio del proyecto: archivo no soportado, audios incompatibles, fallas al reproducir, etc. */
public class AudioException extends Exception {

    public AudioException(String message) {
        super(message);
    }

    public AudioException(String message, Throwable cause) {
        super(message, cause);
    }
}
