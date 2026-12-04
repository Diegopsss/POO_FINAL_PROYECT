package mx.iteso.audioflex.io;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.AudioException;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;

/** Lee y escribe archivos WAV usando Java Sound (viene incluido en el JDK). */
public class WavIO extends AudioIO {

    @Override
    public AudioBuffer read(Path path) throws IOException, AudioException {
        try (AudioInputStream original = AudioSystem.getAudioInputStream(path.toFile())) {
            AudioFormat format = original.getFormat();
            // Si el archivo no es de 8 bits, lo pedimos en 16 bits
            int bits = format.getSampleSizeInBits() == 8 ? 8 : 16;
            AudioInfo info = new AudioInfo(Math.round(format.getSampleRate()), format.getChannels(), bits);
            try (AudioInputStream pcm = AudioSystem.getAudioInputStream(info.toAudioFormat(), original)) {
                return AudioBuffer.fromBytes(pcm.readAllBytes(), info);
            }
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new AudioException("No se pudo leer " + path.getFileName() + " como WAV", e);
        }
    }

    @Override
    public void write(AudioBuffer audio, Path path) throws IOException {
        byte[] data = audio.toBytes();
        AudioFormat format = audio.getInfo().toAudioFormat();
        try (AudioInputStream stream = new AudioInputStream(
                new ByteArrayInputStream(data), format, audio.getFrameCount())) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, path.toFile());
        }
    }
}
