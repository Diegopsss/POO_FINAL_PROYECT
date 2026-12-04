package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/**
 * Clase base de todos los efectos. Cada efecto regresa un audio NUEVO
 * y nunca modifica el que recibe (así se puede deshacer).
 */
public abstract class AudioEffect {

    private final String name;

    protected AudioEffect(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    /** Aplica el efecto a todo el audio. Cada subclase lo implementa a su manera (polimorfismo). */
    public abstract AudioBuffer apply(AudioBuffer input);

    /** Aplica el efecto solo al fragmento [start, end). */
    public AudioBuffer applyToRange(AudioBuffer input, int start, int end) {
        AudioBuffer processed = apply(input.slice(start, end));
        return input.replaceRange(start, end, processed);
    }

    @Override
    public String toString() {
        return name;
    }
}
