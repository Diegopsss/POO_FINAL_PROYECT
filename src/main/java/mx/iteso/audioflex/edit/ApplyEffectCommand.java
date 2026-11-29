/*
 * =============================================================================
 *  ApplyEffectCommand.java  -  paquete mx.iteso.audioflex.edit
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Aplica un efecto (o una cadena de efectos) a todo el audio o solo a la
 *    selección, de forma que se pueda deshacer.
 *
 *  Relación con otras clases:
 *    Hereda de AbstractEditCommand (que se encarga de deshacer).
 *    Une los paquetes effects y edit: recibe cualquier AudioEffect.
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Command: es un "comando concreto".
 *    - Herencia: extiende AbstractEditCommand y solo implementa compute().
 *    - Polimorfismo: CommandHistory lo maneja como EditCommand.
 *    - Polimorfismo: funciona con CUALQUIER AudioEffect (un eco, un filtro o
 *      una EffectChain completa) sin saber cuál es.
 *    - Sobrecarga de constructores (todo el audio o una selección).
 * =============================================================================
 */
package mx.iteso.audioflex.edit;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.effects.AudioEffect;
import mx.iteso.audioflex.exceptions.AudioProcessingException;

import java.util.Objects;

/**
 * Comando "Aplicar efecto".
 */
public class ApplyEffectCommand extends AbstractEditCommand {

    /** Valor especial que indica "todo el audio". */
    private static final int WHOLE = -1;

    private final AudioEffect effect;
    private final int startFrame;
    private final int endFrame;

    /**
     * Aplica el efecto a todo el audio.
     *
     * @param document documento a editar
     * @param effect   efecto a aplicar
     */
    public ApplyEffectCommand(AudioDocument document, AudioEffect effect) {
        this(document, effect, WHOLE, WHOLE);
    }

    /**
     * Aplica el efecto solo a la selección.
     *
     * @param document   documento a editar
     * @param effect     efecto a aplicar
     * @param startFrame inicio de la selección
     * @param endFrame   fin de la selección (excluido)
     */
    public ApplyEffectCommand(AudioDocument document, AudioEffect effect, int startFrame, int endFrame) {
        super(document, Objects.requireNonNull(effect, "El efecto no puede ser null").getName());
        this.effect = effect;
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    @Override
    protected AudioBuffer compute(AudioBuffer current) throws AudioProcessingException {
        if (startFrame == WHOLE) {
            return effect.apply(current);
        }
        checkRange(current, startFrame, endFrame);
        return effect.applyToRange(current, startFrame, endFrame);
    }
}
