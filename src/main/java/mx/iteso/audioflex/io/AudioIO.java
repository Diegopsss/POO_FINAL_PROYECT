package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Clase base para leer y escribir un formato de archivo.
 * Cada formato (WAV, MP3) es una subclase; forFile() elige cuál usar según la extensión.
 */
public abstract class AudioIO {

    public abstract AudioBuffer read(Path path) throws IOException, AudioException;

    public abstract void write(AudioBuffer audio, Path path) throws IOException, AudioException;

    /** Fábrica: regresa el lector/escritor adecuado para el archivo. */
    public static AudioIO forFile(Path path) throws AudioException {
        switch (extensionOf(path)) {
            case "wav":
                return new WavIO();
            case "mp3":
                return new Mp3IO();
            default:
                throw new AudioException("Formato no soportado: " + path.getFileName() + " (usa .wav o .mp3)");
        }
    }

    /** Lee cualquier archivo soportado. */
    public static AudioBuffer load(Path path) throws IOException, AudioException {
        if (!Files.isRegularFile(path)) {
            throw new AudioException("El archivo no existe: " + path);
        }
        return forFile(path).read(path);
    }

    /** Guarda el audio en el formato que indique la extensión. */
    public static void save(AudioBuffer audio, Path path) throws IOException, AudioException {
        save(audio, path, forFile(path));
    }

    /** Guarda el audio con un escritor específico (por ejemplo, un Mp3IO con otro bitrate). */
    public static void save(AudioBuffer audio, Path path, AudioIO writer) throws IOException, AudioException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        writer.write(audio, path);
    }

    public static String extensionOf(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
