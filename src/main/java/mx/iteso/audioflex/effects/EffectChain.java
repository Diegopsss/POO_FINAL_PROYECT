/*
 * =============================================================================
 *  EffectChain.java  -  paquete mx.iteso.audioflex.effects
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Agrupa varios efectos y los aplica uno tras otro, en orden: la salida de
 *    cada efecto es la entrada del siguiente. Como la cadena también ES un
 *    AudioEffect, se puede meter una cadena dentro de otra.
 *
 *  Relación con otras clases:
 *    Implementa AudioEffect y contiene una lista de AudioEffect (cualquier
 *    efecto o incluso otra EffectChain).
 *
 *  Conceptos de POO aplicados:
 *    - Patrón Composite: EffectChain (el "compuesto") y los efectos simples
 *      (las "hojas") comparten la misma interfaz AudioEffect, así el código
 *      cliente los trata igual.
 *    - Polimorfismo: dentro de apply() se llama a effect.apply() sin saber qué
 *      efecto es cada uno.
 *    - Colecciones: List<AudioEffect> (ArrayList) y vista no modificable.
 *    - Interfaz fluida: add() devuelve this para encadenar llamadas.
 *    - Implementa Iterable para poder usarse en un for-each.
 * =============================================================================
 */
package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Cadena de efectos (patrón Composite).
 *
 * <pre>{@code
 * AudioEffect cadena = new EffectChain("Mi preset")
 *         .add(new NormalizeEffect())
 *         .add(new FadeInEffect(0.5))
 *         .add(new FadeOutEffect(1.0));
 * AudioBuffer resultado = cadena.apply(audio);
 * }</pre>
 */
public class EffectChain implements AudioEffect, Iterable<AudioEffect> {

    private final String name;
    private final List<AudioEffect> effects = new ArrayList<>();

    /** Crea una cadena vacía llamada "Cadena de efectos". */
    public EffectChain() {
        this("Cadena de efectos");
    }

    /**
     * @param name nombre de la cadena (por ejemplo el nombre de un preset)
     */
    public EffectChain(String name) {
        this.name = Objects.requireNonNull(name);
    }

    /**
     * Agrega un efecto al final de la cadena.
     *
     * @param effect efecto a agregar (puede ser otra cadena)
     * @return esta misma cadena, para poder encadenar llamadas
     * @throws IllegalArgumentException si se formaría un ciclo: agregar la cadena a sí misma,
     *                                  o agregar una cadena que (directa o indirectamente) ya
     *                                  contiene a esta. Un ciclo haría que apply() nunca terminara.
     */
    public EffectChain add(AudioEffect effect) {
        Objects.requireNonNull(effect, "El efecto no puede ser null");
        if (effect == this || (effect instanceof EffectChain && ((EffectChain) effect).contains(this))) {
            throw new IllegalArgumentException("Una cadena no puede contenerse a sí misma");
        }
        effects.add(effect);
        return this;
    }

    /**
     * Busca un efecto en esta cadena y, recursivamente, en las cadenas que contiene.
     *
     * @param effect efecto a buscar
     * @return {@code true} si está en algún nivel de la cadena
     */
    public boolean contains(AudioEffect effect) {
        for (AudioEffect e : effects) {
            if (e == effect || (e instanceof EffectChain && ((EffectChain) e).contains(effect))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Quita un efecto de la cadena.
     *
     * @param effect efecto a quitar
     * @return {@code true} si estaba en la cadena
     */
    public boolean remove(AudioEffect effect) {
        return effects.remove(effect);
    }

    /** Quita todos los efectos. */
    public void clear() {
        effects.clear();
    }

    /** @return número de efectos directos en la cadena */
    public int size() {
        return effects.size();
    }

    /** @return {@code true} si la cadena no tiene efectos */
    public boolean isEmpty() {
        return effects.isEmpty();
    }

    /** @return vista de solo lectura de los efectos, en orden de aplicación */
    public List<AudioEffect> getEffects() {
        return Collections.unmodifiableList(effects);
    }

    /**
     * Aplica todos los efectos en orden. Una cadena vacía devuelve una copia del audio.
     *
     * @param input audio original (no se modifica)
     * @return audio con todos los efectos aplicados
     */
    @Override
    public AudioBuffer apply(AudioBuffer input) {
        Objects.requireNonNull(input, "El audio de entrada no puede ser null");
        AudioBuffer current = new AudioBuffer(input);
        for (AudioEffect effect : effects) {
            current = effect.apply(current); // polimorfismo: cada efecto sabe qué hacer
        }
        return current;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Iterator<AudioEffect> iterator() {
        return getEffects().iterator();
    }

    /** @return por ejemplo {@code "Mi preset [Normalizar a 0.98 -> Fade in 0.50 s]"} */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(name).append(" [");
        for (int i = 0; i < effects.size(); i++) {
            if (i > 0) {
                sb.append(" -> ");
            }
            sb.append(effects.get(i));
        }
        return sb.append(']').toString();
    }
}
