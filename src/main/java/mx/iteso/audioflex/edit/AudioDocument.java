/*
 * =============================================================================
 *  AudioDocument.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Representa el audio que el usuario está editando: guarda la versión
 *    ACTUAL del AudioBuffer y su nombre. Los comandos de edición cambian el
 *    buffer del documento; deshacer lo regresa a la versión anterior.
 *
 *  Relación con otras clases:
 *    Es el "receptor" (receiver) del patrón Command: los EditCommand lo
 *    modifican y CommandHistory guarda los comandos aplicados. La app tiene
 *    un AudioDocument por archivo abierto.
 *
 *  Conceptos de POO aplicados:
 *    - Encapsulamiento con visibilidad de PAQUETE: setBuffer() no es público;
 *      solo las clases del paquete edit (los comandos) pueden cambiar el
 *      audio. Así cualquier cambio pasa por un comando y se puede deshacer.
 *    - Composición: TIENE un AudioBuffer.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.Objects;

/**
 * Documento de audio editable.
 *
 * <p>Desde fuera del paquete solo se puede LEER el audio; para modificarlo hay que
 * ejecutar un {@link EditCommand} a través de un {@link CommandHistory}.</p>
 */
public class AudioDocument {

    private final String name;
    private AudioBuffer buffer;
    private boolean modified;

    /**
     * @param name   nombre para mostrar (por ejemplo el nombre del archivo)
     * @param buffer audio inicial
     */
    public AudioDocument(String name, AudioBuffer buffer) {
        this.name = Objects.requireNonNull(name);
        this.buffer = Objects.requireNonNull(buffer);
    }

    /** @return nombre del documento */
    public String getName() {
        return name;
    }

    /** @return la versión actual del audio */
    public AudioBuffer getBuffer() {
        return buffer;
    }

    /** @return {@code true} si hubo cambios desde que se abrió o se marcó como guardado */
    public boolean isModified() {
        return modified;
    }

    /** Indica que el documento se acaba de guardar (ya no tiene cambios pendientes). */
    public void markSaved() {
        modified = false;
    }

    /**
     * Reemplaza el audio. Visibilidad de paquete: solo la usan los comandos.
     *
     * @param newBuffer la nueva versión del audio
     */
    void setBuffer(AudioBuffer newBuffer) {
        this.buffer = Objects.requireNonNull(newBuffer);
        this.modified = true;
    }

    @Override
    public String toString() {
        return name + (modified ? " *" : "") + " - " + buffer;
    }
}
