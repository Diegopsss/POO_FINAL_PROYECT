/*
 * =============================================================================
 *  WavReader.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Lee archivos .wav usando la API estándar de Java (javax.sound.sampled) y
 *    los convierte a AudioBuffer. Si el WAV viene en un formato raro (por
 *    ejemplo big-endian o float), le pide a Java que lo convierta a PCM normal.
 *
 *  Relación con otras clases:
 *    Hereda de AudioReader. Usa AudioInfo y SampleConverter (core).
 *    AudioIOFactory lo crea para archivos ".wav".
 *
 *  Conceptos de POO aplicados:
 *    - Herencia: extiende la clase abstracta AudioReader.
 *    - Sobrescritura (@Override) de readFile() y getSupportedExtensions().
 *    - Polimorfismo: se usa a través de una variable de tipo AudioReader.
 *    - Excepciones: traduce UnsupportedAudioFileException (de Java) a nuestra
 *      UnsupportedFormatException, conservando la causa original.
 *    - Colecciones: List.of para las extensiones.
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Lector de archivos WAV (PCM de 8, 16, 24 o 32 bits).
 *
 * <p>Uso:</p>
 * <pre>{@code
 * AudioBuffer audio = new WavReader().read(Path.of("samples/tono_440hz.wav"));
 * }</pre>
 */
public class WavReader extends AudioReader {

    @Override
    public List<String> getSupportedExtensions() {
        return List.of("wav", "wave");
    }

    @Override
    protected AudioBuffer readFile(Path path) throws IOException, UnsupportedFormatException {
        AudioInputStream stream;
        try {
            stream = AudioSystem.getAudioInputStream(path.toFile());
        } catch (UnsupportedAudioFileException e) {
            throw new UnsupportedFormatException("El archivo " + path.getFileName()
                    + " no es un WAV válido o usa una codificación no soportada", e);
        }

        try {
            AudioFormat source = stream.getFormat();
            AudioInfo info = chooseInfo(source, path);
            AudioFormat target = info.toAudioFormat();

            // Si el archivo no está exactamente en nuestro formato PCM, Java Sound lo convierte.
            if (!source.matches(target)) {
                if (!AudioSystem.isConversionSupported(target, source)) {
                    throw new UnsupportedFormatException("No se puede convertir " + source + " a PCM");
                }
                stream = AudioSystem.getAudioInputStream(target, stream);
            }

            byte[] data = stream.readAllBytes();
            return new AudioBuffer(info, SampleConverter.bytesToSamples(data, info));
        } finally {
            stream.close();
        }
    }

    /** Crea un lector de WAV. */
    public WavReader() {
    }

    /**
     * Decide el AudioInfo con el que vamos a guardar el audio en memoria. Se respeta el
     * formato original cuando es PCM entero de 8/16/24/32 bits; en cualquier otro caso
     * (por ejemplo WAV de punto flotante) se pide una conversión a 16 bits.
     */
    private AudioInfo chooseInfo(AudioFormat format, Path path) throws UnsupportedFormatException {
        int channels = format.getChannels();
        int sampleRate = Math.round(format.getSampleRate());
        if (channels <= 0 || sampleRate <= 0) {
            throw new UnsupportedFormatException("El archivo " + path.getFileName()
                    + " no indica su número de canales o su sample rate");
        }
        boolean isIntegerPcm = format.getEncoding() == AudioFormat.Encoding.PCM_SIGNED
                || format.getEncoding() == AudioFormat.Encoding.PCM_UNSIGNED;
        int bits = format.getSampleSizeInBits();
        if (!isIntegerPcm || !AudioInfo.isSupportedBitDepth(bits)) {
            bits = 16;
        }
        return new AudioInfo(sampleRate, channels, bits);
    }
}
