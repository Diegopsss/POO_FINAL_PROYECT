/*
 * =============================================================================
 *  CommandHistory.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Lleva el historial de ediciones para DESHACER (Ctrl/Cmd+Z) y REHACER
 *    (Ctrl/Cmd+Shift+Z). Ejecuta los comandos y los guarda en dos pilas.
 *
 *  Relación con otras clases:
 *    Guarda objetos EditCommand. La app tiene un CommandHistory por documento
 *    y lo usa para todos los botones de edición.
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Command: es el "invocador" (invoker) que ejecuta los comandos y
 *      los recuerda.
 *    - Colecciones: Deque (ArrayDeque) usada como PILA (push/pop: el último
 *      que entra es el primero que sale).
 *    - Polimorfismo: trabaja con la interfaz EditCommand.
 *    - Optional para "puede que no haya nada que deshacer".
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;

/**
 * Historial de deshacer/rehacer.
 *
 * <p><b>Cómo funciona:</b></p>
 * <ul>
 *   <li>{@code execute(c)}: ejecuta c, lo mete a la pila de deshacer y VACÍA la de rehacer
 *       (si deshiciste algo y luego haces un cambio nuevo, ya no puedes rehacer lo viejo).</li>
 *   <li>{@code undo()}: saca el último comando de la pila de deshacer, lo deshace y lo
 *       mete a la de rehacer.</li>
 *   <li>{@code redo()}: lo contrario.</li>
 * </ul>
 */
public class CommandHistory {

    /** Número de pasos que se recuerdan por defecto. */
    public static final int DEFAULT_LIMIT = 50;

    private final Deque<EditCommand> undoStack = new ArrayDeque<>();
    private final Deque<EditCommand> redoStack = new ArrayDeque<>();
    private final int limit;

    /** Crea un historial que recuerda {@value #DEFAULT_LIMIT} pasos. */
    public CommandHistory() {
        this(DEFAULT_LIMIT);
    }

    /**
     * @param limit número máximo de pasos que se pueden deshacer (mayor que 0). Limitarlo
     *              evita que la memoria crezca sin fin, ya que cada paso guarda un audio.
     */
    public CommandHistory(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("El límite debe ser positivo: " + limit);
        }
        this.limit = limit;
    }

    /**
     * Ejecuta un comando y lo guarda para poder deshacerlo.
     *
     * @param command comando a ejecutar
     * @throws AudioProcessingException si el comando falla (en ese caso no se guarda)
     */
    public void execute(EditCommand command) throws AudioProcessingException {
        Objects.requireNonNull(command, "El comando no puede ser null");
        command.execute();
        undoStack.push(command);
        redoStack.clear();
        if (undoStack.size() > limit) {
            undoStack.removeLast(); // olvidamos el paso más antiguo (está al fondo de la pila)
        }
    }

    /**
     * Deshace el último comando.
     *
     * @return {@code true} si había algo que deshacer
     */
    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        EditCommand command = undoStack.pop();
        command.undo();
        redoStack.push(command);
        return true;
    }

    /**
     * Vuelve a aplicar el último comando deshecho.
     *
     * @return {@code true} si había algo que rehacer
     * @throws AudioProcessingException si el comando ya no se puede aplicar (en ese caso
     *                                  se queda en la pila de rehacer, no se pierde)
     */
    public boolean redo() throws AudioProcessingException {
        if (redoStack.isEmpty()) {
            return false;
        }
        EditCommand command = redoStack.peek(); // primero lo vemos sin sacarlo...
        command.execute();                      // ...si esto falla, sigue en la pila
        redoStack.pop();
        undoStack.push(command);
        return true;
    }

    /** @return {@code true} si hay algo que deshacer */
    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    /** @return {@code true} si hay algo que rehacer */
    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    /** @return descripción de lo que se desharía, para el menú ("Deshacer Recortar") */
    public Optional<String> peekUndoDescription() {
        return Optional.ofNullable(undoStack.peek()).map(EditCommand::getDescription);
    }

    /** @return descripción de lo que se reharía */
    public Optional<String> peekRedoDescription() {
        return Optional.ofNullable(redoStack.peek()).map(EditCommand::getDescription);
    }

    /** @return número de pasos que se pueden deshacer */
    public int getUndoCount() {
        return undoStack.size();
    }

    /** Olvida todo el historial (por ejemplo al abrir otro archivo). */
    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}
