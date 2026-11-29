/*
 * =============================================================================
 *  AudioReader.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Define QUÉ debe hacer cualquier lector de archivos de audio: recibir una
 *    ruta y devolver un AudioBuffer. Hace las validaciones comunes (que el
 *    archivo exista y tenga una extensión soportada) y deja a cada subclase
 *    solo la parte específica de su formato.
 *
 *  Relación con otras clases:
 *    Superclase de WavReader y Mp3Reader. AudioIOFactory crea la subclase
 *    correcta según la extensión del archivo.
 *
 *  Conceptos de POO aplicados:
 *    - Clase abstracta: no se puede instanciar; obliga a las subclases a
 *      implementar readFile() y getSupportedExtensions().
 *    - Patrón Template Method: read() es final y define el "esqueleto" del
 *      algoritmo (validar -> leer); el paso variable es readFile().
 *    - Polimorfismo: quien tiene un AudioReader no sabe (ni le importa) si es
 *      WAV o MP3; llama a read() y se ejecuta la versión correcta.
 *    - Modificador protected: readFile() solo es visible para las subclases.
 *    - Excepciones checked: IOException y UnsupportedFormatException.
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Lector abstracto de archivos de audio.
 */
public abstract class AudioReader {

    /** Constructor para las subclases (una clase abstracta no se instancia directamente). */
    protected AudioReader() {
    }

    /**
     * Lee un archivo de audio completo a memoria.
     *
     * <p>Este método es {@code final}: las subclases no pueden cambiar el orden de los
     * pasos, solo implementan {@link #readFile(Path)}.</p>
     *
     * @param path ruta del archivo
     * @return el audio leído
     * @throws NoSuchFileException        si el archivo no existe
     * @throws UnsupportedFormatException si la extensión o el contenido no son de este formato
     * @throws IOException                si ocurre otro error de lectura
     */
    public final AudioBuffer read(Path path) throws IOException, UnsupportedFormatException {
        Objects.requireNonNull(path, "La ruta no puede ser null");
        if (!Files.isRegularFile(path)) {
            throw new NoSuchFileException(path.toString(), null, "El archivo no existe");
        }
        if (!canRead(path)) {
            throw new UnsupportedFormatException(getClass().getSimpleName()
                    + " no puede leer archivos ." + AudioIOFactory.extensionOf(path));
        }
        return readFile(path);
    }

    /**
     * Indica si este lector reconoce la extensión del archivo.
     *
     * @param path ruta del archivo
     * @return {@code true} si la extensión está en {@link #getSupportedExtensions()}
     */
    public boolean canRead(Path path) {
        return getSupportedExtensions().contains(AudioIOFactory.extensionOf(path));
    }

    /**
     * Extensiones que maneja este lector, en minúsculas y sin punto (por ejemplo {@code "wav"}).
     *
     * @return lista de extensiones
     */
    public abstract List<String> getSupportedExtensions();

    /**
     * Paso específico de cada formato: decodificar el archivo. Cuando se llama, ya se
     * validó que el archivo existe y tiene la extensión correcta.
     *
     * @param path ruta del archivo (ya validada)
     * @return el audio leído
     * @throws IOException                si falla la lectura
     * @throws UnsupportedFormatException si el contenido no se puede decodificar
     */
    protected abstract AudioBuffer readFile(Path path) throws IOException, UnsupportedFormatException;
}
