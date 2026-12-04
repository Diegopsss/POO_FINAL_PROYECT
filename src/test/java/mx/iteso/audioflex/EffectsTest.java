package mx.iteso.audioflex;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.effects.EchoEffect;
import mx.iteso.audioflex.effects.FadeEffect;
import mx.iteso.audioflex.effects.GainEffect;
import mx.iteso.audioflex.effects.NormalizeEffect;
import mx.iteso.audioflex.effects.ReverseEffect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EffectsTest {

    @Test
    void gainDoesNotModifyInput() {
        AudioBuffer audio = TestAudio.ramp(5);
        AudioBuffer louder = new GainEffect(2).apply(audio);
        assertEquals(0.8f, louder.getSample(0, 4), 1e-6);
        assertEquals(0.4f, audio.getSample(0, 4), 1e-6);
    }

    @Test
    void normalizeReachesTargetPeak() {
        AudioBuffer quiet = TestAudio.tone(8000, 1, 0.5, 0.1f);
        assertEquals(0.98f, new NormalizeEffect().apply(quiet).getPeak(), 1e-3);
    }

    @Test
    void reverse() {
        AudioBuffer reversed = new ReverseEffect().apply(TestAudio.ramp(5));
        assertEquals(0.4f, reversed.getSample(0, 0), 1e-6);
        assertEquals(0f, reversed.getSample(0, 4), 1e-6);
    }

    @Test
    void fadeInStartsSilent() {
        AudioBuffer tone = TestAudio.tone(8000, 1, 1, 1f);
        AudioBuffer faded = new FadeEffect(0.5, true).apply(tone);
        assertEquals(0f, faded.getSample(0, 0), 1e-6);
        assertEquals(tone.getSample(0, 6000), faded.getSample(0, 6000), 1e-6);
    }

    @Test
    void echoAddsDelayedCopy() {
        AudioBuffer impulse = new AudioBuffer(TestAudio.ramp(1).getInfo(), 8000);
        impulse.setSample(0, 0, 1f);
        AudioBuffer echo = new EchoEffect(0.5, 0.5f).apply(impulse);
        assertEquals(0.5f, echo.getSample(0, 4000), 1e-6);
    }

    @Test
    void applyToRangeOnlyChangesSelection() {
        AudioBuffer result = new GainEffect(0).applyToRange(TestAudio.ramp(10), 2, 4);
        assertEquals(0f, result.getSample(0, 3));
        assertEquals(0.5f, result.getSample(0, 5), 1e-6);
    }

    @Test
    void invalidParametersThrow() {
        assertThrows(IllegalArgumentException.class, () -> new GainEffect(-1));
        assertThrows(IllegalArgumentException.class, () -> new EchoEffect(0.2, 1.5f));
    }
}
