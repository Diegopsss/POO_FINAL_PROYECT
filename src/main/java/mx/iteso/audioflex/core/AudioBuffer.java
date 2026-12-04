package mx.iteso.audioflex.core;

import java.util.Arrays;

/**
 * Audio cargado en memoria: muestras float entre -1 y 1, separadas por canal.
 * Todas las operaciones del proyecto reciben y regresan un AudioBuffer.
 */
public class AudioBuffer {

    private final AudioInfo info;
    private final float[][] samples; // [canal][frame]

    /** Crea un audio en silencio con el número de frames indicado. */
    public AudioBuffer(AudioInfo info, int frameCount) {
        if (frameCount < 0) {
            throw new IllegalArgumentException("El número de frames no puede ser negativo");
        }
        this.info = info;
        this.samples = new float[info.getChannels()][frameCount];
    }

    /** Crea un audio copiando las muestras (copia profunda). */
    public AudioBuffer(AudioInfo info, float[][] samples) {
        if (samples.length != info.getChannels()) {
            throw new IllegalArgumentException("Se esperaban " + info.getChannels()
                    + " canales y llegaron " + samples.length);
        }
        this.info = info;
        this.samples = new float[samples.length][];
        for (int ch = 0; ch < samples.length; ch++) {
            this.samples[ch] = Arrays.copyOf(samples[ch], samples[0].length);
        }
    }

    public AudioInfo getInfo() {
        return info;
    }

    public int getSampleRate() {
        return info.getSampleRate();
    }

    public int getChannels() {
        return info.getChannels();
    }

    public int getFrameCount() {
        return samples[0].length;
    }

    public double getDurationSeconds() {
        return info.framesToSeconds(getFrameCount());
    }

    public boolean isEmpty() {
        return getFrameCount() == 0;
    }

    public float getSample(int channel, int frame) {
        return samples[channel][frame];
    }

    public void setSample(int channel, int frame, float value) {
        samples[channel][frame] = value;
    }

    public AudioBuffer copy() {
        return new AudioBuffer(info, samples);
    }

    /** Copia del audio con otro formato (por ejemplo, otros bits por muestra). */
    public AudioBuffer withInfo(AudioInfo newInfo) {
        return new AudioBuffer(newInfo, samples);
    }

    /** Regresa una copia del fragmento [start, end). */
    public AudioBuffer slice(int start, int end) {
        checkRange(start, end);
        float[][] part = new float[samples.length][];
        for (int ch = 0; ch < samples.length; ch++) {
            part[ch] = Arrays.copyOfRange(samples[ch], start, end);
        }
        return new AudioBuffer(info, part);
    }

    /** Regresa un audio nuevo donde el fragmento [start, end) se cambia por otro audio. */
    public AudioBuffer replaceRange(int start, int end, AudioBuffer replacement) {
        checkRange(start, end);
        if (!isCompatibleWith(replacement)) {
            throw new IllegalArgumentException("Formatos incompatibles: " + info + " y " + replacement.info);
        }
        int added = replacement.getFrameCount();
        int rest = getFrameCount() - end;
        float[][] result = new float[samples.length][start + added + rest];
        for (int ch = 0; ch < samples.length; ch++) {
            System.arraycopy(samples[ch], 0, result[ch], 0, start);
            System.arraycopy(replacement.samples[ch], 0, result[ch], start, added);
            System.arraycopy(samples[ch], end, result[ch], start + added, rest);
        }
        return new AudioBuffer(info, result);
    }

    /** Dos audios se pueden unir si tienen el mismo sample rate y canales. */
    public boolean isCompatibleWith(AudioBuffer other) {
        return getSampleRate() == other.getSampleRate() && getChannels() == other.getChannels();
    }

    /** Valor absoluto más alto de todas las muestras. */
    public float getPeak() {
        float max = 0;
        for (float[] channel : samples) {
            for (float s : channel) {
                max = Math.max(max, Math.abs(s));
            }
        }
        return max;
    }

    /** Promedio cuadrático: qué tan "fuerte" suena en promedio. */
    public double getRms() {
        if (isEmpty()) {
            return 0;
        }
        double sum = 0;
        for (float[] channel : samples) {
            for (float s : channel) {
                sum += s * s;
            }
        }
        return Math.sqrt(sum / (samples.length * getFrameCount()));
    }

    public static double toDecibels(double amplitude) {
        return amplitude <= 0 ? -120 : 20 * Math.log10(amplitude);
    }

    // ---------------- conversión a bytes (PCM little-endian) ----------------

    /** Convierte bytes PCM (8 bits sin signo o 16 bits con signo) a muestras float. */
    public static AudioBuffer fromBytes(byte[] data, AudioInfo info) {
        int channels = info.getChannels();
        int bytesPerSample = info.getBitsPerSample() / 8;
        int frames = data.length / (bytesPerSample * channels);
        AudioBuffer buffer = new AudioBuffer(info, frames);
        int pos = 0;
        for (int frame = 0; frame < frames; frame++) {
            for (int ch = 0; ch < channels; ch++) {
                if (bytesPerSample == 1) {
                    buffer.samples[ch][frame] = ((data[pos] & 0xFF) - 128) / 128f;
                } else {
                    int value = (data[pos] & 0xFF) | (data[pos + 1] << 8);
                    buffer.samples[ch][frame] = value / 32768f;
                }
                pos += bytesPerSample;
            }
        }
        return buffer;
    }

    /** Convierte las muestras a bytes PCM según el formato del audio. */
    public byte[] toBytes() {
        int channels = getChannels();
        int bytesPerSample = info.getBitsPerSample() / 8;
        byte[] data = new byte[getFrameCount() * channels * bytesPerSample];
        int pos = 0;
        for (int frame = 0; frame < getFrameCount(); frame++) {
            for (int ch = 0; ch < channels; ch++) {
                float s = Math.max(-1f, Math.min(1f, samples[ch][frame])); // evitamos desbordes
                if (bytesPerSample == 1) {
                    data[pos] = (byte) (Math.min(127, Math.round(s * 128)) + 128);
                } else {
                    int value = Math.min(32767, Math.round(s * 32768));
                    data[pos] = (byte) value;
                    data[pos + 1] = (byte) (value >> 8);
                }
                pos += bytesPerSample;
            }
        }
        return data;
    }

    private void checkRange(int start, int end) {
        if (start < 0 || end > getFrameCount() || start > end) {
            throw new IndexOutOfBoundsException("Rango inválido [" + start + ", " + end + ")");
        }
    }

    @Override
    public String toString() {
        return String.format("AudioBuffer[%s, %d frames, %.2f s]", info, getFrameCount(), getDurationSeconds());
    }
}
