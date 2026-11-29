/*
 * =============================================================================
 *  AudioCompressor.java  -  paquete mx.iteso.audioflex.compression
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Reduce el tamaño de un audio aplicando un CompressionSettings: baja el
 *    sample rate, convierte a mono, reduce los bits y/o lo guarda como MP3 con
 *    un bitrate dado. Al final reporta el tamaño antes y después.
 *
 *  Relación con otras clases:
 *    Usa CompressionSettings/CompressionPreset, Resampler (core), LowPassFilter
 *    (effects), AudioIOFactory y Mp3Writer (io). Devuelve un CompressionReport.
 *
 *  Conceptos de POO aplicados:
 *    - Sobrecarga de métodos: compress() con CompressionSettings o con un preset.
 *    - Reutilización/composición: no implementa remuestreo ni filtros, los
 *      toma de otras clases.
 *    - Polimorfismo: el escritor se obtiene como AudioWriter (WAV o MP3).
 *    - Excepciones checked propagadas con throws.
 * =============================================================================
 */
package mx.iteso.audioflex.compression;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.Resampler;
import mx.iteso.audioflex.effects.LowPassFilter;
import mx.iteso.audioflex.exceptions.UnsupportedFormatException;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.io.AudioWriter;
import mx.iteso.audioflex.io.Mp3Writer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Compresor de audio.
 *
 * <pre>{@code
 * CompressionReport r = new AudioCompressor().compress(
 *         Path.of("samples/acorde_estereo.wav"), Path.of("salida/acorde.mp3"), CompressionPreset.LOW);
 * System.out.println(r);
 * }</pre>
 *
 * <p><b>¿Dónde se ahorra espacio?</b> En un WAV el tamaño es
 * {@code sampleRate x canales x bytesPorMuestra x segundos}, así que bajar cualquiera de
 * los tres reduce el archivo proporcionalmente. En un MP3 el tamaño depende casi solo del
 * bitrate ({@code kbps x segundos / 8}).</p>
 */
public class AudioCompressor {

    /** Crea un compresor (no guarda estado; se puede reutilizar). */
    public AudioCompressor() {
    }

    /**
     * Aplica los ajustes a un audio en memoria (sin guardar).
     *
     * @param input    audio original (no se modifica)
     * @param settings ajustes de compresión
     * @return audio nuevo con el formato reducido
     */
    public AudioBuffer applySettings(AudioBuffer input, CompressionSettings settings) {
        Objects.requireNonNull(input, "El audio no puede ser null");
        Objects.requireNonNull(settings, "Los ajustes no pueden ser null");
        AudioBuffer result = new AudioBuffer(input);

        if (settings.isMono() && result.getChannelCount() > 1) {
            result = toMono(result);
        }

        Integer targetRate = settings.getSampleRate();
        if (targetRate != null && targetRate != result.getSampleRate()) {
            if (targetRate < result.getSampleRate()) {
                // Anti-aliasing: antes de bajar el sample rate quitamos las frecuencias que el
                // nuevo formato ya no puede representar (todo lo que pase de la mitad del
                // nuevo sample rate). Si no, se "reflejan" como ruidos metálicos.
                result = new LowPassFilter(targetRate * 0.45).apply(result);
            }
            result = Resampler.toSampleRate(result, targetRate);
        }

        // La profundidad de bits solo cambia la "etiqueta" del formato: la reducción real
        // ocurre al guardar el WAV, cuando SampleConverter redondea a menos bits.
        AudioInfo finalInfo = settings.resultingInfo(input.getInfo());
        return new AudioBuffer(finalInfo, result.getSamplesCopy());
    }

    /**
     * Lee un archivo, lo comprime y lo guarda. Si el destino es .mp3 se usa el bitrate de
     * los ajustes; si es .wav se usan los bits por muestra.
     *
     * @param source   archivo original
     * @param target   archivo destino (.wav o .mp3)
     * @param settings ajustes de compresión
     * @return reporte con los tamaños antes y después
     * @throws UnsupportedFormatException si algún formato no está soportado
     * @throws IOException                si falla la lectura o escritura
     */
    public CompressionReport compress(Path source, Path target, CompressionSettings settings)
            throws IOException, UnsupportedFormatException {
        AudioBuffer original = AudioIOFactory.read(source);
        AudioBuffer compressed = applySettings(original, settings);

        AudioWriter writer = "mp3".equals(AudioIOFactory.extensionOf(target))
                ? new Mp3Writer(settings.getMp3BitrateKbps())
                : AudioIOFactory.getWriter(target);
        writer.write(compressed, target);

        return new CompressionReport(Files.size(source), Files.size(target),
                original.getInfo(), savedInfo(compressed.getInfo(), target), AudioIOFactory.extensionOf(target));
    }

    /**
     * Formato con el que realmente quedó guardado el archivo. En MP3 los bits por muestra
     * no aplican (el codificador siempre trabaja con 16 bits), así que se reportan 16.
     *
     * @param info   formato del audio procesado
     * @param target archivo destino
     * @return el formato que tiene el archivo guardado
     */
    public static AudioInfo savedInfo(AudioInfo info, Path target) {
        return "mp3".equals(AudioIOFactory.extensionOf(target)) ? info.withBitsPerSample(16) : info;
    }

    /**
     * Igual que {@link #compress(Path, Path, CompressionSettings)} pero con un preset.
     *
     * @param source archivo original
     * @param target archivo destino
     * @param preset {@code HIGH} (alta), {@code MEDIUM} (media) o {@code LOW} (baja)
     * @return reporte con los tamaños antes y después
     * @throws UnsupportedFormatException si algún formato no está soportado
     * @throws IOException                si falla la lectura o escritura
     */
    public CompressionReport compress(Path source, Path target, CompressionPreset preset)
            throws IOException, UnsupportedFormatException {
        return compress(source, target, preset.getSettings());
    }

    /**
     * Estima el tamaño que tendría un audio guardado con los ajustes dados, sin escribirlo.
     * Útil para mostrar en la interfaz antes de exportar.
     *
     * @param input     audio a medir
     * @param settings  ajustes de compresión
     * @param asMp3     {@code true} para estimar como MP3, {@code false} como WAV
     * @return tamaño aproximado en bytes
     */
    public long estimateSize(AudioBuffer input, CompressionSettings settings, boolean asMp3) {
        double seconds = input.getDurationSeconds();
        if (asMp3) {
            return Math.round(settings.getMp3BitrateKbps() * 1000 / 8.0 * seconds);
        }
        AudioInfo info = settings.resultingInfo(input.getInfo());
        return 44 + info.getPcmSizeInBytes(info.secondsToFrames(seconds)); // 44 = encabezado WAV
    }

    /** Mezcla todos los canales en uno promediándolos (promediar evita que sature). */
    private AudioBuffer toMono(AudioBuffer input) {
        int channels = input.getChannelCount();
        AudioBuffer mono = new AudioBuffer(input.getInfo().withChannels(1), input.getFrameCount());
        for (int i = 0; i < input.getFrameCount(); i++) {
            float sum = 0;
            for (int ch = 0; ch < channels; ch++) {
                sum += input.getSample(ch, i);
            }
            mono.setSample(0, i, sum / channels);
        }
        return mono;
    }
}
