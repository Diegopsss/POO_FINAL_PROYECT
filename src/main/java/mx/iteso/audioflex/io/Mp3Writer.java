/*
 * =============================================================================
 *  Mp3Writer.java  -  paquete mx.iteso.audioflex.io
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Guarda un AudioBuffer como .mp3 usando jump3r (el codificador LAME
 *    escrito en Java puro). Permite elegir el bitrate: más kbps = mejor
 *    calidad y archivo más grande.
 *
 *  Relación con otras clases:
 *    Hereda de AudioWriter. Usa SampleConverter para obtener los bytes PCM
 *    que necesita el codificador. AudioIOFactory lo crea para ".mp3" y la
 *    compresión (paquete compression) lo usa con distintos bitrates.
 *
 *  Conceptos de POO aplicados:
 *    - Herencia y sobrescritura de los métodos de AudioWriter.
 *    - Sobrecarga de constructores (bitrate por defecto o elegido).
 *    - Encapsulamiento: el bitrate es private final, validado en el constructor.
 *    - Constantes static final y colecciones (Set de bitrates válidos).
 * =============================================================================
 */
package mx.iteso.audioflex.io;

import de.sciss.jump3r.lowlevel.LameEncoder;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SampleConverter;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;

import javax.sound.sampled.AudioFormat;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Escritor de archivos MP3 con bitrate constante (CBR).
 *
 * <p><b>Cómo se comprime un MP3 (idea general):</b> el codificador divide el audio en
 * bloques, calcula qué frecuencias contiene cada bloque y descarta las que el oído
 * humano casi no percibe (por ejemplo, sonidos débiles "tapados" por otros más fuertes).
 * El bitrate fija cuántos bits por segundo se permiten guardar: 128 kbps ocupa ~11 veces
 * menos que un WAV de calidad CD (1411 kbps).</p>
 */
public class Mp3Writer extends AudioWriter {

    /** Bitrate por defecto: 192 kbps, buena calidad para música. */
    public static final int DEFAULT_BITRATE_KBPS = 192;

    /** Bitrates que define el estándar MP3 (MPEG-1 y MPEG-2), en kbps. */
    public static final Set<Integer> VALID_BITRATES =
            Set.of(8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 192, 224, 256, 320);

    /** Sample rates que acepta el formato MP3, en Hz. */
    public static final Set<Integer> VALID_SAMPLE_RATES =
            Set.of(8_000, 11_025, 12_000, 16_000, 22_050, 24_000, 32_000, 44_100, 48_000);

    private final int bitrateKbps;

    /** Crea un escritor con el bitrate por defecto ({@value #DEFAULT_BITRATE_KBPS} kbps). */
    public Mp3Writer() {
        this(DEFAULT_BITRATE_KBPS);
    }

    /**
     * Crea un escritor con un bitrate específico.
     *
     * @param bitrateKbps bitrate en kbps; debe estar en {@link #VALID_BITRATES}
     * @throws IllegalArgumentException si el bitrate no es estándar
     */
    public Mp3Writer(int bitrateKbps) {
        if (!VALID_BITRATES.contains(bitrateKbps)) {
            throw new IllegalArgumentException("Bitrate MP3 no válido: " + bitrateKbps
                    + " kbps. Valores permitidos: " + VALID_BITRATES);
        }
        this.bitrateKbps = bitrateKbps;
    }

    /** @return bitrate en kbps */
    public int getBitrateKbps() {
        return bitrateKbps;
    }

    @Override
    public List<String> getSupportedExtensions() {
        return List.of("mp3");
    }

    @Override
    protected void writeFile(AudioBuffer buffer, Path path) throws IOException, UnsupportedFormatException {
        AudioInfo info = buffer.getInfo();
        if (info.getChannels() > 2) {
            throw new UnsupportedFormatException("MP3 solo admite audio mono o estéreo, este tiene "
                    + info.getChannels() + " canales");
        }
        if (!VALID_SAMPLE_RATES.contains(info.getSampleRate())) {
            throw new UnsupportedFormatException("MP3 no admite " + info.getSampleRate()
                    + " Hz. Valores permitidos: " + VALID_SAMPLE_RATES);
        }

        // El codificador recibe PCM de 16 bits con signo, little-endian.
        AudioInfo pcmInfo = info.withBitsPerSample(16);
        AudioFormat pcmFormat = pcmInfo.toAudioFormat();
        byte[] pcm = SampleConverter.samplesToBytes(buffer.getSamplesCopy(), pcmInfo);

        int channelMode = info.getChannels() == 1
                ? LameEncoder.CHANNEL_MODE_MONO
                : LameEncoder.CHANNEL_MODE_JOINT_STEREO;
        LameEncoder encoder = new LameEncoder(pcmFormat, bitrateKbps, channelMode,
                LameEncoder.QUALITY_MIDDLE, false /* false = bitrate constante */);

        ByteArrayOutputStream mp3 = new ByteArrayOutputStream();
        try {
            // El codificador trabaja por bloques: le damos PCM de a poco y nos devuelve MP3.
            byte[] block = new byte[encoder.getMP3BufferSize()];
            int chunkSize = encoder.getPCMBufferSize();
            int position = 0;
            while (position < pcm.length) {
                int length = Math.min(chunkSize, pcm.length - position);
                int written = encoder.encodeBuffer(pcm, position, length, block);
                mp3.write(block, 0, written);
                position += length;
            }
            // encodeFinish vacía lo que el codificador tenía pendiente.
            int written = encoder.encodeFinish(block);
            mp3.write(block, 0, written);
        } finally {
            encoder.close();
        }
        Files.write(path, mp3.toByteArray());
    }
}
