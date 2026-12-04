package mx.iteso.audioflex;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AudioBufferTest {

    @Test
    void copyIsIndependent() {
        AudioBuffer original = TestAudio.ramp(5);
        AudioBuffer copy = original.copy();
        copy.setSample(0, 0, 0.9f);
        assertEquals(0f, original.getSample(0, 0));
    }

    @Test
    void sliceAndReplaceRange() {
        AudioBuffer audio = TestAudio.ramp(10);
        AudioBuffer part = audio.slice(2, 5);
        assertEquals(3, part.getFrameCount());
        assertEquals(0.2f, part.getSample(0, 0), 1e-6);

        AudioBuffer replaced = audio.replaceRange(2, 5, TestAudio.ramp(1));
        assertEquals(8, replaced.getFrameCount());
        assertEquals(0f, replaced.getSample(0, 2), 1e-6);
        assertEquals(0.5f, replaced.getSample(0, 3), 1e-6);
    }

    @Test
    void bytesRoundTrip16And8Bits() {
        AudioBuffer tone = TestAudio.tone(8000, 2, 0.1, 0.5f);
        AudioBuffer back = AudioBuffer.fromBytes(tone.toBytes(), tone.getInfo());
        assertEquals(tone.getSample(1, 10), back.getSample(1, 10), 1e-4);

        AudioBuffer eightBits = tone.withInfo(new AudioInfo(8000, 2, 8));
        AudioBuffer back8 = AudioBuffer.fromBytes(eightBits.toBytes(), eightBits.getInfo());
        assertEquals(tone.getSample(0, 10), back8.getSample(0, 10), 0.01);
    }

    @Test
    void peakAndRms() {
        AudioBuffer tone = TestAudio.tone(8000, 1, 1, 0.5f);
        assertEquals(0.5, tone.getPeak(), 0.01);
        assertEquals(0.5 / Math.sqrt(2), tone.getRms(), 0.01);
    }

    @Test
    void invalidInfoThrows() {
        assertThrows(IllegalArgumentException.class, () -> new AudioInfo(44100, 2, 24));
        assertThrows(IllegalArgumentException.class, () -> new AudioInfo(0, 2, 16));
    }
}
