package mx.iteso.audioflex;

import mx.iteso.audioflex.compression.AudioCompressor;
import mx.iteso.audioflex.compression.CompressionPreset;
import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioException;
import mx.iteso.audioflex.io.AudioIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class IOAndCompressionTest {

    @TempDir
    Path dir;

    @Test
    void wavRoundTrip() throws Exception {
        AudioBuffer tone = TestAudio.tone(44100, 2, 0.5, 0.5f);
        Path file = dir.resolve("tono.wav");
        AudioIO.save(tone, file);
        AudioBuffer back = AudioIO.load(file);
        assertEquals(tone.getInfo(), back.getInfo());
        assertEquals(tone.getSample(0, 100), back.getSample(0, 100), 1e-4);
    }

    @Test
    void mp3RoundTrip() throws Exception {
        AudioBuffer tone = TestAudio.tone(44100, 2, 1, 0.5f);
        Path file = dir.resolve("tono.mp3");
        AudioIO.save(tone, file);
        AudioBuffer back = AudioIO.load(file);
        assertEquals(2, back.getChannels());
        assertEquals(1.0, back.getDurationSeconds(), 0.1);
        assertEquals(0.5, back.getPeak(), 0.1);
    }

    @Test
    void unsupportedExtensionThrows() {
        assertThrows(AudioException.class, () -> AudioIO.forFile(Path.of("audio.ogg")));
    }

    @Test
    void lowPresetMakesSmallerFile() throws Exception {
        AudioBuffer tone = TestAudio.tone(44100, 2, 1, 0.5f);
        Path original = dir.resolve("original.wav");
        AudioIO.save(tone, original);
        long small = AudioCompressor.compressAndSave(tone, CompressionPreset.LOW, dir.resolve("low.wav"));
        assertTrue(small < Files.size(original) / 4);

        AudioBuffer low = AudioCompressor.compress(tone, CompressionPreset.LOW);
        assertEquals(1, low.getChannels());
        assertEquals(22050, low.getSampleRate());
        assertEquals(1.0, low.getDurationSeconds(), 0.01);
    }
}
