package mx.iteso.audioflex.core;

import javax.sound.sampled.AudioFormat;
import java.util.Objects;

/**
 * Formato de un audio: sample rate, número de canales y bits por muestra.
 * Es inmutable (no tiene setters), así varios AudioBuffer pueden compartirlo.
 */
public final class AudioInfo {

    private final int sampleRate;
    private final int channels;
    private final int bitsPerSample;

    public AudioInfo(int sampleRate, int channels, int bitsPerSample) {
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("El sample rate debe ser positivo: " + sampleRate);
        }
        if (channels < 1) {
            throw new IllegalArgumentException("Debe haber al menos un canal: " + channels);
        }
        if (bitsPerSample != 8 && bitsPerSample != 16) {
            throw new IllegalArgumentException("Solo se soportan 8 o 16 bits: " + bitsPerSample);
        }
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.bitsPerSample = bitsPerSample;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public int getChannels() {
        return channels;
    }

    public int getBitsPerSample() {
        return bitsPerSample;
    }

    public int secondsToFrames(double seconds) {
        return (int) Math.round(seconds * sampleRate);
    }

    public double framesToSeconds(int frames) {
        return (double) frames / sampleRate;
    }

    /** Formato equivalente de Java Sound. En WAV, 8 bits es sin signo y 16 bits con signo. */
    public AudioFormat toAudioFormat() {
        boolean signed = bitsPerSample == 16;
        return new AudioFormat(sampleRate, bitsPerSample, channels, signed, false);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof AudioInfo)) {
            return false;
        }
        AudioInfo other = (AudioInfo) o;
        return sampleRate == other.sampleRate && channels == other.channels
                && bitsPerSample == other.bitsPerSample;
    }

    @Override
    public int hashCode() {
        return Objects.hash(sampleRate, channels, bitsPerSample);
    }

    @Override
    public String toString() {
        String channelName = channels == 1 ? "mono" : channels == 2 ? "estéreo" : channels + " canales";
        return sampleRate + " Hz, " + channelName + ", " + bitsPerSample + " bits";
    }
}
