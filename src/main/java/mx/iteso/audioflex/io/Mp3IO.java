package mx.iteso.audioflex.io;

import de.sciss.jump3r.lowlevel.LameEncoder;
import javazoom.spi.mpeg.sampled.convert.MpegFormatConversionProvider;
import javazoom.spi.mpeg.sampled.file.MpegAudioFileReader;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.AudioException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Lee MP3 con mp3spi/JLayer y escribe MP3 con jump3r (versión en Java del codificador LAME).
 * El MP3 siempre se decodifica a 16 bits.
 */
public class Mp3IO extends AudioIO {

    public static final List<Integer> SAMPLE_RATES =
            List.of(8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000);

    private final int bitrateKbps;

    public Mp3IO() {
        this(192);
    }

    public Mp3IO(int bitrateKbps) {
        this.bitrateKbps = bitrateKbps;
    }

    public int getBitrateKbps() {
        return bitrateKbps;
    }

    @Override
    public AudioBuffer read(Path path) throws IOException, AudioException {
        try (AudioInputStream mp3 = new MpegAudioFileReader().getAudioInputStream(path.toFile())) {
            AudioFormat format = mp3.getFormat();
            AudioInfo info = new AudioInfo(Math.round(format.getSampleRate()), format.getChannels(), 16);
            try (AudioInputStream pcm = new MpegFormatConversionProvider()
                    .getAudioInputStream(info.toAudioFormat(), mp3)) {
                return AudioBuffer.fromBytes(pcm.readAllBytes(), info);
            }
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new AudioException("No se pudo leer " + path.getFileName() + " como MP3", e);
        }
    }

    @Override
    public void write(AudioBuffer audio, Path path) throws IOException, AudioException {
        if (audio.getChannels() > 2) {
            throw new AudioException("MP3 solo admite audio mono o estéreo");
        }
        if (!SAMPLE_RATES.contains(audio.getSampleRate())) {
            throw new AudioException("MP3 no admite " + audio.getSampleRate() + " Hz");
        }
        AudioBuffer pcm16 = audio.withInfo(new AudioInfo(audio.getSampleRate(), audio.getChannels(), 16));
        byte[] pcm = pcm16.toBytes();

        int mode = audio.getChannels() == 1 ? LameEncoder.CHANNEL_MODE_MONO : LameEncoder.CHANNEL_MODE_JOINT_STEREO;
        LameEncoder encoder = new LameEncoder(pcm16.getInfo().toAudioFormat(), bitrateKbps, mode,
                LameEncoder.QUALITY_MIDDLE, false);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            // El codificador trabaja por bloques
            byte[] block = new byte[encoder.getMP3BufferSize()];
            int chunk = encoder.getPCMBufferSize();
            for (int pos = 0; pos < pcm.length; pos += chunk) {
                int written = encoder.encodeBuffer(pcm, pos, Math.min(chunk, pcm.length - pos), block);
                out.write(block, 0, written);
            }
            out.write(block, 0, encoder.encodeFinish(block));
        } finally {
            encoder.close();
        }
        Files.write(path, out.toByteArray());
    }
}
