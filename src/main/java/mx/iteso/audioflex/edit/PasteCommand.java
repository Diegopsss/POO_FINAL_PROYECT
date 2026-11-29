/*
 * =============================================================================
 *  PasteCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Pega el contenido del portapapeles en una posición. Si se indica una
 *    selección, la REEMPLAZA por lo pegado (como en un editor de texto).
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand (que se encarga de deshacer).
 *    Usa Clipboard y AudioBuffer.replaceRange().
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Command: es un "comando concreto".
 *    - Herencia: extiende AbstractEditCommand y solo implementa compute().
 *    - Polimorfismo: CommandHistory lo maneja como EditCommand.
 *    - Sobrecarga de constructores: pegar en un punto o sobre una selección.
 *    - Excepciones: AudioProcessingException si el portapapeles está vacío
 *      o el formato no coincide.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.Objects;

/**
 * Comando "Pegar".
 */
public class PasteCommand extends AbstractEditCommand {

    private final Clipboard clipboard;
    private final int startFrame;
    private final int endFrame;

    /**
     * Pega en un punto, sin borrar nada.
     *
     * @param document  documento a editar
     * @param clipboard portapapeles de donde se lee
     * @param position  frame donde se inserta
     */
    public PasteCommand(AudioDocument document, Clipboard clipboard, int position) {
        this(document, clipboard, position, position);
    }

    /**
     * Pega reemplazando la selección {@code [startFrame, endFrame)}.
     *
     * @param document   documento a editar
     * @param clipboard  portapapeles de donde se lee
     * @param startFrame inicio de la selección a reemplazar
     * @param endFrame   fin de la selección (excluido); igual a startFrame para solo insertar
     */
    public PasteCommand(AudioDocument document, Clipboard clipboard, int startFrame, int endFrame) {
        super(document, "Pegar");
        this.clipboard = Objects.requireNonNull(clipboard);
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) throws AudioProcessingException {
        AudioBuffer clip = clipboard.getContent(); // lanza excepción si está vacío
        if (startFrame < 0 || endFrame > current.getFrameCount() || startFrame > endFrame) {
            throw new AudioProcessingException("Posición de pegado no válida: " + startFrame);
        }
        AudioEditor.checkCompatible(current, clip);
        return current.replaceRange(startFrame, endFrame, clip);
    }
}
