package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/** Sube o baja el volumen multiplicando cada muestra por un factor (2 = doble, 0.5 = mitad). */
public class GainEffect extends AudioEffect {

    private final float factor;

    public GainEffect(float factor) {
        super("Ganancia");
        if (factor < 0) {
            throw new IllegalArgumentException("El factor no puede ser negativo: " + factor);
        }
        this.factor = factor;
    }

    @Override
    public AudioBuffer apply(AudioBuffer input) {
        AudioBuffer out = input.copy();
        for (int ch = 0; ch < out.getChannels(); ch++) {
            for (int i = 0; i < out.getFrameCount(); i++) {
                out.setSample(ch, i, out.getSample(ch, i) * factor);
            }
        }
        return out;
    }
}
