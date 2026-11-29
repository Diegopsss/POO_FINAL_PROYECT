/*
 * =============================================================================
 *  Mp3Reader.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Lee archivos .mp3 y los convierte a AudioBuffer. El MP3 es un formato
 *    COMPRIMIDO, así que primero hay que decodificarlo a PCM (muestras) con
 *    la librería mp3spi/JLayer, y luego se procesa igual que un WAV.
 *
 *  Relación con otras clases:
 *    Hereda de AudioReader. Usa las clases de mp3spi (MpegAudioFileReader y
 *    MpegFormatConversionProvider) y SampleConverter. AudioIOFactory lo crea
 *    para archivos ".mp3".
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura (@Override) de los métodos de AudioReader.
 *    - Polimorfismo: para quien lo usa es "un AudioReader más".
 *    - Composición/uso de librerías externas: delega la decodificación a mp3spi.
 *    - Traducción de excepciones externas a excepciones propias.
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import javazoom.spi.mpeg.sampled.convert.MpegFormatConversionProvider;
import javazoom.spi.mpeg.sampled.file.MpegAudioFileReader;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Lector de archivos MP3 (MPEG-1/2 Layer III).
 *
 * <p>Los MP3 siempre se decodifican a 16 bits, que es la resolución con la que trabaja
 * el decodificador.</p>
 *
 * <p><b>Nota:</b> los codificadores MP3 agregan unos milisegundos de silencio al inicio
 * y al final (retardo del codificador). Por eso un WAV convertido a MP3 y de regreso
 * dura un poco más que el original. Es normal en todos los programas de audio.</p>
 */
public class Mp3Reader extends AudioReader {

    /** Crea un lector de MP3. */
    public Mp3Reader() {
    }

    @Override
    public List<String> getSupportedExtensions() {
        return List.of("mp3");
    }

    @Override
    protected AudioBuffer readFile(Path path) throws IOException, UnsupportedFormatException {
        // Usamos las clases de mp3spi directamente (y no AudioSystem) para que quede claro
        // qué librería hace el trabajo y para no depender del orden en que Java las registre.
        AudioInputStream mp3Stream;
        try {
            mp3Stream = new MpegAudioFileReader().getAudioInputStream(path.toFile());
        } catch (UnsupportedAudioFileException e) {
            throw new UnsupportedFormatException("El archivo " + path.getFileName() + " no es un MP3 válido", e);
        }

        AudioFormat mp3Format = mp3Stream.getFormat();
        AudioInfo info;
        try {
            info = new AudioInfo(Math.round(mp3Format.getSampleRate()), mp3Format.getChannels(), 16);
        } catch (IllegalArgumentException e) {
            mp3Stream.close();
            throw new UnsupportedFormatException("El MP3 tiene un formato inválido: " + mp3Format, e);
        }

        // Pedimos al convertidor de mp3spi que decodifique de MPEG a PCM de 16 bits.
        // Dos recursos en el mismo try: si abrir el segundo falla, Java cierra el primero.
        MpegFormatConversionProvider decoder = new MpegFormatConversionProvider();
        try (AudioInputStream source = mp3Stream;
             AudioInputStream pcmStream = decoder.getAudioInputStream(info.toAudioFormat(), source)) {
            byte[] data = pcmStream.readAllBytes();
            return new AudioBuffer(info, SampleConverter.bytesToSamples(data, info));
        } catch (IllegalArgumentException e) {
            throw new UnsupportedFormatException("No se pudo decodificar " + path.getFileName(), e);
        } catch (RuntimeException e) {
            // JLayer puede lanzar errores no checked con archivos corruptos.
            throw new IOException("Error al decodificar " + path.getFileName() + ": " + e.getMessage(), e);
        }
    }
}
