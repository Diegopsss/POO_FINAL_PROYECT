/*
 * =============================================================================
 *  WavWriter.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Guarda un AudioBuffer como archivo .wav (PCM sin comprimir), usando la
 *    profundidad de bits que indica el AudioInfo del buffer.
 *
 *  Relación con otras clases:
 *    Hereda de AudioWriter. Usa SampleConverter para pasar de float a bytes.
 *    AudioIOFactory lo crea para archivos ".wav".
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura (@Override) de los métodos abstractos de AudioWriter.
 *    - Polimorfismo: se usa como AudioWriter.
 *    - try-with-resources para cerrar el stream automáticamente.
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Escritor de archivos WAV.
 *
 * <p>Un WAV es básicamente un encabezado de 44 bytes (formato, tamaño...) seguido de
 * las muestras PCM tal cual. Java Sound escribe el encabezado por nosotros; nosotros
 * solo le damos los bytes de las muestras.</p>
 */
public class WavWriter extends AudioWriter {

    /** Crea un escritor de WAV (usa los bits por muestra del buffer). */
    public WavWriter() {
    }

    @Override
    public List<String> getSupportedExtensions() {
        return List.of("wav", "wave");
    }

    @Override
    protected void writeFile(AudioBuffer buffer, Path path) throws IOException {
        AudioInfo info = buffer.getInfo();
        byte[] data = SampleConverter.toBytes(buffer);
        try (AudioInputStream stream = new AudioInputStream(
                new ByteArrayInputStream(data), info.toAudioFormat(), buffer.getFrameCount())) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, path.toFile());
        }
    }
}
