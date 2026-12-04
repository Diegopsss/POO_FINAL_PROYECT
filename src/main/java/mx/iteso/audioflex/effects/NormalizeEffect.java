package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/** Ajusta el volumen para que el pico más alto quede en 0.98 (lo más fuerte posible sin saturar). */
public class NormalizeEffect extends AudioEffect {

    private static final float TARGET_PEAK = 0.98f;

    public NormalizeEffect() {
        super("Normalizar");
    }

    @Override
    public AudioBuffer apply(AudioBuffer input) {
        float peak = input.getPeak();
        if (peak == 0) {
            return input.copy(); // silencio: no hay nada que normalizar
        }
        return new GainEffect(TARGET_PEAK / peak).apply(input);
    }
}
