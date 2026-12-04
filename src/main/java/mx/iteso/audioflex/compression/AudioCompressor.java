package mx.iteso.audioflex.compression;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.exceptions.AudioException;
import mx.iteso.audioflex.io.AudioIO;
import mx.iteso.audioflex.io.Mp3IO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reduce la calidad (y el tamaño) de un audio: menos canales, menor sample rate y menos bits. */
public final class AudioCompressor {

    private AudioCompressor() {
    }

    /** Regresa una versión del audio con la calidad del preset. */
    public static AudioBuffer compress(AudioBuffer input, CompressionPreset preset) {
        AudioBuffer result = input;
        if (preset.isMono() && result.getChannels() > 1) {
            result = toMono(result);
        }
        result = resample(result, preset.getSampleRate());
        AudioInfo info = new AudioInfo(result.getSampleRate(), result.getChannels(), preset.getBitsPerSample());
        return result.withInfo(info);
    }

    /** Comprime y guarda. Si es MP3 usa el bitrate del preset. Regresa el tamaño del archivo en bytes. */
    public static long compressAndSave(AudioBuffer input, CompressionPreset preset, Path target)
            throws IOException, AudioException {
        AudioBuffer compressed = compress(input, preset);
        if (AudioIO.extensionOf(target).equals("mp3")) {
            AudioIO.save(compressed, target, new Mp3IO(preset.getMp3BitrateKbps()));
        } else {
            AudioIO.save(compressed, target);
        }
        return Files.size(target);
    }

    /** Promedia todos los canales en uno solo. */
    public static AudioBuffer toMono(AudioBuffer input) {
        AudioInfo info = new AudioInfo(input.getSampleRate(), 1, input.getInfo().getBitsPerSample());
        AudioBuffer mono = new AudioBuffer(info, input.getFrameCount());
        for (int i = 0; i < input.getFrameCount(); i++) {
            float sum = 0;
            for (int ch = 0; ch < input.getChannels(); ch++) {
                sum += input.getSample(ch, i);
            }
            mono.setSample(0, i, sum / input.getChannels());
        }
        return mono;
    }

    /** Cambia el sample rate con interpolación lineal (se calcula cada muestra nueva entre dos viejas). */
    public static AudioBuffer resample(AudioBuffer input, int newRate) {
        if (newRate == input.getSampleRate()) {
            return input.copy();
        }
        AudioInfo info = new AudioInfo(newRate, input.getChannels(), input.getInfo().getBitsPerSample());
        int newFrames = (int) ((long) input.getFrameCount() * newRate / input.getSampleRate());
        AudioBuffer out = new AudioBuffer(info, newFrames);
        double ratio = (double) input.getSampleRate() / newRate;
        for (int i = 0; i < newFrames; i++) {
            double pos = i * ratio;
            int left = (int) pos;
            int right = Math.min(left + 1, input.getFrameCount() - 1);
            float fraction = (float) (pos - left);
            for (int ch = 0; ch < input.getChannels(); ch++) {
                float a = input.getSample(ch, left);
                float b = input.getSample(ch, right);
                out.setSample(ch, i, a + (b - a) * fraction);
            }
        }
        return out;
    }

    /** Formatea bytes como texto legible: 1536 -> "1.5 KB". */
    public static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        }
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
