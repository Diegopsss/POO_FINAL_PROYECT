package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/** Fade in (el volumen sube desde 0 al inicio) o fade out (baja a 0 al final). */
public class FadeEffect extends AudioEffect {

    private final double seconds;
    private final boolean fadeIn;

    public FadeEffect(double seconds, boolean fadeIn) {
        super(fadeIn ? "Fade in" : "Fade out");
        if (seconds <= 0) {
            throw new IllegalArgumentException("La duración del fade debe ser positiva: " + seconds);
        }
        this.seconds = seconds;
        this.fadeIn = fadeIn;
    }

    @Override
    public AudioBuffer apply(AudioBuffer input) {
        AudioBuffer out = input.copy();
        int total = out.getFrameCount();
        int fadeFrames = Math.min(out.getInfo().secondsToFrames(seconds), total);
        for (int i = 0; i < fadeFrames; i++) {
            float factor = (float) i / fadeFrames;           // de 0 a casi 1
            int frame = fadeIn ? i : total - 1 - i;           // el fade out se recorre desde el final
            for (int ch = 0; ch < out.getChannels(); ch++) {
                out.setSample(ch, frame, out.getSample(ch, frame) * factor);
            }
        }
        return out;
    }
}
