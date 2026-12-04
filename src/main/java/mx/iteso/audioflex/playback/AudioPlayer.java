package mx.iteso.audioflex.playback;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.AudioException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;

/**
 * Reproduce un AudioBuffer usando un Clip de Java Sound.
 * El Clip suena en su propio hilo, así el programa no se congela mientras se escucha.
 */
public class AudioPlayer implements AutoCloseable {

    private AudioBuffer audio;
    private Clip clip;
    private float volume = 1f;

    /** Carga un audio nuevo. El Clip se abre hasta que se llama a play(). */
    public void load(AudioBuffer audio) {
        close();
        this.audio = audio;
    }

    public void play() throws AudioException {
        if (audio == null) {
            throw new AudioException("No hay audio cargado");
        }
        if (clip == null) {
            openClip();
        }
        if (clip.getFramePosition() >= clip.getFrameLength()) {
            clip.setFramePosition(0); // si ya terminó, empieza de nuevo
        }
        clip.start();
    }

    public void pause() {
        if (clip != null) {
            clip.stop();
        }
    }

    public void stop() {
        if (clip != null) {
            clip.stop();
            clip.setFramePosition(0);
        }
    }

    public void seek(double seconds) throws AudioException {
        if (audio == null) {
            return;
        }
        if (clip == null) {
            openClip();
        }
        clip.setFramePosition(Math.min(audio.getInfo().secondsToFrames(seconds), clip.getFrameLength()));
    }

    public boolean isPlaying() {
        return clip != null && clip.isRunning();
    }

    public double getPositionSeconds() {
        return clip == null ? 0 : clip.getMicrosecondPosition() / 1_000_000.0;
    }

    /** Volumen entre 0 y 1. */
    public void setVolume(float volume) {
        this.volume = Math.max(0, Math.min(1, volume));
        applyVolume();
    }

    @Override
    public void close() {
        if (clip != null) {
            clip.close();
            clip = null;
        }
    }

    private void openClip() throws AudioException {
        // la tarjeta de sonido siempre recibe 16 bits
        AudioBuffer pcm16 = audio.withInfo(new AudioInfo(audio.getSampleRate(), audio.getChannels(), 16));
        AudioFormat format = pcm16.getInfo().toAudioFormat();
        byte[] data = pcm16.toBytes();
        try {
            clip = AudioSystem.getClip();
            clip.open(format, data, 0, data.length);
            applyVolume();
        } catch (LineUnavailableException | IllegalArgumentException e) {
            clip = null;
            throw new AudioException("No se pudo abrir la salida de audio", e);
        }
    }

    private void applyVolume() {
        if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = (float) AudioBuffer.toDecibels(volume);
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
        }
    }
}
