/*
 * =============================================================================
 *  FilePlayable.java  -  paquete mx.iteso.audioflex.playback
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Elemento de playlist que apunta a un ARCHIVO. No lee el audio hasta que
 *    se va a reproducir (carga perezosa), así una playlist de 100 canciones no
 *    llena la memoria.
 *
 *  Relación con otras clases:
 *    Implementa Playable. Usa AudioIOFactory (io) para leer el archivo.
 *
 *  Conceptos de POO aplicados:
 *    - Implementación de interfaz (Playable).
 *    - Inmutabilidad (atributo final) y equals/hashCode basados en la ruta,
 *      para que funcione bien dentro de colecciones.
 * =============================================================================
 */
package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioFlexException;
import mx.iteso.audioflex.io.AudioIOFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Elemento reproducible que se lee de un archivo cuando se necesita.
 */
public final class FilePlayable implements Playable {

    private final Path path;

    /**
     * @param path ruta del archivo de audio (.wav o .mp3)
     */
    public FilePlayable(Path path) {
        this.path = Objects.requireNonNull(path);
    }

    /** @return ruta del archivo */
    public Path getPath() {
        return path;
    }

    /** @return el nombre del archivo */
    @Override
    public String getTitle() {
        return path.getFileName().toString();
    }

    @Override
    public AudioBuffer loadAudio() throws IOException, AudioFlexException {
        return AudioIOFactory.read(path);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof FilePlayable && path.equals(((FilePlayable) o).path);
    }

    @Override
    public int hashCode() {
        return path.hashCode();
    }

    @Override
    public String toString() {
        return getTitle();
    }
}
