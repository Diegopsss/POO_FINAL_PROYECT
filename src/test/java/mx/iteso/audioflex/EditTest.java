package mx.iteso.audioflex;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.edit.AudioEditor;
import mx.iteso.audioflex.edit.EditHistory;
import mx.iteso.audioflex.exceptions.AudioException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EditTest {

    @Test
    void trimDeleteAndConcatenate() throws AudioException {
        AudioBuffer audio = TestAudio.ramp(10);
        assertEquals(3, AudioEditor.trim(audio, 2, 5).getFrameCount());
        assertEquals(7, AudioEditor.delete(audio, 2, 5).getFrameCount());
        assertEquals(20, AudioEditor.concatenate(audio, audio).getFrameCount());
    }

    @Test
    void concatenateIncompatibleThrows() {
        AudioBuffer mono = TestAudio.ramp(10);
        AudioBuffer stereo = TestAudio.tone(8000, 2, 0.1, 0.5f);
        assertThrows(AudioException.class, () -> AudioEditor.concatenate(mono, stereo));
    }

    @Test
    void undoAndRedo() {
        AudioBuffer original = TestAudio.ramp(10);
        EditHistory history = new EditHistory(original);
        assertFalse(history.canUndo());

        history.change(AudioEditor.trim(original, 0, 4));
        assertEquals(4, history.getCurrent().getFrameCount());

        assertTrue(history.undo());
        assertSame(original, history.getCurrent());
        assertTrue(history.redo());
        assertEquals(4, history.getCurrent().getFrameCount());

        history.undo();
        history.change(AudioEditor.trim(original, 0, 2)); // un cambio nuevo borra el "rehacer"
        assertFalse(history.canRedo());
    }
}
