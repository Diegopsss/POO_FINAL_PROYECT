package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/** Eco: a cada muestra se le suma la de "delay" segundos antes, multiplicada por "decay". */
public class EchoEffect extends AudioEffect {

    private final double delaySeconds;
    private final float decay;

    public EchoEffect(double delaySeconds, float decay) {
        super("Eco");
        if (delaySeconds <= 0) {
            throw new IllegalArgumentException("El retardo debe ser positivo: " + delaySeconds);
        }
        if (decay < 0 || decay >= 1) {
            throw new IllegalArgumentException("El decay debe estar entre 0 y 1: " + decay);
        }
        this.delaySeconds = delaySeconds;
        this.decay = decay;
    }

    @Override
    public AudioBuffer apply(AudioBuffer input) {
        AudioBuffer out = input.copy();
        int delay = out.getInfo().secondsToFrames(delaySeconds);
        for (int ch = 0; ch < out.getChannels(); ch++) {
            // usamos "out" para leer: así el eco también se repite (eco del eco)
            for (int i = delay; i < out.getFrameCount(); i++) {
                out.setSample(ch, i, out.getSample(ch, i) + decay * out.getSample(ch, i - delay));
            }
        }
        return out;
    }
}
