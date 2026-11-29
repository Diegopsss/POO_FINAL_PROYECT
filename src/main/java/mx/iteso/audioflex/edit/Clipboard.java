/*
 * =============================================================================
 *  Clipboard.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Portapapeles de audio: guarda un fragmento copiado o cortado para
 *    pegarlo después (incluso en otro documento).
 *
 *  Relación con otras clases:
 *    CutCommand guarda aquí lo que corta; PasteCommand lee de aquí. La app
 *    tiene un solo Clipboard compartido entre todos los documentos.
 *
 *  Conceptos de POO aplicados:
 *    - Encapsulamiento: el contenido es private; al guardar y al leer se
 *      hacen copias para que nadie lo modifique por fuera.
 *    - Excepciones propias: AudioProcessingException si está vacío.
 *    - Optional como alternativa a devolver null.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.Optional;

/**
 * Portapapeles de audio.
 */
public class Clipboard {

    private AudioBuffer content;

    /** Crea un portapapeles vacío. */
    public Clipboard() {
    }

    /**
     * Copia un fragmento al portapapeles (el audio original no cambia).
     * Copiar no es un comando porque no modifica el documento: no hay nada que deshacer.
     *
     * @param source     audio de origen
     * @param startFrame inicio del fragmento
     * @param endFrame   fin del fragmento (excluido)
     * @throws IndexOutOfBoundsException si el rango no es válido
     */
    public void copy(AudioBuffer source, int startFrame, int endFrame) {
        content = source.slice(startFrame, endFrame); // slice ya crea una copia
    }

    /**
     * Guarda un audio completo en el portapapeles.
     *
     * @param audio audio a guardar (se copia)
     */
    public void set(AudioBuffer audio) {
        content = new AudioBuffer(audio);
    }

    /**
     * @return una copia del contenido
     * @throws AudioProcessingException si el portapapeles está vacío
     */
    public AudioBuffer getContent() throws AudioProcessingException {
        if (content == null) {
            throw new AudioProcessingException("El portapapeles está vacío. Copia o corta un fragmento primero.");
        }
        return new AudioBuffer(content);
    }

    /** @return el contenido si hay, o {@code Optional.empty()} si está vacío */
    public Optional<AudioBuffer> peek() {
        return Optional.ofNullable(content).map(AudioBuffer::new);
    }

    /** @return {@code true} si no hay nada copiado */
    public boolean isEmpty() {
        return content == null;
    }

    /** Vacía el portapapeles. */
    public void clear() {
        content = null;
    }
}
