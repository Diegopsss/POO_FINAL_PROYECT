package mx.iteso.audioflex;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioException;
import mx.iteso.audioflex.mix.Mixer;
import mx.iteso.audioflex.mix.Track;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MixerTest {

    @Test
    void mixIsStereoAndLongestTrack() throws AudioException {
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track(TestAudio.tone(8000, 1, 1, 0.3f)));
        mixer.addTrack(new Track(TestAudio.tone(8000, 1, 1, 0.3f), 1, 0, 0.5));
        AudioBuffer result = mixer.mix();
        assertEquals(2, result.getChannels());
        assertEquals(1.5, result.getDurationSeconds(), 0.01);
    }

    @Test
    void panLeftSilencesRightChannel() throws AudioException {
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track(TestAudio.tone(8000, 1, 0.5, 0.5f), 1, -1, 0));
        AudioBuffer result = mixer.mix();
        assertEquals(0f, result.getSample(1, 10));
        assertNotEquals(0f, result.getSample(0, 10));
    }

    @Test
    void clippingIsAvoided() throws AudioException {
        Mixer mixer = new Mixer();
        mixer.addTrack(new Track(TestAudio.tone(8000, 1, 0.5, 0.9f)));
        mixer.addTrack(new Track(TestAudio.tone(8000, 1, 0.5, 0.9f)));
        assertTrue(mixer.mix().getPeak() <= 1f);
    }

    @Test
    void emptyMixerThrows() {
        assertThrows(AudioException.class, () -> new Mixer().mix());
    }
}
