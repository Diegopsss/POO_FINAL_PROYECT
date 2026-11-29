/*
 * =============================================================================
 *  ReplaceAudioCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Sustituye TODO el audio del documento por otro ya calculado (por ejemplo
 *    el resultado de una mezcla), de forma que se pueda deshacer.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand. La app lo usa con el resultado del Mixer
 *    (paquete mix), para que mezclar también tenga deshacer.
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Command: comando concreto.
 *    - Herencia: solo implementa compute(), que ignora el audio actual.
 *    - Polimorfismo: CommandHistory lo maneja como cualquier EditCommand.
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.Objects;

/**
 * Comando que reemplaza el audio completo del documento.
 */
public class ReplaceAudioCommand extends AbstractEditCommand {

    private final AudioBuffer replacement;

    /**
     * @param document    documento a editar
     * @param replacement audio nuevo
     * @param description descripción para el menú, por ejemplo "Mezclar"
     */
    public ReplaceAudioCommand(AudioDocument document, AudioBuffer replacement, String description) {
        super(document, description);
        this.replacement = Objects.requireNonNull(replacement);
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) {
        return replacement;
    }
}
