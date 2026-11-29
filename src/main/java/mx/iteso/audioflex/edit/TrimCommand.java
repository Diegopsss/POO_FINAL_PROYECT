/*
 * =============================================================================
 *  TrimCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Recorta el audio: se queda solo con la selección y descarta el resto.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand (que se encarga de deshacer).
 *    Usa AudioEditor.trim().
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
 * Comando "Recortar": conserva solo {@code [startFrame, endFrame)}.
 */
public class TrimCommand extends AbstractEditCommand {

    private final int startFrame;
    private final int endFrame;

    /**
     * @param document   documento a editar
     * @param startFrame inicio de la parte que se conserva
     * @param endFrame   fin de la parte que se conserva (excluido)
     */
    public TrimCommand(AudioDocument document, int startFrame, int endFrame) {
        super(document, "Recortar");
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) throws AudioProcessingException {
        checkRange(current, startFrame, endFrame);
        return AudioEditor.trim(current, startFrame, endFrame);
    }
}
