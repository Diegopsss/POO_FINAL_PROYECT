package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Deshacer / rehacer. Guarda las versiones anteriores del audio en dos pilas.
 * Funciona porque ninguna operación modifica un AudioBuffer existente:
 * cada cambio crea uno nuevo, así que las versiones viejas siguen intactas.
 */
public class EditHistory {

    private static final int LIMIT = 30; // para no llenar la memoria

    private final Deque<AudioBuffer> undoStack = new ArrayDeque<>();
    private final Deque<AudioBuffer> redoStack = new ArrayDeque<>();
    private AudioBuffer current;

    public EditHistory(AudioBuffer initial) {
        this.current = initial;
    }

    public AudioBuffer getCurrent() {
        return current;
    }

    /** Registra una nueva versión del audio. */
    public void change(AudioBuffer newVersion) {
        undoStack.push(current);
        current = newVersion;
        redoStack.clear(); // un cambio nuevo borra lo que se podía rehacer
        if (undoStack.size() > LIMIT) {
            undoStack.removeLast();
        }
    }

    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        redoStack.push(current);
        current = undoStack.pop();
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) {
            return false;
        }
        undoStack.push(current);
        current = redoStack.pop();
        return true;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }
}
