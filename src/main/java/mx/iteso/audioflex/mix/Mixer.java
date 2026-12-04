package mx.iteso.audioflex.mix;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.effects.GainEffect;
import mx.iteso.audioflex.exceptions.AudioException;

import java.util.ArrayList;
import java.util.List;

/** Suma varias pistas en un solo audio estéreo. */
public class Mixer {

    private final List<Track> tracks = new ArrayList<>();

    public void addTrack(Track track) {
        tracks.add(track);
    }

    public List<Track> getTracks() {
        return tracks;
    }

    public AudioBuffer mix() throws AudioException {
        if (tracks.isEmpty()) {
            throw new AudioException("No hay pistas para mezclar");
        }
        int sampleRate = tracks.get(0).getAudio().getSampleRate();
        double duration = 0;
        for (Track track : tracks) {
            if (track.getAudio().getSampleRate() != sampleRate) {
                throw new AudioException("Todas las pistas deben tener el mismo sample rate");
            }
            duration = Math.max(duration, track.getEndSeconds());
        }

        AudioInfo info = new AudioInfo(sampleRate, 2, 16);
        AudioBuffer result = new AudioBuffer(info, info.secondsToFrames(duration));
        for (Track track : tracks) {
            sumTrack(result, track);
        }

        // Si la suma pasa de 1, bajamos el volumen de todo para que no se distorsione
        float peak = result.getPeak();
        if (peak > 1) {
            result = new GainEffect(1 / peak).apply(result);
        }
        return result;
    }

    private void sumTrack(AudioBuffer result, Track track) {
        AudioBuffer audio = track.getAudio();
        int offset = result.getInfo().secondsToFrames(track.getOffsetSeconds());
        for (int i = 0; i < audio.getFrameCount() && offset + i < result.getFrameCount(); i++) {
            float left = audio.getSample(0, i);
            float right = audio.getChannels() == 1 ? left : audio.getSample(1, i);
            int target = offset + i;
            result.setSample(0, target, result.getSample(0, target) + left * track.getLeftGain());
            result.setSample(1, target, result.getSample(1, target) + right * track.getRightGain());
        }
    }
}
