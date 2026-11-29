/*
 * =============================================================================
 *  CutCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Corta la selección: la guarda en el portapapeles y la quita del audio.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand (que se encarga de deshacer).
 *    Usa Clipboard y AudioEditor.delete().
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Command: es un "comando concreto".
 *    - Herencia: extiende AbstractEditCommand y solo implementa compute().
 *    - Polimorfismo: CommandHistory lo maneja como EditCommand.
 *    - Composición: recibe el Clipboard en el constructor (no lo crea).
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.Objects;

/**
 * Comando "Cortar".
 *
 * <p>Al deshacer, el audio vuelve a su lugar, pero el portapapeles conserva lo cortado
 * (igual que en cualquier editor de texto).</p>
 */
public class CutCommand extends AbstractEditCommand {

    private final Clipboard clipboard;
    private final int startFrame;
    private final int endFrame;

    /**
     * @param document   documento a editar
     * @param clipboard  portapapeles donde se guarda lo cortado
     * @param startFrame inicio de la selección
     * @param endFrame   fin de la selección (excluido)
     */
    public CutCommand(AudioDocument document, Clipboard clipboard, int startFrame, int endFrame) {
        super(document, "Cortar");
        this.clipboard = Objects.requireNonNull(clipboard);
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) throws AudioProcessingException {
        checkRange(current, startFrame, endFrame);
        clipboard.copy(current, startFrame, endFrame);
        return AudioEditor.delete(current, startFrame, endFrame);
    }
}
