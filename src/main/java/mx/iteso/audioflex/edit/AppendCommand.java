/*
 * =============================================================================
 *  AppendCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Agrega otro audio al final del documento (concatenar).
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand (que se encarga de deshacer).
 *    Usa AudioEditor.concatenate().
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

import java.util.Objects;

/**
 * Comando "Agregar al final".
 */
public class AppendCommand extends AbstractEditCommand {

    private final AudioBuffer other;

    /**
     * @param document documento a editar
     * @param other    audio que se agrega al final (mismos canales y sample rate)
     */
    public AppendCommand(AudioDocument document, AudioBuffer other) {
        super(document, "Agregar al final");
        this.other = Objects.requireNonNull(other);
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) throws AudioProcessingException {
        return AudioEditor.concatenate(current, other);
    }
}
