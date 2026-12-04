package mx.iteso.audioflex.effects;

import mx.iteso.audioflex.core.AudioBuffer;

/** Invierte el audio para que suene al revés. */
public class ReverseEffect extends AudioEffect {

    public ReverseEffect() {
        super("Reversa");
    }

    @Override
    public AudioBuffer apply(AudioBuffer input) {
        AudioBuffer out = new AudioBuffer(input.getInfo(), input.getFrameCount());
        int last = input.getFrameCount() - 1;
        for (int ch = 0; ch < input.getChannels(); ch++) {
            for (int i = 0; i <= last; i++) {
                out.setSample(ch, i, input.getSample(ch, last - i));
            }
        }
        return out;
    }
}
