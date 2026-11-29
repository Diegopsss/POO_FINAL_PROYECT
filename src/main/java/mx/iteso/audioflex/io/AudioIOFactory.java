/*
 * =============================================================================
 *  AudioIOFactory.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Es el punto de entrada para leer, guardar y convertir archivos. Mira la
 *    extensión del archivo (".wav", ".mp3") y crea el lector o escritor
 *    adecuado, para que el resto del programa no tenga que elegir a mano.
 *
 *  Relación con otras clases:
 *    Crea WavReader/WavWriter (y Mp3Reader/Mp3Writer) pero los devuelve como
 *    AudioReader/AudioWriter. Lo usan la app, DemoConsola y la compresión.
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Factory: getReader()/getWriter() deciden qué clase concreta crear.
 *    - Polimorfismo: el tipo de retorno es la clase abstracta.
 *    - Colecciones: Map<String, Supplier<...>> como "registro" de formatos.
 *    - Interfaces funcionales y referencias a constructor (WavReader::new).
 *    - Miembros static y bloque static de inicialización; clase utilitaria final.
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Fábrica de lectores y escritores según la extensión del archivo.
 *
 * <p>Ejemplo de conversión entre formatos en una línea:</p>
 * <pre>{@code
 * AudioIOFactory.convert(Path.of("cancion.wav"), Path.of("cancion.mp3"));
 * }</pre>
 */
public final class AudioIOFactory {

    /**
     * Registro "extensión -> cómo crear el lector". Guardamos un {@link Supplier}
     * (una receta para construir) en lugar de un objeto, para entregar siempre una
     * instancia nueva. TreeMap mantiene las extensiones ordenadas alfabéticamente.
     */
    private static final Map<String, Supplier<AudioReader>> READERS = new TreeMap<>();
    private static final Map<String, Supplier<AudioWriter>> WRITERS = new TreeMap<>();

    static {
        // Bloque static: se ejecuta una sola vez, cuando la clase se carga.
        READERS.put("wav", WavReader::new);
        READERS.put("wave", WavReader::new);
        WRITERS.put("wav", WavWriter::new);
        WRITERS.put("wave", WavWriter::new);
        READERS.put("mp3", Mp3Reader::new);
        WRITERS.put("mp3", Mp3Writer::new); // bitrate por defecto; para elegirlo usa new Mp3Writer(kbps)
    }

    private AudioIOFactory() {
        // Clase utilitaria: no se instancia.
    }

    /**
     * Crea el lector adecuado para un archivo.
     *
     * @param path ruta del archivo
     * @return un lector nuevo
     * @throws UnsupportedFormatException si no hay lector para esa extensión
     */
    public static AudioReader getReader(Path path) throws UnsupportedFormatException {
        Supplier<AudioReader> supplier = READERS.get(extensionOf(path));
        if (supplier == null) {
            throw new UnsupportedFormatException("No se pueden leer archivos \"." + extensionOf(path)
                    + "\". Formatos soportados: " + getReadableExtensions());
        }
        return supplier.get();
    }

    /**
     * Crea el escritor adecuado para un archivo.
     *
     * @param path ruta del archivo destino
     * @return un escritor nuevo
     * @throws UnsupportedFormatException si no hay escritor para esa extensión
     */
    public static AudioWriter getWriter(Path path) throws UnsupportedFormatException {
        Supplier<AudioWriter> supplier = WRITERS.get(extensionOf(path));
        if (supplier == null) {
            throw new UnsupportedFormatException("No se pueden guardar archivos \"." + extensionOf(path)
                    + "\". Formatos soportados: " + getWritableExtensions());
        }
        return supplier.get();
    }

    /**
     * Atajo: elige el lector y lee el archivo.
     *
     * @param path ruta del archivo
     * @return el audio leído
     * @throws UnsupportedFormatException si el formato no está soportado
     * @throws IOException                si falla la lectura
     */
    public static AudioBuffer read(Path path) throws IOException, UnsupportedFormatException {
        return getReader(path).read(path);
    }

    /**
     * Atajo: elige el escritor y guarda el buffer.
     *
     * @param buffer audio a guardar
     * @param path   ruta destino
     * @throws UnsupportedFormatException si el formato no está soportado
     * @throws IOException                si falla la escritura
     */
    public static void write(AudioBuffer buffer, Path path) throws IOException, UnsupportedFormatException {
        getWriter(path).write(buffer, path);
    }

    /**
     * Convierte un archivo de un formato a otro (por ejemplo WAV a MP3): lee el origen
     * y lo guarda con el escritor que corresponda a la extensión del destino.
     *
     * @param source ruta del archivo original
     * @param target ruta del archivo nuevo
     * @return el audio que se convirtió
     * @throws UnsupportedFormatException si alguno de los formatos no está soportado
     * @throws IOException                si falla la lectura o la escritura
     */
    public static AudioBuffer convert(Path source, Path target) throws IOException, UnsupportedFormatException {
        AudioBuffer buffer = read(source);
        write(buffer, target);
        return buffer;
    }

    /**
     * @param path ruta del archivo
     * @return {@code true} si el archivo tiene una extensión que se puede leer
     */
    public static boolean isReadable(Path path) {
        return READERS.containsKey(extensionOf(path));
    }

    /** @return extensiones que se pueden leer (sin punto, en minúsculas, ordenadas) */
    public static Set<String> getReadableExtensions() {
        return Collections.unmodifiableSet(READERS.keySet());
    }

    /** @return extensiones que se pueden escribir (sin punto, en minúsculas, ordenadas) */
    public static Set<String> getWritableExtensions() {
        return Collections.unmodifiableSet(WRITERS.keySet());
    }

    /**
     * Obtiene la extensión de un archivo, en minúsculas y sin punto.
     * {@code "Mi Canción.WAV"} da {@code "wav"}; un archivo sin extensión da {@code ""}.
     *
     * @param path ruta del archivo
     * @return la extensión
     */
    public static String extensionOf(Path path) {
        Path fileName = path.getFileName();
        if (fileName == null) {
            return "";
        }
        String name = fileName.toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
