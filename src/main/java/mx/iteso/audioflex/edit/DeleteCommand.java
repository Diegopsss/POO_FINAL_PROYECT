/*
 * =============================================================================
 *  DeleteCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Borra la selección y une lo que queda antes y después (sin copiarla
 *    al portapapeles).
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand (que se encarga de deshacer).
 *    Usa AudioEditor.delete().
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Command: es un "comando concreto".
 *    - Herencia: extiende AbstractEditCommand y solo implementa compute().
 *    - Polimorfismo: CommandHistory lo maneja como EditCommand.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

/**
 * Comando "Borrar": elimina {@code [startFrame, endFrame)}.
 */
public class DeleteCommand extends AbstractEditCommand {

    private final int startFrame;
    private final int endFrame;

    /**
     * @param document   documento a editar
     * @param startFrame inicio de lo que se borra
     * @param endFrame   fin de lo que se borra (excluido)
     */
    public DeleteCommand(AudioDocument document, int startFrame, int endFrame) {
        super(document, "Borrar");
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) throws AudioProcessingException {
        checkRange(current, startFrame, endFrame);
        return AudioEditor.delete(current, startFrame, endFrame);
    }
}
