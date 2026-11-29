/*
 * =============================================================================
 *  AudioEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Es el CONTRATO que cumple cualquier efecto: recibe un AudioBuffer y
 *    devuelve otro procesado. Además ofrece, ya implementado, aplicar el efecto
 *    solo a un fragmento (la selección que el usuario marca en la app).
 *
 *  Relación con otras clases:
 *    La implementan AbstractEffect (y por medio de ella todos los efectos) y
 *    EffectChain. La usan la app y el paquete edit (ApplyEffectCommand).
 *
 *  Conceptos de POO aplicados:
 *    - Interfaz: define QUÉ hace un efecto sin decir CÓMO.
 *    - Polimorfismo: una variable AudioEffect puede ser un eco, un filtro o una
 *      cadena completa; se llama a apply() igual.
 *    - Método default: applyToRange() trae implementación en la propia interfaz.
 *    - Es el "Componente" del patrón Composite (ver EffectChain).
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Un efecto de audio.
 *
 * <p><b>Regla de todos los efectos:</b> {@code apply} NO modifica el buffer que recibe;
 * siempre devuelve uno nuevo.</p>
 */
public interface AudioEffect {

    /**
     * Aplica el efecto a todo el buffer.
     *
     * @param input audio original (no se modifica)
     * @return audio nuevo con el efecto aplicado
     */
    AudioBuffer apply(AudioBuffer input);

    /**
     * @return nombre corto del efecto en español, para mostrar en la interfaz
     */
    String getName();

    /**
     * Aplica el efecto solo a los frames {@code [startFrame, endFrame)}; el resto del
     * audio queda igual. Si el efecto cambia la duración (por ejemplo la velocidad), el
     * resultado también cambia de duración.
     *
     * @param input      audio original (no se modifica)
     * @param startFrame inicio de la selección
     * @param endFrame   fin de la selección (excluido)
     * @return audio nuevo con el efecto aplicado en la selección
     * @throws IndexOutOfBoundsException si el rango no es válido
     */
    default AudioBuffer applyToRange(AudioBuffer input, int startFrame, int endFrame) {
        AudioBuffer selection = input.slice(startFrame, endFrame);
        AudioBuffer processed = apply(selection);
        return input.replaceRange(startFrame, endFrame, processed);
    }
}
