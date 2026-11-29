/*
 * =============================================================================
 *  AbstractEffect.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Base común de todos los efectos concretos. Se encarga de lo que todos
 *    repetirían: guardar el nombre, validar que la entrada no sea null y hacer
 *    una COPIA del buffer para no modificar el original. Cada efecto solo
 *    escribe su "receta" en process().
 *
 *  Relación con otras clases:
 *    Implementa AudioEffect. Heredan de ella GainEffect, FadeInEffect,
 *    FadeOutEffect, NormalizeEffect, ReverseEffect, EchoEffect, LowPassFilter,
 *    HighPassFilter y SpeedEffect.
 *
 *  Conceptos de POO aplicados:
 *    - Clase abstracta que implementa una interfaz.
 *    - Patrón Template Method: apply() es final (copia + validación) y llama al
 *      método abstracto process(), que cada subclase implementa.
 *    - Herencia: evita repetir código en 9 clases.
 *    - Constructor protected: solo lo llaman las subclases con super(nombre).
 *    - Sobrescritura de toString.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.Objects;

/**
 * Implementación base de {@link AudioEffect}.
 *
 * <p>Para crear un efecto nuevo basta con heredar de esta clase e implementar
 * {@link #process(AudioBuffer)}:</p>
 * <pre>{@code
 * public class InvertEffect extends AbstractEffect {
 *     public InvertEffect() { super("Invertir fase"); }
 *     protected AudioBuffer process(AudioBuffer copy) {
 *         for (int ch = 0; ch < copy.getChannelCount(); ch++)
 *             for (int i = 0; i < copy.getFrameCount(); i++)
 *                 copy.setSample(ch, i, -copy.getSample(ch, i));
 *         return copy;
 *     }
 * }
 * }</pre>
 */
public abstract class AbstractEffect implements AudioEffect {

    private final String name;

    /**
     * @param name nombre del efecto en español
     */
    protected AbstractEffect(String name) {
        this.name = Objects.requireNonNull(name);
    }

    @Override
    public String getName() {
        return name;
    }

    /**
     * Valida la entrada, hace una copia y se la pasa a {@link #process(AudioBuffer)}.
     * Si el buffer está vacío, devuelve la copia sin procesar.
     *
     * @param input audio original (no se modifica)
     * @return audio nuevo con el efecto aplicado
     */
    @Override
    public final AudioBuffer apply(AudioBuffer input) {
        Objects.requireNonNull(input, "El audio de entrada no puede ser null");
        AudioBuffer copy = new AudioBuffer(input);
        if (copy.isEmpty()) {
            return copy;
        }
        return process(copy);
    }

    /**
     * La "receta" del efecto. Recibe una copia que puede modificar libremente.
     *
     * @param copy copia del audio de entrada (nunca vacía)
     * @return el resultado: puede ser la misma copia modificada o un buffer nuevo
     *         (por ejemplo si el efecto cambia la duración)
     */
    protected abstract AudioBuffer process(AudioBuffer copy);

    /** @return el nombre del efecto; las subclases agregan sus parámetros */
    @Override
    public String toString() {
        return name;
    }
}
