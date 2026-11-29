/*
 * =============================================================================
 *  SampleGenerator.java  -  paquete mx.iteso.audioflex.examples
 * -----------------------------------------------------------------------------
 *  Qué hace:
 *    Programa (tiene main) que crea los archivos de audio de prueba de la
 *    carpeta samples/. Todos son sintéticos (generados con matemáticas), así
 *    no hay problemas de derechos de autor y cualquiera puede regenerarlos.
 *
 *  Cómo correrlo:
 *    ./mvnw compile exec:java -Dexec.mainClass=mx.iteso.audioflex.examples.SampleGenerator
 *
 *  Relación con otras clases:
 *    Usa SignalGenerator y AudioBuffer (core), AudioIOFactory y Mp3Writer (io).
 *
 *  Conceptos de POO aplicados:
 *    - Método static main como punto de entrada.
 *    - Reutilización: arma todo con métodos de otras clases (composición).
 *    - Manejo de excepciones con throws en main.
 * =============================================================================
 */
package mx.iteso.audioflex.examples;

import mx.iteso.audioflex.core.AudioBuffer;
import mx.iteso.audioflex.core.AudioInfo;
import mx.iteso.audioflex.core.SignalGenerator;
import mx.iteso.audioflex.io.AudioIOFactory;
import mx.iteso.audioflex.io.Mp3Writer;

import java.nio.file.Path;

/**
 * Genera los archivos de {@code samples/}.
 */
public final class SampleGenerator {

    private static final AudioInfo MONO = new AudioInfo(AudioInfo.CD_SAMPLE_RATE, 1, 16);
    private static final AudioInfo STEREO = AudioInfo.cdQuality();

    private SampleGenerator() {
    }

    /**
     * Punto de entrada.
     *
     * @param args opcional: carpeta destino (por defecto {@code samples})
     * @throws Exception si no se puede escribir algún archivo
     */
    public static void main(String[] args) throws Exception {
        Path folder = Path.of(args.length > 0 ? args[0] : "samples");

        save(withFades(SignalGenerator.sine(MONO, 440, 2.0, 0.5f)), folder.resolve("tono_440hz.wav"));
        save(withFades(chord()), folder.resolve("acorde_estereo.wav"));
        save(withFades(SignalGenerator.whiteNoise(MONO, 1.0, 0.3f, 42L)), folder.resolve("ruido_blanco.wav"));
        save(withFades(SignalGenerator.sweep(MONO, 100, 8000, 3.0, 0.5f)), folder.resolve("barrido_100_8000hz.wav"));
        save(pulses(), folder.resolve("pulsos.wav"));

        // Un MP3 de ejemplo: el mismo acorde, codificado a 128 kbps con nuestro Mp3Writer.
        Path mp3 = folder.resolve("acorde_estereo.mp3");
        new Mp3Writer(128).write(withFades(chord()), mp3);
        System.out.println("  " + mp3 + "  ->  MP3 128 kbps");

        System.out.println("Listo. Archivos generados en " + folder.toAbsolutePath());
    }

    private static void save(AudioBuffer buffer, Path path) throws Exception {
        AudioIOFactory.write(buffer, path);
        System.out.println("  " + path + "  ->  " + buffer);
    }

    /**
     * Acorde de Do mayor en estéreo: el canal izquierdo tiene Do + Mi y el derecho Mi + Sol,
     * para que se note la diferencia entre canales al probar el paneo y la conversión a mono.
     */
    private static AudioBuffer chord() {
        double seconds = 2.0;
        AudioBuffer c = SignalGenerator.sine(MONO, 261.63, seconds, 0.3f); // Do4
        AudioBuffer e = SignalGenerator.sine(MONO, 329.63, seconds, 0.3f); // Mi4
        AudioBuffer g = SignalGenerator.sine(MONO, 392.00, seconds, 0.3f); // Sol4
        AudioBuffer result = new AudioBuffer(STEREO, c.getFrameCount());
        for (int i = 0; i < result.getFrameCount(); i++) {
            result.setSample(0, i, c.getSample(0, i) + e.getSample(0, i));
            result.setSample(1, i, e.getSample(0, i) + g.getSample(0, i));
        }
        return result;
    }

    /**
     * Seis "golpes" cortos (un tono que se apaga rápido) separados por silencio.
     * Ideal para escuchar el eco y la reversa.
     */
    private static AudioBuffer pulses() {
        AudioBuffer result = SignalGenerator.silence(MONO, 3.0);
        int every = MONO.secondsToFrames(0.5);
        int length = MONO.secondsToFrames(0.15);
        for (int start = 0; start + length <= result.getFrameCount(); start += every) {
            for (int i = 0; i < length; i++) {
                double t = (double) i / MONO.getSampleRate();
                double envelope = Math.exp(-t * 30); // decae exponencialmente
                result.setSample(0, start + i, (float) (0.8 * envelope * Math.sin(2 * Math.PI * 660 * t)));
            }
        }
        return result;
    }

    /**
     * Aplica una rampa de volumen de 10 ms al inicio y al final. Sin ella, el sonido
     * empieza y termina de golpe y se escucha un "clic".
     */
    private static AudioBuffer withFades(AudioBuffer buffer) {
        int ramp = Math.min(buffer.getInfo().secondsToFrames(0.01), buffer.getFrameCount() / 2);
        int last = buffer.getFrameCount() - 1;
        for (int i = 0; i < ramp; i++) {
            float factor = (float) i / ramp;
            for (int ch = 0; ch < buffer.getChannelCount(); ch++) {
                buffer.setSample(ch, i, buffer.getSample(ch, i) * factor);
                buffer.setSample(ch, last - i, buffer.getSample(ch, last - i) * factor);
            }
        }
        return buffer;
    }
}
