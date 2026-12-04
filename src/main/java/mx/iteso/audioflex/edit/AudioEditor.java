package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioException;

/** Operaciones de edición. Todas regresan un audio nuevo; el original no cambia. */
public final class AudioEditor {

    private AudioEditor() {
    }

    /** Se queda solo con el fragmento [start, end). */
    public static AudioBuffer trim(AudioBuffer audio, int start, int end) {
        return audio.slice(start, end);
    }

    /** Quita el fragmento [start, end). */
    public static AudioBuffer delete(AudioBuffer audio, int start, int end) {
        return audio.replaceRange(start, end, new AudioBuffer(audio.getInfo(), 0));
    }

    /** Mete un clip en la posición indicada, reemplazando [start, end) si hay selección. */
    public static AudioBuffer paste(AudioBuffer audio, int start, int end, AudioBuffer clip) throws AudioException {
        checkCompatible(audio, clip);
        return audio.replaceRange(start, end, clip);
    }

    /** Une dos audios, uno detrás del otro. */
    public static AudioBuffer concatenate(AudioBuffer first, AudioBuffer second) throws AudioException {
        checkCompatible(first, second);
        return first.replaceRange(first.getFrameCount(), first.getFrameCount(), second);
    }

    private static void checkCompatible(AudioBuffer a, AudioBuffer b) throws AudioException {
        if (!a.isCompatibleWith(b)) {
            throw new AudioException("No se pueden unir audios con formatos distintos ("
                    + a.getInfo() + " y " + b.getInfo() + ")");
        }
    }
}
