/*
 * =============================================================================
 *  AudioWriter.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Define QUÉ debe hacer cualquier escritor de audio: recibir un AudioBuffer
 *    y guardarlo en una ruta. Hace las validaciones comunes (buffer no nulo,
 *    extensión correcta, crear la carpeta destino) y deja a cada subclase solo
 *    la codificación de su formato.
 *
 *  Relación con otras clases:
 *    Superclase de WavWriter y Mp3Writer. AudioIOFactory elige cuál usar.
 *
 *  Conceptos de POO aplicados:
 *    - Clase abstracta + patrón Template Method (write() final, writeFile()
 *      abstracto), igual que AudioReader.
 *    - Polimorfismo: el código que guarda no sabe si escribe WAV o MP3.
 *    - Modificador protected y excepciones checked.
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Escritor abstracto de archivos de audio.
 */
public abstract class AudioWriter {

    /** Constructor para las subclases (una clase abstracta no se instancia directamente). */
    protected AudioWriter() {
    }

    /**
     * Guarda un buffer en disco. Si el archivo ya existe, se sobrescribe. Si la carpeta
     * destino no existe, se crea.
     *
     * @param buffer audio a guardar
     * @param path   ruta destino; su extensión debe corresponder a este escritor
     * @throws UnsupportedFormatException si la extensión no es de este formato o el
     *                                    formato del buffer no se puede codificar
     * @throws IOException                si falla la escritura
     */
    public final void write(AudioBuffer buffer, Path path) throws IOException, UnsupportedFormatException {
        Objects.requireNonNull(buffer, "El buffer no puede ser null");
        Objects.requireNonNull(path, "La ruta no puede ser null");
        if (!canWrite(path)) {
            throw new UnsupportedFormatException(getClass().getSimpleName()
                    + " no puede escribir archivos ." + AudioIOFactory.extensionOf(path));
        }
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        writeFile(buffer, path);
    }

    /**
     * Indica si este escritor maneja la extensión del archivo.
     *
     * @param path ruta del archivo
     * @return {@code true} si la extensión está en {@link #getSupportedExtensions()}
     */
    public boolean canWrite(Path path) {
        return getSupportedExtensions().contains(AudioIOFactory.extensionOf(path));
    }

    /**
     * Extensiones que maneja este escritor, en minúsculas y sin punto.
     *
     * @return lista de extensiones
     */
    public abstract List<String> getSupportedExtensions();

    /**
     * Paso específico de cada formato: codificar y guardar.
     *
     * @param buffer audio a guardar (no nulo)
     * @param path   ruta destino (ya validada)
     * @throws IOException                si falla la escritura
     * @throws UnsupportedFormatException si el formato del buffer no se puede codificar
     */
    protected abstract void writeFile(AudioBuffer buffer, Path path) throws IOException, UnsupportedFormatException;
}
